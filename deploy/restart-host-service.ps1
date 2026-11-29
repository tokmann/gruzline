param(
    [ValidateSet('identity-service', 'order-service', 'trip-service', 'document-service', 'notification-service', 'gateway')]
    [string]$Module = 'document-service',
    [string]$LogsDirectory = '',
    [switch]$FailWaybillCreation
)

$ErrorActionPreference = 'Stop'
$taskProjectRoot = Split-Path -Parent $PSScriptRoot
if (-not $LogsDirectory) { $LogsDirectory = Join-Path $taskProjectRoot 'logs\host' }
$LogsDirectory = [System.IO.Path]::GetFullPath($LogsDirectory)
$taskManifestPath = Join-Path $LogsDirectory 'processes.json'
$taskManifest = Get-Content -LiteralPath $taskManifestPath -Raw | ConvertFrom-Json
if ($taskManifest.owner -ne 'gruzline-host-services' -or $taskManifest.project -ne $taskProjectRoot) {
    throw 'Манифест не принадлежит этому экземпляру проекта ГрузЛайн.'
}
$taskEntry = @($taskManifest.processes | Where-Object { $_.module -eq $Module })
if ($taskEntry.Count -ne 1) { throw "В манифесте нет единственной записи для $Module" }
$taskEntry = $taskEntry[0]
$taskProcess = Get-Process -Id $taskEntry.pid -ErrorAction SilentlyContinue
if ($taskProcess) {
    $taskExpectedTime = if ($taskEntry.startTimeUtc -is [DateTime]) {
        $taskEntry.startTimeUtc.ToUniversalTime()
    } else {
        [DateTime]::Parse([string]$taskEntry.startTimeUtc, [Globalization.CultureInfo]::InvariantCulture,
            [Globalization.DateTimeStyles]::RoundtripKind).ToUniversalTime()
    }
    $taskProcessInfo = Get-CimInstance Win32_Process -Filter "ProcessId = $($taskEntry.pid)"
    if ([Math]::Abs(($taskProcess.StartTime.ToUniversalTime() - $taskExpectedTime).TotalSeconds) -gt 1 -or
        -not $taskProcessInfo.CommandLine -or -not $taskProcessInfo.CommandLine.Contains($taskEntry.jar) -or
        $taskProcessInfo.ExecutablePath -ne $taskEntry.java) {
        throw "Владелец PID $($taskEntry.pid) не подтвержден; процесс не остановлен."
    }
    Stop-Process -Id $taskEntry.pid -ErrorAction Stop
    $taskProcess.WaitForExit(10000) | Out-Null
    if (-not $taskProcess.HasExited) { throw "Процесс $($taskEntry.pid) не завершился" }
}
$taskOldKey = $env:TMS_JWT_KEY_FILE
$taskOldFailure = $env:FAIL_WAYBILL_CREATION
try {
    $env:TMS_JWT_KEY_FILE = Join-Path $LogsDirectory 'jwt-rsa.json'
    $env:FAIL_WAYBILL_CREATION = if ($FailWaybillCreation) { 'true' } else { 'false' }
    $taskArguments = @('-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-jar', ('"' + $taskEntry.jar + '"'))
    $taskStamp = Get-Date -Format 'yyyyMMdd-HHmmss'
    $taskProcess = Start-Process -FilePath $taskEntry.java -ArgumentList $taskArguments -WorkingDirectory $taskProjectRoot `
        -RedirectStandardOutput (Join-Path $LogsDirectory "$Module.$taskStamp.out.log") `
        -RedirectStandardError (Join-Path $LogsDirectory "$Module.$taskStamp.err.log") -WindowStyle Hidden -PassThru
    $taskEntry.pid = $taskProcess.Id
    $taskEntry.startTimeUtc = $taskProcess.StartTime.ToUniversalTime().ToString('o')
    $taskManifest | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $taskManifestPath -Encoding utf8
    Write-Output "$Module : запущен PID $($taskProcess.Id); FAIL_WAYBILL_CREATION=$($env:FAIL_WAYBILL_CREATION)"
}
finally {
    $env:TMS_JWT_KEY_FILE = $taskOldKey
    $env:FAIL_WAYBILL_CREATION = $taskOldFailure
}
