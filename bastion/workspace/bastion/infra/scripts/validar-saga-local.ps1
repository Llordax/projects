$ErrorActionPreference = "Stop"

$apiCuentas = "http://localhost:8081/api/v1/cuentas"
$apiTransferencias = "http://localhost:8082/api/v1/transferencias"
$servicios = @(
    "http://localhost:8081/actuator/health",
    "http://localhost:8082/actuator/health",
    "http://localhost:8084/actuator/health",
    "http://localhost:8085/actuator/health"
)
$estadosTerminales = @(
    "COMPLETADA",
    "COMPENSADA",
    "RECHAZADA",
    "ERROR_COMPENSACION"
)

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

function Add-Saldo {
    param(
        [Parameter(Mandatory = $true)] [string] $CuentaId,
        [Parameter(Mandatory = $true)] [decimal] $Importe
    )

    $body = @{
        transferenciaId = [guid]::NewGuid().ToString()
        importe = $Importe
    } | ConvertTo-Json

    return Invoke-RestMethod `
        -UseBasicParsing `
        -Uri "$apiCuentas/$CuentaId/creditos" `
        -Method Post `
        -ContentType "application/json; charset=utf-8" `
        -Body $body
}

function Start-Transferencia {
    param(
        [Parameter(Mandatory = $true)] [string] $CuentaOrigenId,
        [Parameter(Mandatory = $true)] [string] $CuentaDestinoId,
        [Parameter(Mandatory = $true)] [decimal] $Importe
    )

    $body = @{
        cuentaOrigenId = $CuentaOrigenId
        cuentaDestinoId = $CuentaDestinoId
        importe = $Importe
        moneda = "EUR"
    } | ConvertTo-Json

    return Invoke-RestMethod `
        -UseBasicParsing `
        -Uri $apiTransferencias `
        -Method Post `
        -ContentType "application/json; charset=utf-8" `
        -Body $body
}

function Wait-TransferenciaTerminal {
    param(
        [Parameter(Mandatory = $true)] [string] $TransferenciaId,
        [int] $TimeoutSegundos = 90
    )

    $temporizador = [System.Diagnostics.Stopwatch]::StartNew()
    do {
        $transferencia = Invoke-RestMethod `
            -UseBasicParsing `
            -Uri "$apiTransferencias/$TransferenciaId" `
            -Method Get

        if ($transferencia.estado -in $estadosTerminales) {
            return $transferencia
        }

        Start-Sleep -Seconds 2
    } while ($temporizador.Elapsed.TotalSeconds -lt $TimeoutSegundos)

    throw "La transferencia $TransferenciaId no alcanzó un estado terminal en $TimeoutSegundos segundos. Último estado: $($transferencia.estado)."
}

Write-Output "Comprobando disponibilidad de los cuatro servicios..."
foreach ($url in $servicios) {
    $health = Invoke-RestMethod -UseBasicParsing -Uri $url -Method Get
    Assert-Equal -Actual $health.status -Esperado "UP" -Descripcion "Servicio no disponible en $url"
}
Write-Output "Servicios UP. Se crearán cuentas y movimientos de prueba; el script no borra datos."

$cuentaOrigen = New-Cuenta
$cuentaDestino = New-Cuenta
Add-Saldo -CuentaId $cuentaOrigen.cuentaId -Importe 20.00 | Out-Null

Write-Output "Caso 1/3: transferencia válida..."
$saldoOrigenAntes = [decimal](Invoke-RestMethod `
    -UseBasicParsing `
    -Uri "$apiCuentas/$($cuentaOrigen.cuentaId)" `
    -Method Get).saldo
$transferenciaValida = Start-Transferencia `
    -CuentaOrigenId $cuentaOrigen.cuentaId `
    -CuentaDestinoId $cuentaDestino.cuentaId `
    -Importe 5.00
$resultadoValido = Wait-TransferenciaTerminal -TransferenciaId $transferenciaValida.transferenciaId
$origenDespuesValida = Invoke-RestMethod -UseBasicParsing -Uri "$apiCuentas/$($cuentaOrigen.cuentaId)" -Method Get
$destinoDespuesValida = Invoke-RestMethod -UseBasicParsing -Uri "$apiCuentas/$($cuentaDestino.cuentaId)" -Method Get
Assert-Equal -Actual $resultadoValido.estado -Esperado "COMPLETADA" -Descripcion "La transferencia válida no se completó"
Assert-Equal -Actual ([decimal]$origenDespuesValida.saldo) -Esperado ($saldoOrigenAntes - [decimal]5.00) -Descripcion "El saldo de origen no se actualizó correctamente"
Assert-Equal -Actual ([decimal]$destinoDespuesValida.saldo) -Esperado 5.00 -Descripcion "El saldo de destino no se actualizó correctamente"
Write-Output "OK: COMPLETADA; id=$($resultadoValido.transferenciaId)"

Write-Output "Caso 2/3: rechazo por saldo insuficiente..."
$cuentaSinFondos = New-Cuenta
$transferenciaSinFondos = Start-Transferencia `
    -CuentaOrigenId $cuentaSinFondos.cuentaId `
    -CuentaDestinoId $cuentaDestino.cuentaId `
    -Importe 1.00
$resultadoSinFondos = Wait-TransferenciaTerminal -TransferenciaId $transferenciaSinFondos.transferenciaId
$cuentaSinFondosDespues = Invoke-RestMethod -UseBasicParsing -Uri "$apiCuentas/$($cuentaSinFondos.cuentaId)" -Method Get
Assert-Equal -Actual $resultadoSinFondos.estado -Esperado "RECHAZADA" -Descripcion "La transferencia sin fondos no se rechazó"
Assert-Equal -Actual ([decimal]$cuentaSinFondosDespues.saldo) -Esperado 0.00 -Descripcion "La cuenta sin fondos cambió su saldo"
Write-Output "OK: RECHAZADA; id=$($resultadoSinFondos.transferenciaId)"

Write-Output "Caso 3/3: compensación al no existir la cuenta destino..."
$saldoAntesCompensacion = [decimal](Invoke-RestMethod `
    -UseBasicParsing `
    -Uri "$apiCuentas/$($cuentaOrigen.cuentaId)" `
    -Method Get).saldo
$cuentaDestinoInexistenteId = [guid]::NewGuid().ToString()
$transferenciaCompensacion = Start-Transferencia `
    -CuentaOrigenId $cuentaOrigen.cuentaId `
    -CuentaDestinoId $cuentaDestinoInexistenteId `
    -Importe 2.00
$resultadoCompensacion = Wait-TransferenciaTerminal -TransferenciaId $transferenciaCompensacion.transferenciaId
$origenDespuesCompensacion = Invoke-RestMethod `
    -UseBasicParsing `
    -Uri "$apiCuentas/$($cuentaOrigen.cuentaId)" `
    -Method Get
Assert-Equal -Actual $resultadoCompensacion.estado -Esperado "COMPENSADA" -Descripcion "La saga no compensó el débito al fallar el abono"
Assert-Equal -Actual ([decimal]$origenDespuesCompensacion.saldo) -Esperado $saldoAntesCompensacion -Descripcion "La compensación no restauró el saldo de origen"
Write-Output "OK: COMPENSADA; id=$($resultadoCompensacion.transferenciaId)"

Write-Output ""
Write-Output "VALIDACIÓN DE SAGA COMPLETADA: los tres escenarios pasaron."
