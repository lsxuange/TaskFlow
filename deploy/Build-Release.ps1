# Windows PowerShell 5.1+. Run from a trusted checkout with dependencies installed.
[CmdletBinding()]
param(
    [ValidatePattern('^[0-9]+\.[0-9]+\.[0-9]+$')][string]$Tag = '1.0.0',
    [switch]$ReuseBuilds
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$backend = "taskflow-backend:$Tag"
$previousApi = $env:VITE_API_BASE_URL
function Invoke-Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed (exit $LASTEXITCODE)" }
}
Push-Location $root
try {
    $endpoint = docker context inspect --format '{{.Endpoints.docker.Host}}'
    if ($LASTEXITCODE -ne 0 -or $endpoint -notlike 'npipe:*' -or $env:DOCKER_HOST) {
        throw 'Select a local Docker Desktop context and unset DOCKER_HOST first.'
    }
    $out = Join-Path $root ("delivery\taskflow-$Tag-" + (Get-Date -Format 'yyyyMMdd-HHmmss'))
    if (Test-Path -LiteralPath $out) { throw "Already exists: $out" }
    if (-not $ReuseBuilds) {
        Invoke-Checked docker @('buildx','build','--platform','linux/amd64','--load','-t',$backend,'./backend')
        $env:VITE_API_BASE_URL = '/api'
        Invoke-Checked npm.cmd @('--prefix','frontend','run','build')
        Invoke-Checked npm.cmd @('--prefix','mobile','run','build:h5')
    }
    foreach ($image in @($backend, 'mysql:8.4')) {
        $platform = docker image inspect --format '{{.Os}}/{{.Architecture}}' $image
        if ($LASTEXITCODE -ne 0 -or $platform -ne 'linux/amd64') { throw "Missing linux/amd64 image: $image" }
        Invoke-Checked docker @('image','inspect','--format','{{.RepoTags}} {{.Os}}/{{.Architecture}} {{.Size}} bytes {{.Id}}',$image)
    }
    foreach ($dir in @('frontend/dist','mobile/dist/build/h5')) {
        $prefix = if ($dir -eq 'frontend/dist') { '/' } else { '/h5/' }
        $html = [IO.File]::ReadAllText((Join-Path $root "$dir/index.html"))
        if (-not $html.Contains('src="' + $prefix + 'assets/')) { throw "Unexpected asset base: $dir" }
        $js = (Get-ChildItem "$dir/assets" -File -Filter '*.js' | ForEach-Object { [IO.File]::ReadAllText($_.FullName) }) -join "`n"
        $apiPattern = if ($prefix -eq '/') { 'baseURL:\s*"/api"' } else { '`/api\$\{' }
        if ($js -match '(localhost|127\.0\.0\.1):18080|[A-Za-z]:/Git/api' -or $js -notmatch $apiPattern) {
            throw "Check API URL in $dir (or review the bundle check after a toolchain upgrade)"
        }
    }
    New-Item -ItemType Directory -Path $out | Out-Null
    $entries = @("taskflow-backend-$Tag-amd64.tar", 'mysql-8.4-amd64.tar', 'pc.tar.gz', 'h5.tar.gz', 'config.tar.gz')
    Invoke-Checked docker @('image','save','--platform','linux/amd64','-o',(Join-Path $out $entries[0]),$backend)
    Invoke-Checked docker @('image','save','--platform','linux/amd64','-o',(Join-Path $out $entries[1]),'mysql:8.4')
    Invoke-Checked tar.exe @('-czf',(Join-Path $out $entries[2]),'-C','frontend/dist','index.html','assets','static')
    Invoke-Checked tar.exe @('-czf',(Join-Path $out $entries[3]),'-C','mobile/dist/build/h5','index.html','assets','static')
    Invoke-Checked tar.exe @('-czf',(Join-Path $out $entries[4]),'docker-compose.yml','deploy/.env.example','deploy/02-grants.sql','deploy/nginx-taskflow.conf','deploy/README.md','sql/schema.sql')
    $checksums = foreach ($file in $entries) {
        $hash = (Get-FileHash -Algorithm SHA256 -LiteralPath (Join-Path $out $file)).Hash.ToLowerInvariant()
        "$hash  $file"
    }
    [IO.File]::WriteAllText((Join-Path $out 'SHA256SUMS'), ($checksums -join "`n") + "`n", [Text.Encoding]::ASCII)
    Write-Output "Release: $out"
} finally {
    $env:VITE_API_BASE_URL = $previousApi
    Pop-Location
}
