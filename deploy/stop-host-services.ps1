param([string]$LogsDirectory = '')

$ErrorActionPreference = 'Stop'
$taskProjectRoot = Split-Path -Parent $PSScriptRoot
if (-not $LogsDirectory) { $LogsDirectory = Join-Path $taskProjectRoot 'logs\host' }
$taskManifestPath = Join-Path ([System.IO.Path]::GetFullPath($LogsDirectory)) 'processes.json'
if (-not (Test-Path -LiteralPath $taskManifestPath)) { throw "Не найден манифест: $taskManifestPath" }
$taskManifest = Get-Content -LiteralPath $taskManifestPath -Raw | ConvertFrom-Json
if ($taskManifest.owner -ne 'gruzline-host-services' -or $taskManifest.project -ne $taskProjectRoot) {
    throw 'Манифест не принадлежит этому экземпляру проекта ГрузЛайн.'
}
$taskFailures = @()
foreach ($taskEntry in $taskManifest.processes) {
    $taskProcess = Get-Process -Id $taskEntry.pid -ErrorAction SilentlyContinue
    if (-not $taskProcess) { Write-Output "$($taskEntry.module): уже остановлен"; continue }
    $taskExpectedTime = if ($taskEntry.startTimeUtc -is [DateTime]) {
        $taskEntry.startTimeUtc.ToUniversalTime()
    } else {
        [DateTime]::Parse([string]$taskEntry.startTimeUtc, [Globalization.CultureInfo]::InvariantCulture,
            [Globalization.DateTimeStyles]::RoundtripKind).ToUniversalTime()
    }
    $taskActualTime = $taskProcess.StartTime.ToUniversalTime()
    $taskProcessInfo = Get-CimInstance Win32_Process -Filter "ProcessId = $($taskEntry.pid)"
    if ([Math]::Abs(($taskActualTime - $taskExpectedTime).TotalSeconds) -gt 1 -or
        -not $taskProcessInfo.CommandLine -or -not $taskProcessInfo.CommandLine.Contains($taskEntry.jar) -or
        $taskProcessInfo.ExecutablePath -ne $taskEntry.java) {
        $taskFailures += "PID $($taskEntry.pid): владелец процесса не подтвержден, остановка пропущена"
        continue
    }
    Stop-Process -Id $taskEntry.pid -ErrorAction Stop
    $taskProcess.WaitForExit(10000) | Out-Null
    if (-not $taskProcess.HasExited) {
        $taskFailures += "PID $($taskEntry.pid): процесс не завершился за 10 секунд"
        continue
    }
    Write-Output "$($taskEntry.module): остановлен PID $($taskEntry.pid)"
}
$taskManifest | Add-Member -NotePropertyName stopAttemptAt -NotePropertyValue ([DateTimeOffset]::Now.ToString('o')) -Force
$taskManifest | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $taskManifestPath -Encoding utf8
if ($taskFailures.Count -gt 0) { throw ($taskFailures -join '; ') }
