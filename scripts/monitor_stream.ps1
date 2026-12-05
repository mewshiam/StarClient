# PowerShell script to monitor live TeamSpeak 6 desktop & StarClient Android WebRTC negotiation
param(
    [string]$DeviceTarget = ""
)

$adb = if ($env:ANDROID_HOME) {
    Join-Path $env:ANDROID_HOME "platform-tools\adb.exe"
} else {
    "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
}
$tsLogsDir = "$env:LOCALAPPDATA\TeamSpeak\Logs\Default"

Write-Host "=== StarClient TS6 + Android WebRTC Monitor ===" -ForegroundColor Cyan
if ($DeviceTarget) {
    Write-Host "Connecting to ADB target: $DeviceTarget..." -ForegroundColor Gray
    & $adb connect $DeviceTarget | Out-Null
}

$latestTsLog = Get-ChildItem -Path $tsLogsDir -Filter "ts5client_*.log" -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending |
    Select-Object -First 1
if ($latestTsLog) {
    Write-Host "Detected desktop TS6 log: $($latestTsLog.Name)" -ForegroundColor Green
} else {
    Write-Host "No desktop TS6 logs found in $tsLogsDir" -ForegroundColor Yellow
}

Write-Host "`n[Streaming Android logcat for StarClient WebRTC/Service... Press Ctrl+C to exit]`n" -ForegroundColor Cyan

$adbArgs = if ($DeviceTarget) { @("-s", $DeviceTarget) } else { @() }
& $adb @adbArgs logcat -c
& $adb @adbArgs logcat -v time WebRtcManager:I WebRtcVideoView:I TeamSpeakService:I StarClientService:I *:S
