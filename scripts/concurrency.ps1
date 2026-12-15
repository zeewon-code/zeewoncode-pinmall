# 并发 / 幂等验证（会创建测试订单、退款单并领取一张券）
# 用法：powershell -ExecutionPolicy Bypass -File scripts/concurrency.ps1 -CouponId 14
param(
    [string]$Base = 'http://localhost:8080/api',
    [string]$BuyerPhone = '13900000001',
    [string]$BuyerPwd = '123456',
    [long]$SkuId = 117,
    [long]$AddressId = 8,
    [long]$CouponId = 14,
    [string]$MysqlExe = 'mysql',
    [string]$DbHost = '127.0.0.1',
    [int]$DbPort = 3306,
    [string]$DbUser = 'root',
    [string]$DbPass = '123456',
    [string]$DbName = 'pinmall'
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http

$client = New-Object System.Net.Http.HttpClient
$client.Timeout = [TimeSpan]::FromSeconds(60)
$failed = 0

function Login($phone, $pwd) {
    $body = @{ phone = $phone; password = $pwd } | ConvertTo-Json
    $r = Invoke-RestMethod -Uri "$Base/auth/login" -Method Post -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body))
    if ($r.code -ne 200) { throw "login failed: $($r.msg)" }
    return $r.data.token
}

function Call($method, $path, $token, $body) {
    $headers = @{ Authorization = "Bearer $token" }
    if ($null -ne $body) {
        $json = $body | ConvertTo-Json -Depth 8
        return Invoke-RestMethod -Uri "$Base$path" -Method $method -Headers $headers -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($json))
    }
    return Invoke-RestMethod -Uri "$Base$path" -Method $method -Headers $headers
}

function SendAsyncTask($method, $path, $token, $body) {
    $req = New-Object System.Net.Http.HttpRequestMessage((New-Object System.Net.Http.HttpMethod($method)), "$Base$path")
    $req.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue('Bearer', $token)
    if ($null -ne $body) {
        $json = $body | ConvertTo-Json -Depth 8
        $req.Content = New-Object System.Net.Http.StringContent($json, [Text.Encoding]::UTF8, 'application/json')
    }
    return $client.SendAsync($req)
}

function AwaitResults($tasks) {
    [System.Threading.Tasks.Task]::WaitAll($tasks)
    $out = @()
    foreach ($t in $tasks) {
        $resp = $t.Result
        $text = $resp.Content.ReadAsStringAsync().Result
        try { $obj = $text | ConvertFrom-Json } catch { $obj = $null }
        $out += [pscustomobject]@{ status = [int]$resp.StatusCode; code = $obj.code; msg = $obj.msg; data = $obj.data }
    }
    return $out
}

function Step($name, $ok, $detail) {
    $mark = if ($ok) { 'PASS' } else { 'FAIL' }
    if (-not $ok) { $script:failed++ }
    Write-Host "[$mark] $name  $detail"
}

function SqlOne($sql) {
    $env:MYSQL_PWD = $DbPass
    $out = & $MysqlExe "-h$DbHost" "-P$DbPort" "-u$DbUser" "-D" $DbName -N -B -e $sql 2>$null
    return ($out | Out-String).Trim()
}

$buyer = Login $BuyerPhone $BuyerPwd

# 确保余额充足：T3/T4 会真实支付，全新初始化的库余额为 0
$requiredBalance = [decimal]20000
$balanceResp = Call 'Get' '/users/me/balance' $buyer $null
$balance = if ($null -eq $balanceResp.data) { [decimal]0 } else { [decimal]$balanceResp.data }
if ($balance -lt $requiredBalance) {
    $topUp = [math]::Round($requiredBalance - $balance, 2)
    $recharge = Call 'Post' '/users/me/balance/recharge' $buyer @{ amount = $topUp }
    if ($recharge.code -ne 200) { throw "recharge failed: $($recharge.msg)" }
    Write-Host "[INFO] balance $balance -> $($recharge.data) (recharged $topUp)"
}

# ============ T1 库存超卖（直接验证 lockStock 的条件更新） ============
Write-Host "== T1 stock guard under concurrency =="
if (-not (Get-Command $MysqlExe -ErrorAction SilentlyContinue)) {
    Write-Host "[SKIP] T1 mysql cli not found"
} else {
    $before = SqlOne "SELECT CONCAT(stock,'|',locked_stock) FROM sku WHERE id=$SkuId"
    SqlOne "UPDATE sku SET stock=5, locked_stock=0 WHERE id=$SkuId" | Out-Null
    $sql = "UPDATE sku SET locked_stock = locked_stock + 1 WHERE id=$SkuId AND (stock - locked_stock) >= 1"
    $jobs = @()
    for ($i = 0; $i -lt 10; $i++) {
        $jobs += Start-Job -ScriptBlock {
            param($exe, $h, $port, $u, $p, $db, $q)
            $env:MYSQL_PWD = $p
            & $exe "-h$h" "-P$port" "-u$u" "-D" $db -e $q 2>$null | Out-Null
        } -ArgumentList $MysqlExe, $DbHost, $DbPort, $DbUser, $DbPass, $DbName, $sql
    }
    $jobs | Wait-Job | Out-Null
    $jobs | Remove-Job
    $locked = [int](SqlOne "SELECT locked_stock FROM sku WHERE id=$SkuId")
    $parts = $before.Split('|')
    SqlOne "UPDATE sku SET stock=$($parts[0]), locked_stock=$($parts[1]) WHERE id=$SkuId" | Out-Null
    Step 'T1 locked stock never exceeds stock' ($locked -eq 5) "locked=$locked expected=5 (stock was 5)"
}

# ============ T2 重复领券 ============
Write-Host ""
Write-Host "== T2 duplicate coupon claim =="
$tasks = @()
for ($i = 0; $i -lt 6; $i++) { $tasks += SendAsyncTask 'POST' "/coupons/$CouponId/claim" $buyer $null }
$res2 = AwaitResults $tasks
$ok2 = @($res2 | Where-Object { $_.code -eq 200 }).Count
$msg2 = ($res2 | Where-Object { $_.code -ne 200 } | ForEach-Object { $_.msg } | Sort-Object -Unique) -join ' | '
if ($ok2 -eq 0 -and $msg2 -match '已领取') {
    Write-Host "[SKIP] T2 该用户已领取过券 $CouponId，请换一张券或清理 user_coupon 记录"
} else {
    Step 'T2 only one claim per user' ($ok2 -eq 1) "success=$ok2 expected=1 rejected='$msg2'"
}

# ============ T3 重复退款 ============
Write-Host ""
Write-Host "== T3 duplicate refund apply =="
Call 'Post' '/cart/add' $buyer @{ skuId = $SkuId; quantity = 1 } | Out-Null
$order = Call 'Post' '/orders' $buyer @{ addressId = $AddressId; items = @(@{ skuId = $SkuId; quantity = 1 }); userCouponId = $null }
if ($order.code -ne 200) { Step 'T3 prepare order' $false "msg=$($order.msg)" }
else {
    $orderId = $order.data.orders[0].orderId
    Call 'Post' '/orders/pay-batch' $buyer @{ orderIds = @($orderId) } | Out-Null
    $tasks = @()
    for ($i = 0; $i -lt 6; $i++) {
        $tasks += SendAsyncTask 'POST' "/orders/$orderId/refunds" $buyer @{ reasonType = 1; reasonDesc = 'concurrency-test' }
    }
    $res3 = AwaitResults $tasks
    $ok3 = @($res3 | Where-Object { $_.code -eq 200 }).Count
    $msg3 = ($res3 | Where-Object { $_.code -ne 200 } | ForEach-Object { $_.msg } | Sort-Object -Unique) -join ' | '
    Step 'T3 only one active refund' ($ok3 -eq 1) "success=$ok3 expected=1 rejected='$msg3' orderId=$orderId"
}

# ============ T4 重复支付 ============
Write-Host ""
Write-Host "== T4 duplicate pay =="
Call 'Post' '/cart/add' $buyer @{ skuId = $SkuId; quantity = 1 } | Out-Null
$order4 = Call 'Post' '/orders' $buyer @{ addressId = $AddressId; items = @(@{ skuId = $SkuId; quantity = 1 }); userCouponId = $null }
if ($order4.code -ne 200) { Step 'T4 prepare order' $false "msg=$($order4.msg)" }
else {
    $orderId4 = $order4.data.orders[0].orderId
    $tasks = @()
    for ($i = 0; $i -lt 5; $i++) { $tasks += SendAsyncTask 'POST' '/orders/pay-batch' $buyer @{ orderIds = @($orderId4) } }
    $res4 = AwaitResults $tasks
    $ok4 = @($res4 | Where-Object { $_.code -eq 200 }).Count
    $msg4 = ($res4 | Where-Object { $_.code -ne 200 } | ForEach-Object { $_.msg } | Sort-Object -Unique) -join ' | '
    Step 'T4 only one payment' ($ok4 -eq 1) "success=$ok4 expected=1 rejected='$msg4' orderId=$orderId4"
}

Write-Host ""
Write-Host "concurrency failed=$failed"
Write-Host "note: this script creates test orders/refunds and claims one coupon on purpose."
if ($failed -gt 0) { exit 1 }
