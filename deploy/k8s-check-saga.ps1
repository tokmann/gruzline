# Управляемый отказ Document Service с обязательным восстановлением штатного режима.
param(
    [string]$ApiUrl = 'http://localhost:30080',
    [string]$JavaHome = '',
    [string]$OutputDirectory = ''
)

$ErrorActionPreference = 'Stop'
if ((& kubectl config current-context) -ne 'docker-desktop') {
    throw 'Сценарий допускается только в локальном контексте docker-desktop.'
}
function Invoke-Kube {
    param([string[]]$Arguments)
    & kubectl --context docker-desktop -n gruzline @Arguments
    if ($LASTEXITCODE -ne 0) { throw "kubectl завершился с кодом $LASTEXITCODE" }
}
if (-not $OutputDirectory) { $OutputDirectory = Join-Path (Split-Path -Parent $PSScriptRoot) 'logs\kubernetes' }
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
$taskScenarioExit = 1
try {
    Invoke-Kube @('set','env','deployment/document-service','FAIL_WAYBILL_CREATION=true')
    Invoke-Kube @('rollout','status','deployment/document-service','--timeout=300s')
    & (Join-Path $PSScriptRoot 'run-tools.ps1') SagaFailure -JavaHome $JavaHome -ApiUrl $ApiUrl 2>&1 |
        Tee-Object -FilePath (Join-Path $OutputDirectory 'saga-failure-kubernetes.log')
    $taskScenarioExit = $LASTEXITCODE
}
finally {
    Invoke-Kube @('set','env','deployment/document-service','FAIL_WAYBILL_CREATION-')
    Invoke-Kube @('rollout','status','deployment/document-service','--timeout=300s')
    Write-Output 'Document Service возвращен в штатный режим; rollout завершен.'
}
if ($taskScenarioExit -ne 0) { throw "Сценарий саги завершился с кодом $taskScenarioExit" }
