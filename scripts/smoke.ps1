param(
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"

$adminLoginBody = @{
    username = "admin"
    password = "admin123"
} | ConvertTo-Json -Compress
$adminLogin = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/auth/login" -ContentType "application/json" -Body $adminLoginBody
$adminToken = $adminLogin.data.token

$rand = Get-Random -Minimum 1000 -Maximum 9999
$userName = "u$rand"
$registerBody = @{
    username = $userName
    password = "123456"
} | ConvertTo-Json -Compress
$userResp = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/auth/register" -ContentType "application/json" -Body $registerBody
$userToken = $userResp.data.token

$start = (Get-Date).AddHours(-12).ToString("yyyy-MM-ddTHH:mm:ss")
$end = (Get-Date).AddHours(12).ToString("yyyy-MM-ddTHH:mm:ss")
$createActivityBody = @{
    title = "Demo Coupon"
    description = "Smoke Test"
    totalStock = 2
    startTime = $start
    endTime = $end
} | ConvertTo-Json -Compress

$activityResp = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/admin/activities" -Headers @{Authorization="Bearer $adminToken"} -ContentType "application/json" -Body $createActivityBody
$activityId = $activityResp.data.id

Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/admin/activities/$activityId/publish" -Headers @{Authorization="Bearer $adminToken"} | Out-Null

$seckillResp = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/seckill/$activityId/attempt" -Headers @{Authorization="Bearer $userToken"}
$orderNo = $seckillResp.data.orderNo

Start-Sleep -Seconds 1
$payBody = @{
    result = "SUCCESS"
} | ConvertTo-Json -Compress
$payResp = Invoke-RestMethod -Method Post -Uri "$BaseUrl/api/orders/$orderNo/pay" -Headers @{Authorization="Bearer $userToken"} -ContentType "application/json" -Body $payBody

Write-Host "SMOKE DONE"
Write-Host "User: $userName"
Write-Host "ActivityId: $activityId"
Write-Host "OrderNo: $orderNo"
Write-Host "OrderStatus: $($payResp.data.status)"
