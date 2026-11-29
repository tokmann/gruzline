# Проверка восстановления order-service и сохранения данных PostgreSQL.
# Удаляет только поды учебного namespace gruzline в локальном Docker Desktop.
param(
    [string]$OutputDirectory = '',
    [string]$ApiUrl = 'http://localhost:30080'
)

$ErrorActionPreference = 'Stop'
if ((& kubectl config current-context) -ne 'docker-desktop') {
    throw 'Проверка допускается только в локальном контексте docker-desktop.'
}
function Invoke-Kube {
    param([string[]]$Arguments)
    $taskOutput = & kubectl --context docker-desktop -n gruzline @Arguments
    if ($LASTEXITCODE -ne 0) { throw "kubectl завершился с кодом $LASTEXITCODE" }
    return $taskOutput
}
function Read-Order {
    param([string]$OrderId, [hashtable]$Headers)
    return Invoke-RestMethod -Uri "$ApiUrl/api/orders/$OrderId" -Headers $Headers -TimeoutSec 30
}
function Assert-OrderPreserved {
    param($Expected, [hashtable]$Headers)
    $taskActualOrder = $null
    for ($taskAttempt = 0; $taskAttempt -lt 30; $taskAttempt++) {
        try { $taskActualOrder = Read-Order -OrderId $Expected.id -Headers $Headers; break }
        catch { if ($taskAttempt -eq 29) { throw }; Start-Sleep -Seconds 2 }
    }
    if ($taskActualOrder.id -ne $Expected.id -or $taskActualOrder.number -ne $Expected.number -or $taskActualOrder.status -ne $Expected.status) {
        throw 'Ранее созданная заявка изменилась после восстановления'
    }
    Write-Output "Сохранение заявки $($Expected.number): PASS"
}
$taskTimer = [Diagnostics.Stopwatch]::StartNew()
Invoke-Kube @('rollout','status','deployment/order-service','--timeout=300s') | Write-Output
Invoke-Kube @('rollout','status','statefulset/postgres','--timeout=300s') | Write-Output
$taskLogin = Invoke-RestMethod -Method Post -Uri "$ApiUrl/api/auth/login" -ContentType 'application/json' -Body '{"email":"shipper@demo.ru","password":"Demo1234!"}' -TimeoutSec 30
$taskApiHeaders = @{ Authorization = "Bearer $($taskLogin.token)" }
$taskOrders = Invoke-RestMethod -Uri "$ApiUrl/api/orders?size=1" -Headers $taskApiHeaders -TimeoutSec 30
if (-not $taskOrders.items -or @($taskOrders.items).Count -eq 0) { throw 'Сначала выполните DemoDataSeeder: необходима существующая заявка' }
$taskOrderBefore = Read-Order -OrderId $taskOrders.items[0].id -Headers $taskApiHeaders
$taskPodJson = Invoke-Kube @('get','pods','-l','app=order-service','-o','json')
$taskPod = @(($taskPodJson | ConvertFrom-Json).items | Where-Object { -not $_.metadata.deletionTimestamp })[0]
if (-not $taskPod.metadata.name) { throw 'Под order-service не найден' }
$taskOldUid = $taskPod.metadata.uid
Invoke-Kube @('delete','pod',$taskPod.metadata.name) | Write-Output
Invoke-Kube @('rollout','status','deployment/order-service','--timeout=300s') | Write-Output
$taskNewJson = Invoke-Kube @('get','pods','-l','app=order-service','-o','json')
$taskNewUid = @(($taskNewJson | ConvertFrom-Json).items | Where-Object { -not $_.metadata.deletionTimestamp })[0].metadata.uid
if (-not $taskNewUid -or $taskOldUid -eq $taskNewUid) { throw 'UID пода не изменился' }
Write-Output "Восстановление order-service: PASS ($taskOldUid -> $taskNewUid)"
Assert-OrderPreserved -Expected $taskOrderBefore -Headers $taskApiHeaders

$taskMarker = [Guid]::NewGuid().ToString()
$taskPostgresBefore = (Invoke-Kube @('get','pod','postgres-0','-o','json') | ConvertFrom-Json).metadata.uid
$taskPvcBefore = Invoke-Kube @('get','pvc','data-postgres-0','-o','json') | ConvertFrom-Json
if ($taskPvcBefore.status.phase -ne 'Bound') { throw 'PVC PostgreSQL не находится в Bound' }
$taskPrepareSql = "CREATE TABLE IF NOT EXISTS public.gruzline_deployment_probe (id text PRIMARY KEY); INSERT INTO public.gruzline_deployment_probe VALUES ('$taskMarker');"
Invoke-Kube @('exec','postgres-0','--','psql','-U','postgres','-d','postgres','-v','ON_ERROR_STOP=1','-c',$taskPrepareSql) | Write-Output
Invoke-Kube @('delete','pod','postgres-0') | Write-Output
Invoke-Kube @('rollout','status','statefulset/postgres','--timeout=300s') | Write-Output
$taskPostgresAfter = (Invoke-Kube @('get','pod','postgres-0','-o','json') | ConvertFrom-Json).metadata.uid
$taskPvcAfter = Invoke-Kube @('get','pvc','data-postgres-0','-o','json') | ConvertFrom-Json
if (-not $taskPostgresAfter -or $taskPostgresBefore -eq $taskPostgresAfter) { throw 'Под PostgreSQL не пересоздан' }
if ($taskPvcBefore.metadata.uid -ne $taskPvcAfter.metadata.uid -or $taskPvcBefore.spec.volumeName -ne $taskPvcAfter.spec.volumeName) {
    throw 'Постоянный том PostgreSQL изменился'
}
$taskActual = Invoke-Kube @('exec','postgres-0','--','psql','-U','postgres','-d','postgres','-tAc',"SELECT id FROM public.gruzline_deployment_probe WHERE id='$taskMarker'")
if (($taskActual | Out-String).Trim() -ne $taskMarker) { throw 'Сохранение контрольной записи не подтверждено' }
Invoke-Kube @('exec','postgres-0','--','psql','-U','postgres','-d','postgres','-v','ON_ERROR_STOP=1','-c',"DELETE FROM public.gruzline_deployment_probe WHERE id='$taskMarker'") | Write-Output
Write-Output 'Сохранение данных после пересоздания postgres-0: PASS'
Assert-OrderPreserved -Expected $taskOrderBefore -Headers $taskApiHeaders
Invoke-Kube @('wait','--for=condition=Ready','pods','--all','--timeout=180s') | Write-Output
Invoke-Kube @('get','pods,pvc','-o','wide') | Write-Output
$taskTimer.Stop()
if (-not $OutputDirectory) { $OutputDirectory = Join-Path (Split-Path -Parent $PSScriptRoot) 'logs\kubernetes' }
New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
[ordered]@{
    checkedAt = [DateTimeOffset]::Now.ToString('o')
    context = 'docker-desktop'
    namespace = 'gruzline'
    orderRecovery = 'PASS'
    orderOldUid = $taskOldUid
    orderNewUid = $taskNewUid
    postgresRecovery = 'PASS'
    postgresOldUid = $taskPostgresBefore
    postgresNewUid = $taskPostgresAfter
    pvcUid = $taskPvcAfter.metadata.uid
    persistentVolume = $taskPvcAfter.spec.volumeName
    markerPreserved = $true
    businessOrderPreserved = $true
    businessOrderId = $taskOrderBefore.id
    businessOrderNumber = $taskOrderBefore.number
    businessOrderStatus = [string]$taskOrderBefore.status
    elapsedSeconds = [Math]::Round($taskTimer.Elapsed.TotalSeconds, 2)
} | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $OutputDirectory 'k8s-verification.json') -Encoding utf8
