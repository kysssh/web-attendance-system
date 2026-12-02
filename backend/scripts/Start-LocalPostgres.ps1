[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [string] $PostgresBin,
    [ValidatePattern('^[a-z0-9-]+$')]
    [string] $Cluster = 'attendance-dev',
    [ValidateRange(1024, 65535)]
    [int] $Port = 55432
)

$ErrorActionPreference = 'Stop'
if (-not $env:SPRING_DATASOURCE_PASSWORD -or $env:SPRING_DATASOURCE_PASSWORD -match '[\r\n]') {
    throw 'Define SPRING_DATASOURCE_PASSWORD con una contraseña local de una sola línea.'
}

$postgres = (Resolve-Path -LiteralPath $PostgresBin).ProviderPath
$backend = Split-Path -Parent $PSScriptRoot
$repo = Split-Path -Parent $backend
$clusterHome = New-Item -ItemType Directory -Force -Path (Join-Path $repo ".dev-tools\postgres\$Cluster")
$data = Join-Path $clusterHome.FullName 'data'
$control = Join-Path $postgres 'pg_ctl.exe'

if (-not (Test-Path -LiteralPath (Join-Path $data 'PG_VERSION'))) {
    $passwordFile = Join-Path $clusterHome.FullName ([guid]::NewGuid().ToString() + '.tmp')
    try {
        [IO.File]::WriteAllText($passwordFile, $env:SPRING_DATASOURCE_PASSWORD + [Environment]::NewLine, [Text.UTF8Encoding]::new($false))
        & (Join-Path $postgres 'initdb.exe') -D $data -U attendance --auth=scram-sha-256 --encoding=UTF8 --locale=C "--pwfile=$passwordFile"
        if ($LASTEXITCODE -ne 0) { throw 'initdb no pudo preparar el clúster local.' }
    } finally {
        Remove-Item -LiteralPath $passwordFile -ErrorAction SilentlyContinue
    }
}

& $control -D $data status *> $null
if ($LASTEXITCODE -ne 0) {
    & $control -D $data -l (Join-Path $clusterHome.FullName 'postgres.log') -o "-h 127.0.0.1 -p $Port" -w start
    if ($LASTEXITCODE -ne 0) { throw "PostgreSQL no pudo iniciar. Revisa el log de $Cluster." }
}

$previousPassword = $env:PGPASSWORD
$env:PGPASSWORD = $env:SPRING_DATASOURCE_PASSWORD
try {
    $database = & (Join-Path $postgres 'psql.exe') -X -h 127.0.0.1 -p $Port -U attendance -d postgres -Atc "SELECT 1 FROM pg_database WHERE datname = 'attendance'"
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo autenticar contra el clúster local.' }
    if ($database -ne '1') {
        & (Join-Path $postgres 'createdb.exe') -h 127.0.0.1 -p $Port -U attendance attendance
        if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear la base attendance.' }
    }
} finally {
    $env:PGPASSWORD = $previousPassword
}

$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://127.0.0.1:$Port/attendance"
$env:SPRING_DATASOURCE_USERNAME = 'attendance'
Write-Host "PostgreSQL disponible en 127.0.0.1:$Port, base attendance."
