# Équivalent Windows PowerShell de etape.sh : .\scripts\etape.ps1 <1|2|3|4|5|7|8|down> [variante]
param([Parameter(Mandatory=$true)][string]$Cmd, [string]$Variant = "")
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
$dirs = @{ "1"="etape-01-philosophes-gates"; "2"="etape-02-superviseur-naif"; "3"="etape-03-section-critique";
           "4"="etape-04-protocole-jetons"; "5"="etape-05-zookeeper"; "7"="etape-07-master-worker"; "8"="etape-08-devops" }
function Compose($dir, [string[]]$args) { docker compose --env-file .env -f "$dir/docker-compose.yml" @args }
if ($Cmd -eq "down") {
    foreach ($d in $dirs.Values) { if (Test-Path "$d/docker-compose.yml") { Compose $d @("down","-v","--remove-orphans") } }
    exit 0
}
$dir = $dirs[$Cmd]
if (-not $dir) { throw "étape inconnue : $Cmd" }
foreach ($d in $dirs.Values) { if (Test-Path "$d/docker-compose.yml") { Compose $d @("down","-v","--remove-orphans") 2>$null } }
if ($Cmd -eq "2" -and $Variant -eq "interblocage") {
    $env:RACE_WINDOW_MS="0"; $env:DELAY_BETWEEN_FORKS_MS="1500"; $env:THINK_MIN_MS="100"; $env:THINK_MAX_MS="400"; $env:EAT_MIN_MS="100"; $env:EAT_MAX_MS="200"
}
$env:VARIANTE = $Variant
Compose $dir @("up","--build","-d")
Write-Host "Étape $Cmd démarrée : http://localhost:8080"
