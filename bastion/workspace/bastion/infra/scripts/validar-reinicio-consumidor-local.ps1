$ErrorActionPreference = "Stop"

$raizProyecto = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
Push-Location $raizProyecto

try {
    $apiCuentas = "http://localhost:8081/api/v1/cuentas"
    $apiTransferencias = "http://localhost:8082/api/v1/transferencias"
    $healthCuentas = "http://localhost:8081/actuator/health"
    $healthTransferencias = "http://localhost:8082/actuator/health"
    $timeoutSegundos = 90

    function Assert-Equal {
        param(
            [Parameter(Mandatory = $true)] [object] $Actual,
            [Parameter(Mandatory = $true)] [object] $Esperado,
            [Parameter(Mandatory = $true)] [string] $Descripcion
        )

        if ($Actual -ne $Esperado) {
            throw "$Descripcion. Esperado: '$Esperado'; obtenido: '$Actual'."
        }
    }

    function New-Cuenta {
        $body = @{
            titularId = [guid]::NewGuid().ToString()
            moneda = "EUR"
        } | ConvertTo-Json

        return Invoke-RestMethod `
            -UseBasicParsing `
            -Uri $apiCuentas `
            -Method Post `
            -ContentType "application/json; charset=utf-8" `
            -Body $body
    }

    function Get-OffsetCuentaV1 {
        $salida = docker compose exec -T kafka /opt/kafka/bin/kafka-consumer-groups.sh `
            --bootstrap-server kafka:19092 `
            --describe `
            --group bastion-transferencias

        if ($LASTEXITCODE -ne 0) {
            throw "No se pudo consultar el offset del grupo bastion-transferencias."
        }

        $fila = $salida | Where-Object {
            $_ -match '^\s*bastion-transferencias\s+bastion\.cuenta\.v1\s+0\s+'
        } | Select-Object -First 1

        if (-not $fila) {
            throw "No se encontró el offset de bastion.cuenta.v1 para bastion-transferencias."
        }

        $columnas = @($fila -split '\s+' | Where-Object { $_ })
        return [long]$columnas[3]
    }

    function Get-Transferencia {
        param([string] $TransferenciaId)

        return Invoke-RestMethod `
            -UseBasicParsing `
            -Uri "$apiTransferencias/$TransferenciaId" `
            -Method Get
    }

    foreach ($url in @($healthCuentas, $healthTransferencias, "http://localhost:8084/actuator/health", "http://localhost:8085/actuator/health")) {
        $health = Invoke-RestMethod -UseBasicParsing -Uri $url -Method Get
        Assert-Equal -Actual $health.status -Esperado "UP" -Descripcion "Servicio no disponible en $url"
    }

    Write-Output "Preparando transferencia completada de prueba..."
    $origen = New-Cuenta
    $destino = New-Cuenta
    $idAcreditacion = [guid]::NewGuid().ToString()
    $bodyCredito = @{
        transferenciaId = $idAcreditacion
        importe = 10.00
    } | ConvertTo-Json

    Invoke-RestMethod `
        -UseBasicParsing `
        -Uri "$apiCuentas/$($origen.cuentaId)/creditos" `
        -Method Post `
        -ContentType "application/json; charset=utf-8" `
        -Body $bodyCredito | Out-Null

    $bodyTransferencia = @{
        cuentaOrigenId = $origen.cuentaId
        cuentaDestinoId = $destino.cuentaId
        importe = 1.00
        moneda = "EUR"
    } | ConvertTo-Json

    $transferencia = Invoke-RestMethod `
        -UseBasicParsing `
        -Uri $apiTransferencias `
        -Method Post `
        -ContentType "application/json; charset=utf-8" `
        -Body $bodyTransferencia

    $temporizador = [System.Diagnostics.Stopwatch]::StartNew()
    do {
        Start-Sleep -Seconds 2
        $resultado = Get-Transferencia -TransferenciaId $transferencia.transferenciaId
    } while ($resultado.estado -notin @("COMPLETADA", "COMPENSADA", "RECHAZADA", "ERROR_COMPENSACION") -and $temporizador.Elapsed.TotalSeconds -lt $timeoutSegundos)

    Assert-Equal -Actual $resultado.estado -Esperado "COMPLETADA" -Descripcion "No se pudo preparar la transferencia completada"

    $consultaEvento = "SELECT payload::text FROM outbox_event WHERE type = 'credito.realizado' AND payload->'data'->>'transferenciaId' = '$($transferencia.transferenciaId)' ORDER BY id LIMIT 1;"
    $evento = docker compose exec -T postgres psql `
        -U bastion_cuentas `
        -d bastion_cuentas `
        -A `
        -t `
        -c $consultaEvento

    if ($LASTEXITCODE -ne 0 -or -not $evento) {
        throw "No se pudo recuperar el evento credito.realizado del outbox de prueba."
    }
    $evento = ($evento -join "").Trim()

    $offsetAntes = Get-OffsetCuentaV1
    Write-Output "Transferencia completada: $($transferencia.transferenciaId)"
    Write-Output "Offset actual de bastion.cuenta.v1: $offsetAntes"
    Read-Host "Detén ahora el servidor Spring Boot de Transferencias (Ctrl+C en su ventana). Cuando se haya detenido, vuelve aquí y pulsa Enter"

    if (Test-NetConnection 127.0.0.1 -Port 8082 -InformationLevel Quiet) {
        throw "El puerto 8082 sigue abierto. Detén Transferencias y vuelve a ejecutar este script."
    }

    Write-Output "Publicando de nuevo el mismo credito.realizado mientras Transferencias está detenido..."
    $evento | docker compose exec -T kafka /opt/kafka/bin/kafka-console-producer.sh `
        --bootstrap-server kafka:19092 `
        --topic bastion.cuenta.v1

    if ($LASTEXITCODE -ne 0) {
        throw "Kafka no aceptó el evento duplicado."
    }

    Read-Host "Arranca de nuevo el servidor Spring Boot de Transferencias con el perfil local. Cuando esté listo, vuelve aquí y pulsa Enter"

    $temporizador = [System.Diagnostics.Stopwatch]::StartNew()
    while (-not (Test-NetConnection 127.0.0.1 -Port 8082 -InformationLevel Quiet) -and $temporizador.Elapsed.TotalSeconds -lt $timeoutSegundos) {
        Start-Sleep -Seconds 2
    }
    if (-not (Test-NetConnection 127.0.0.1 -Port 8082 -InformationLevel Quiet)) {
        throw "Transferencias no volvió a abrir el puerto 8082 en $timeoutSegundos segundos."
    }

    $temporizador.Restart()
    do {
        Start-Sleep -Seconds 2
        $offsetDespues = Get-OffsetCuentaV1
    } while ($offsetDespues -le $offsetAntes -and $temporizador.Elapsed.TotalSeconds -lt $timeoutSegundos)

    if ($offsetDespues -le $offsetAntes) {
        throw "El consumidor no avanzó su offset al reiniciarse. Offset previo: $offsetAntes; actual: $offsetDespues."
    }

    $resultadoFinal = Get-Transferencia -TransferenciaId $transferencia.transferenciaId
    Assert-Equal -Actual $resultadoFinal.estado -Esperado "COMPLETADA" -Descripcion "El evento duplicado cambió el estado de la transferencia"

    $consultaCompletada = "SELECT COUNT(*) FROM outbox_event WHERE type = 'transferencia.completada' AND payload->'data'->>'transferenciaId' = '$($transferencia.transferenciaId)';"
    $cantidadCompletada = docker compose exec -T postgres psql `
        -U bastion_transferencias `
        -d bastion_transferencias `
        -A `
        -t `
        -c $consultaCompletada

    if ($LASTEXITCODE -ne 0) {
        throw "No se pudo comprobar el outbox de Transferencias."
    }
    Assert-Equal -Actual ([int](($cantidadCompletada -join "").Trim())) -Esperado 1 -Descripcion "El evento transferencia.completada se duplicó"

    Write-Output ""
    Write-Output "OK: el consumidor retomó Kafka tras reiniciarse (offset $offsetAntes -> $offsetDespues)."
    Write-Output "OK: el evento duplicado no alteró la transferencia ni duplicó transferencia.completada."
    Write-Output "VALIDACIÓN DE REINICIO E IDEMPOTENCIA COMPLETADA."
}
finally {
    Pop-Location
}
