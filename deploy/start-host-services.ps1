param(
    [string]$JavaPath = '',
    [string]$LogsDirectory = '',
    [switch]$FailWaybillCreation
)

$ErrorActionPreference = 'Stop'
$taskProjectRoot = Split-Path -Parent $PSScriptRoot
if (-not $JavaPath) {
    $JavaPath = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { (Get-Command java -ErrorAction Stop).Source }
}
if (-not (Test-Path -LiteralPath $JavaPath -PathType Leaf)) {
    throw "Не найден Java: $JavaPath"
}
$taskJavaRelease = Join-Path (Split-Path -Parent (Split-Path -Parent $JavaPath)) 'release'
if (-not (Test-Path -LiteralPath $taskJavaRelease)) { throw 'Укажите -JavaPath с полным путем к bin\java.exe установленного JDK 21 или новее.' }
$taskJavaVersion = [regex]::Match((Get-Content -LiteralPath $taskJavaRelease -Raw), 'JAVA_VERSION="(\d+)')
if (-not $taskJavaVersion.Success -or [int]$taskJavaVersion.Groups[1].Value -lt 21) { throw "Нужна Java 21 или новее. Выбрана $JavaPath." }
if (-not $LogsDirectory) { $LogsDirectory = Join-Path $taskProjectRoot 'logs\host' }
$LogsDirectory = [System.IO.Path]::GetFullPath($LogsDirectory)
New-Item -ItemType Directory -Path $LogsDirectory -Force | Out-Null
$taskManifestPath = Join-Path $LogsDirectory 'processes.json'
if (Test-Path -LiteralPath $taskManifestPath) {
    $taskExisting = Get-Content -LiteralPath $taskManifestPath -Raw | ConvertFrom-Json
    foreach ($taskEntry in $taskExisting.processes) {
        $taskProcess = Get-Process -Id $taskEntry.pid -ErrorAction SilentlyContinue
        if ($taskProcess) {
            throw "PID $($taskEntry.pid) из существующего манифеста еще активен. Сначала используйте stop-host-services.ps1 с тем же LogsDirectory."
        }
    }
}

$taskModules = 'identity-service', 'order-service', 'trip-service', 'document-service', 'notification-service', 'gateway'
$taskJars = foreach ($taskModule in $taskModules) {
    $taskJar = Join-Path $taskProjectRoot "$taskModule\target\$taskModule-1.0.0.jar"
    if (-not (Test-Path -LiteralPath $taskJar -PathType Leaf)) { throw "Сначала соберите проект: отсутствует $taskJar" }
    [pscustomobject]@{ module = $taskModule; jar = $taskJar }
}
$taskManifest = [ordered]@{
    owner = 'gruzline-host-services'
    project = $taskProjectRoot
    startedAt = [DateTimeOffset]::Now.ToString('o')
    processes = @()
}
$taskOldKey = $env:TMS_JWT_KEY_FILE
$taskOldFailure = $env:FAIL_WAYBILL_CREATION
try {
    $env:TMS_JWT_KEY_FILE = Join-Path $LogsDirectory 'jwt-rsa.json'
    $env:FAIL_WAYBILL_CREATION = if ($FailWaybillCreation) { 'true' } else { 'false' }
    foreach ($taskJarInfo in $taskJars) {
        $taskArguments = @('-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-jar', ('"' + $taskJarInfo.jar + '"'))
        $taskProcess = Start-Process -FilePath $JavaPath -ArgumentList $taskArguments -WorkingDirectory $taskProjectRoot `
            -RedirectStandardOutput (Join-Path $LogsDirectory "$($taskJarInfo.module).out.log") `
            -RedirectStandardError (Join-Path $LogsDirectory "$($taskJarInfo.module).err.log") -WindowStyle Hidden -PassThru
        $taskManifest.processes += [ordered]@{
            module = $taskJarInfo.module
            pid = $taskProcess.Id
            jar = $taskJarInfo.jar
            java = [System.IO.Path]::GetFullPath($JavaPath)
            startTimeUtc = $taskProcess.StartTime.ToUniversalTime().ToString('o')
        }
        $taskManifest | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $taskManifestPath -Encoding utf8
        Write-Output "$($taskJarInfo.module): запущен PID $($taskProcess.Id)"
    }
}
finally {
    $env:TMS_JWT_KEY_FILE = $taskOldKey
    $env:FAIL_WAYBILL_CREATION = $taskOldFailure
}
Write-Output "Манифест процессов: $taskManifestPath"
Write-Output 'Запуск процессов завершен. Готовность проверяется отдельно через /actuator/health/readiness.'
