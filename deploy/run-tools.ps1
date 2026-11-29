param(
    [ValidateSet('Seed', 'E2E', 'SagaFailure')]
    [string]$Scenario = 'E2E',
    [string]$ApiUrl = 'http://localhost:8080',
    [string]$OrderUrl = 'http://localhost:8082',
    [string]$JavaHome = ''
)

$ErrorActionPreference = 'Stop'
$taskProjectRoot = Split-Path -Parent $PSScriptRoot
$taskClasses = @{
    Seed = 'ru.tms.tools.DemoDataSeeder'
    E2E = 'ru.tms.tools.E2eScenario'
    SagaFailure = 'ru.tms.tools.SagaFailureScenario'
}
if (-not $JavaHome) { $JavaHome = $env:JAVA_HOME }
if (-not $JavaHome) { throw 'Укажите JAVA_HOME для JDK 21 или новее либо передайте -JavaHome <каталог JDK>.' }
$JavaHome = [IO.Path]::GetFullPath($JavaHome)
$taskJava = Join-Path $JavaHome 'bin\java.exe'
$taskJavaRelease = Join-Path $JavaHome 'release'
if (-not (Test-Path -LiteralPath $taskJava) -or -not (Test-Path -LiteralPath (Join-Path $JavaHome 'bin\javac.exe')) -or -not (Test-Path -LiteralPath $taskJavaRelease)) {
    throw "Не найден полный JDK: $JavaHome"
}
$taskJavaVersion = [regex]::Match((Get-Content -LiteralPath $taskJavaRelease -Raw), 'JAVA_VERSION="(\d+)')
if (-not $taskJavaVersion.Success -or [int]$taskJavaVersion.Groups[1].Value -lt 21) {
    throw "Нужен JDK 21 или новее. Выбран $JavaHome. Используйте -JavaHome <каталог JDK>."
}
$taskPreviousJavaHome = $env:JAVA_HOME
$taskPreviousApiUrl = $env:TMS_API_URL
$taskPreviousOrderUrl = $env:TMS_ORDER_URL

Push-Location $taskProjectRoot
try {
    $env:JAVA_HOME = $JavaHome
    & '.\mvnw.cmd' -B -q -pl tms-tools compile dependency:build-classpath '-Dmdep.outputFile=cp.txt'
    if ($LASTEXITCODE -ne 0) {
        throw "Maven завершился с кодом $LASTEXITCODE"
    }
    $taskDependencies = (Get-Content -LiteralPath 'tms-tools\cp.txt' -Raw).Trim()
    $taskClasspath = (Join-Path $taskProjectRoot 'tms-tools\target\classes') + ';' + $taskDependencies
    $env:TMS_API_URL = $ApiUrl
    $env:TMS_ORDER_URL = $OrderUrl
    & $taskJava '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' '-Dstderr.encoding=UTF-8' -cp $taskClasspath $taskClasses[$Scenario]
    $taskExitCode = $LASTEXITCODE
}
finally {
    $env:JAVA_HOME = $taskPreviousJavaHome
    $env:TMS_API_URL = $taskPreviousApiUrl
    $env:TMS_ORDER_URL = $taskPreviousOrderUrl
    Pop-Location
}
exit $taskExitCode
