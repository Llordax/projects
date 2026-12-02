$ErrorActionPreference = 'Stop'

# Ejecutar desde la raíz de Bastion, con Docker Desktop iniciado y las
# aplicaciones Spring Boot detenidas. No muestra ni guarda los secretos en Git.
$root = (Get-Location).Path
$envPath = Join-Path $root '.env'
if (-not (Test-Path -LiteralPath (Join-Path $root 'docker-compose.yml'))) {
    throw 'Ejecuta este script desde la raíz del proyecto Bastion.'
}
if (-not (Test-Path -LiteralPath $envPath)) {
    throw 'Falta .env. Créalo copiando .env.example y conserva el webhook actual.'
}

$names = @(
    'BASTION_ANTIFRAUDE_DB_PASSWORD',
    'BASTION_AUDITORIA_DB_PASSWORD',
    'BASTION_CUENTAS_DB_PASSWORD',
    'BASTION_TRANSFERENCIAS_DB_PASSWORD',
    'BASTION_POSTGRES_ADMIN_PASSWORD',
    'BASTION_GRAFANA_ADMIN_PASSWORD'
)
$roles = [ordered]@{
    BASTION_POSTGRES_ADMIN_PASSWORD = 'bastion_admin'
    BASTION_ANTIFRAUDE_DB_PASSWORD = 'bastion_antifraude'
    BASTION_AUDITORIA_DB_PASSWORD = 'bastion_auditoria'
    BASTION_CUENTAS_DB_PASSWORD = 'bastion_cuentas'
    BASTION_TRANSFERENCIAS_DB_PASSWORD = 'bastion_transferencias'
}

$lines = [System.Collections.Generic.List[string]]::new()
$lines.AddRange([string[]](Get-Content -LiteralPath $envPath))
$old = @{}
foreach ($name in $names) {
    $found = @($lines | Where-Object { $_ -match ('^\s*' + [regex]::Escape($name) + '=') })
    if ($found.Count -ne 1) { throw "Se esperaba una sola entrada $name en .env." }
    $old[$name] = ($found[0] -split '=', 2)[1]
    if ([string]::IsNullOrWhiteSpace($old[$name])) { throw "La entrada $name está vacía en .env." }
}

function New-Secret {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

$new = @{}
foreach ($name in $names) { $new[$name] = New-Secret }

function Invoke-Psql([string]$sql) {
    $docker = (Get-Command docker -ErrorAction Stop).Source
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $docker
    $psi.Arguments = 'compose -f docker-compose.yml exec -T postgres psql -w -U bastion_admin -d bastion_admin -v ON_ERROR_STOP=1'
    $psi.WorkingDirectory = $root
    $psi.UseShellExecute = $false
    $psi.RedirectStandardInput = $true
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $psi
    [void]$process.Start()
    $process.StandardInput.WriteLine($sql)
    $process.StandardInput.Close()
    $stdout = $process.StandardOutput.ReadToEnd()
    $stderr = $process.StandardError.ReadToEnd()
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) { throw 'No se pudo actualizar PostgreSQL.' }
}

function Set-DatabasePasswords($values) {
    $statements = foreach ($key in $roles.Keys) {
        $role = $roles[$key]
        $password = $values[$key]
        "ALTER ROLE `"$role`" WITH PASSWORD '$password';"
    }
    Invoke-Psql ($statements -join "`n")
}

function Set-GrafanaPassword([string]$password) {
    $docker = (Get-Command docker -ErrorAction Stop).Source
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = $docker
    $psi.Arguments = "compose -f docker-compose.yml -f docker-compose.observability.yml --profile observability exec -T grafana grafana cli --homepath /usr/share/grafana admin reset-admin-password $password"
    $psi.WorkingDirectory = $root
    $psi.UseShellExecute = $false
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $psi
    [void]$process.Start()
    $stdout = $process.StandardOutput.ReadToEnd()
    $stderr = $process.StandardError.ReadToEnd()
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) { throw 'No se pudo restablecer la contraseña de Grafana.' }
}

function Set-EnvValues($values) {
    for ($i = 0; $i -lt $lines.Count; $i++) {
        foreach ($name in $names) {
            if ($lines[$i] -match ('^\s*' + [regex]::Escape($name) + '=')) {
                $lines[$i] = "$name=$($values[$name])"
            }
        }
    }
    $tempPath = Join-Path $root '.env.rotation.tmp'
    $backupPath = Join-Path $root ('.env.rotation-' + [guid]::NewGuid().ToString('N') + '.bak')
    [System.IO.File]::WriteAllText($tempPath, (($lines -join "`n") + "`n"), [System.Text.UTF8Encoding]::new($false))
    [System.IO.File]::Replace($tempPath, $envPath, $backupPath)
    try {
        [System.IO.File]::Delete($backupPath)
    } catch {
        Write-Warning 'La rotación terminó, pero quedó un respaldo local .env.rotation-*.bak; elimínalo manualmente.'
    }
}

$dbChanged = $false
$grafanaChanged = $false
$envChanged = $false
$phase = 'inicio de PostgreSQL y Grafana'
try {
    docker compose -f .\docker-compose.yml -f .\docker-compose.observability.yml --profile observability up -d postgres grafana | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Docker Compose no pudo iniciar PostgreSQL y Grafana.' }

    $phase = 'comprobación de PostgreSQL'
    Invoke-Psql 'SELECT 1;'

    # Reconciliar con .env primero también recupera una posible rotación parcial
    # de una ejecución anterior interrumpida.
    $phase = 'sincronización de PostgreSQL con .env'
    $dbChanged = $true
    Set-DatabasePasswords $old

    $phase = 'rotación de PostgreSQL'
    Set-DatabasePasswords $new

    # El CLI restablece la cuenta en el almacenamiento persistente y no depende
    # de que la clave anterior de .env coincida con la que tiene Grafana.
    $phase = 'rotación de Grafana'
    $grafanaChanged = $true
    Set-GrafanaPassword $new['BASTION_GRAFANA_ADMIN_PASSWORD']

    $phase = 'escritura atómica de .env'
    Set-EnvValues $new
    $envChanged = $true
} catch {
    $dbRollback = 'no necesario'
    $grafanaRollback = 'no necesario'
    if (-not $envChanged) {
        if ($grafanaChanged) {
            try { Set-GrafanaPassword $old['BASTION_GRAFANA_ADMIN_PASSWORD']; $grafanaRollback = 'correcto' } catch { $grafanaRollback = 'falló' }
        }
        if ($dbChanged) {
            try { Set-DatabasePasswords $old; $dbRollback = 'correcto' } catch { $dbRollback = 'falló' }
        }
    }
    $tempPath = Join-Path $root '.env.rotation.tmp'
    if (Test-Path -LiteralPath $tempPath) { Remove-Item -LiteralPath $tempPath -Force }
    throw "Rotación no completada durante la fase '$phase'. Restauración PostgreSQL: $dbRollback. Restauración Grafana: $grafanaRollback. No se imprimieron secretos."
}

docker compose -f .\docker-compose.yml -f .\docker-compose.observability.yml --profile observability up -d postgres grafana | Out-Null
if ($LASTEXITCODE -ne 0) {
    throw 'Las credenciales se rotaron y .env se actualizó, pero Compose no pudo recrear los contenedores. Ejecuta de nuevo el comando up de PostgreSQL y Grafana.'
}

Write-Output 'Credenciales locales rotadas. .env actualizado; los valores no se han mostrado.'
Write-Output 'Reinicia los cuatro servidores Spring Boot para que lean las nuevas credenciales.'
