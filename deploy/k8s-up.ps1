# Развертывание учебного стенда в Kubernetes Docker Desktop.
param([switch]$SkipBuild)

$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
function Invoke-Native {
    param([string]$Command, [string[]]$Arguments)
    if ($Command -eq 'kubectl') { & kubectl --context docker-desktop @Arguments }
    else { & $Command @Arguments }
    if ($LASTEXITCODE -ne 0) { throw "$Command завершился с кодом $LASTEXITCODE" }
}
$taskContext = & kubectl config current-context
if ($LASTEXITCODE -ne 0 -or $taskContext -ne 'docker-desktop') {
    throw 'Включите Kubernetes в Docker Desktop и выберите контекст docker-desktop.'
}
Invoke-Native docker @('info', '--format', '{{.ServerVersion}}')
$taskServices = 'identity-service','order-service','trip-service','document-service','notification-service','gateway'
foreach ($taskService in $taskServices) {
    if ($SkipBuild) { Invoke-Native docker @('image','inspect',"gruzline/${taskService}:1.0.0",'--format','{{.Id}}') }
    else { Invoke-Native docker @('build','-t',"gruzline/${taskService}:1.0.0",'--build-arg',"MODULE=$taskService",'.') }
}
if ($SkipBuild) { Invoke-Native docker @('image','inspect','gruzline/web:1.0.0','--format','{{.Id}}') }
else { Invoke-Native docker @('build','-t','gruzline/web:1.0.0','-f','infra/web/Dockerfile','.') }
Invoke-Native kubectl @('apply','-f','k8s/namespace.yaml')
$taskConfig = & kubectl --context docker-desktop -n gruzline create configmap postgres-init --from-file=infra/postgres/init.sql --dry-run=client -o yaml
if ($LASTEXITCODE -ne 0) { throw 'Не удалось подготовить postgres-init' }
$taskConfig | & kubectl --context docker-desktop apply -f -
if ($LASTEXITCODE -ne 0) { throw 'Не удалось применить postgres-init' }
Invoke-Native kubectl @('apply','-k','k8s')
Invoke-Native kubectl @('-n','gruzline','rollout','status','statefulset/postgres','--timeout=300s')
foreach ($taskDeployment in @('redis') + $taskServices + @('web')) {
    Invoke-Native kubectl @('-n','gruzline','rollout','status',"deployment/$taskDeployment",'--timeout=600s')
}
Invoke-Native kubectl @('-n','gruzline','get','pods','-o','wide')
Write-Host 'Веб-клиент: http://localhost:30080'
