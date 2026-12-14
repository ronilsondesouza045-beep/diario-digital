# install.ps1 - instala o APK por ADB e desliga os verificadores que bloqueiam
# o Play Protect. Uso:
#   powershell -ExecutionPolicy Bypass -File tool\install.ps1
#   powershell -ExecutionPolicy Bypass -File tool\install.ps1 -Restore
param(
    [string]$Apk = (Join-Path $PSScriptRoot "..\bridge.apk"),
    [switch]$Restore
)

$ErrorActionPreference = "Stop"

function Find-Adb {
    if ($env:ANDROID_HOME) {
        $c = Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
        if (Test-Path $c) { return $c }
    }
    $r = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
    if (Test-Path $r) { return $r }
    $g = Get-Command adb -ErrorAction SilentlyContinue
    if ($g) { return $g.Source }
    throw "adb nao encontrado. Instale as platform-tools do Android SDK."
}

$adb = Find-Adb
& $adb start-server | Out-Null

$devices = & $adb devices | Select-String "\sdevice$"
if (-not $devices) {
    Write-Host "Nenhum aparelho autorizado." -ForegroundColor Yellow
    Write-Host "Ative Opcoes do desenvolvedor > Depuracao USB e autorize este computador."
    exit 1
}

if ($Restore) {
    & $adb shell settings put global package_verifier_enable 1
    & $adb shell settings put global verifier_verify_adb_installs 1
    Write-Host "Verificadores religados." -ForegroundColor Green
    exit 0
}

Write-Host "Desligando verificadores..."
& $adb shell settings put global package_verifier_enable 0
& $adb shell settings put global verifier_verify_adb_installs 0
& $adb shell settings put secure install_non_market_apps 1

& $adb uninstall com.diario.bridge 2>$null | Out-Null

Write-Host "Instalando $Apk ..."
& $adb install -r -d $Apk
if ($LASTEXITCODE -ne 0) {
    Write-Host "Falhou." -ForegroundColor Yellow
    Write-Host "Samsung: Ajustes > Seguranca e privacidade > Auto Blocker > desligar."
    Write-Host "Xiaomi: Ajustes > Privacidade > Protecao > desligar varredura + 'Instalar via USB'."
    exit $LASTEXITCODE
}

Write-Host "OK. Abra o app, ative o acesso a notificacoes e mande /start no bot." -ForegroundColor Green
