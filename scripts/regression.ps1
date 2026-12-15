# 主链路回归（会创建测试订单/退款单，并在余额不足时自动充值，请使用测试账号）
# 用法：powershell -ExecutionPolicy Bypass -File scripts/regression.ps1 -SkuId 117 -AddressId 8
param(
    [string]$Base = 'http://localhost:8080/api',
    [string]$BuyerPhone = '13900000001',
    [string]$BuyerPwd = '123456',
    [string]$SellerPhone = '13900000003',
    [string]$SellerPwd = '123456',
    [long]$SkuId = 117,
    [long]$AddressId = 8
)

$ErrorActionPreference = 'Stop'

function Login($phone, $pwd) {
    $body = @{ phone = $phone; password = $pwd } | ConvertTo-Json
    $r = Invoke-RestMethod -Uri "$Base/auth/login" -Method Post -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body)) -TimeoutSec 20
    if ($r.code -ne 200) { throw "login failed for $phone : $($r.msg)" }
    return $r.data.token
}

function Call($method, $path, $token, $body) {
    $headers = @{ Authorization = "Bearer $token" }
    if ($method -eq 'Get') {
        return Invoke-RestMethod -Uri "$Base$path" -Method $method -Headers $headers -TimeoutSec 20
    }
    # 无请求体的 POST 也要显式声明 JSON，否则 PowerShell 会默认表单类型，被服务端以 415 拒绝
    if ($null -eq $body) { $body = @{} }
    $json = $body | ConvertTo-Json -Depth 8
    return Invoke-RestMethod -Uri "$Base$path" -Method $method -Headers $headers -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($json)) -TimeoutSec 20
}

function Step($name, $ok, $detail) {
    $mark = if ($ok) { 'PASS' } else { 'FAIL' }
    Write-Host "[$mark] $name  $detail"
}

$buyer = Login $BuyerPhone $BuyerPwd
$seller = Login $SellerPhone $SellerPwd
$failed = 0

# 种子账号初始余额为 0，而本脚本会连续支付多笔订单，余额不足会导致支付环节失败
$requiredBalance = [decimal]20000
$balanceResp = Call 'Get' '/users/me/balance' $buyer $null
$balance = if ($null -eq $balanceResp.data) { [decimal]0 } else { [decimal]$balanceResp.data }
if ($balance -lt $requiredBalance) {
    $topUp = [math]::Round($requiredBalance - $balance, 2)
    $recharge = Call 'Post' '/users/me/balance/recharge' $buyer @{ amount = $topUp }
    if ($recharge.code -ne 200) { throw "recharge failed: $($recharge.msg)" }
    Write-Host "[INFO] balance $balance -> $($recharge.data) (recharged $topUp)"
}

Write-Host "== A. order -> pay -> ship -> receive -> review =="
$addCart = Call 'Post' '/cart/add' $buyer @{ skuId = $SkuId; quantity = 2 }
if ($addCart.code -ne 200) { Step 'A0 add cart' $false "msg=$($addCart.msg)"; exit 1 }

$created = Call 'Post' '/orders' $buyer @{ addressId = $AddressId; items = @(@{ skuId = $SkuId; quantity = 2 }); userCouponId = $null }
if ($created.code -ne 200) { Step 'A1 create order' $false "msg=$($created.msg)"; exit 1 }
$orderId = $created.data.orders[0].orderId
Step 'A1 create order' $true "orderId=$orderId payable=$($created.data.totalPayableAmount)"

$paid = Call 'Post' '/orders/pay-batch' $buyer @{ orderIds = @($orderId) }
$ok = $paid.code -eq 200; if (-not $ok) { $failed++ }
Step 'A2 pay' $ok "payments=$($paid.data.payments.Count)"

$ship = Call 'Post' "/b/orders/$orderId/ship" $seller @{ carrier = 'SF'; trackingNo = ('SF' + (Get-Random -Min 100000000 -Max 999999999)) }
$ok = $ship.code -eq 200; if (-not $ok) { $failed++ }
Step 'A3 ship' $ok "msg=$($ship.msg)"

$detail2 = Call 'Get' "/orders/$orderId" $buyer
$ok = $detail2.data.status -eq 2; if (-not $ok) { $failed++ }
Step 'A4 waiting receive' $ok "status=$($detail2.data.status)"

$recv = Call 'Post' "/orders/$orderId/receive" $buyer
$ok = $recv.code -eq 200; if (-not $ok) { $failed++ }
Step 'A5 receive' $ok "msg=$($recv.msg)"

$detail3 = Call 'Get' "/orders/$orderId" $buyer
$ok = $detail3.data.status -eq 3; if (-not $ok) { $failed++ }
Step 'A6 completed' $ok "status=$($detail3.data.status)"

$itemId = $detail3.data.items[0].id
$review = Call 'Post' '/reviews' $buyer @{ orderId = $orderId; orderItemId = $itemId; rating = 5; content = 'regression-review' }
$ok = $review.code -eq 200; if (-not $ok) { $failed++ }
Step 'A7 review' $ok "reviewId=$($review.data.reviewId)"

Write-Host ""
Write-Host "== B. order -> pay -> refund -> approve =="
Call 'Post' '/cart/add' $buyer @{ skuId = $SkuId; quantity = 1 } | Out-Null
$created2 = Call 'Post' '/orders' $buyer @{ addressId = $AddressId; items = @(@{ skuId = $SkuId; quantity = 1 }); userCouponId = $null }
if ($created2.code -ne 200) { Step 'B1 create order' $false "msg=$($created2.msg)"; exit 1 }
$orderId2 = $created2.data.orders[0].orderId
$paid2 = Call 'Post' '/orders/pay-batch' $buyer @{ orderIds = @($orderId2) }
$ok = $paid2.code -eq 200; if (-not $ok) { $failed++ }
Step 'B1 create and pay' $ok "orderId=$orderId2 msg=$($paid2.msg)"

$refund = Call 'Post' "/orders/$orderId2/refunds" $buyer @{ reasonType = 1; reasonDesc = 'regression-refund' }
$ok = $refund.code -eq 200; if (-not $ok) { $failed++; Step 'B2 apply refund' $false "msg=$($refund.msg)"; exit 1 }
$refundId = $refund.data.refundId
Step 'B2 apply refund' $true "refundId=$refundId"

$approve = Call 'Post' "/b/refunds/$refundId/approve" $seller $null
$ok = $approve.code -eq 200; if (-not $ok) { $failed++ }
Step 'B3 approve refund' $ok "msg=$($approve.msg)"

$myRefunds = Call 'Get' '/orders/refunds?page=1&size=20' $buyer
$target = $myRefunds.data.records | Where-Object { $_.refundId -eq $refundId }
$ok = $target.status -eq 2; if (-not $ok) { $failed++ }
Step 'B4 refund success' $ok "status=$($target.status) amount=$($target.amount)"

$detail4 = Call 'Get' "/orders/$orderId2" $buyer
$ok = $detail4.data.status -eq 5; if (-not $ok) { $failed++ }
Step 'B5 order closed' $ok "status=$($detail4.data.status)"

Write-Host ""
Write-Host "== C. direct purchase without cart -> cancel =="
$created3 = Call 'Post' '/orders' $buyer @{ addressId = $AddressId; items = @(@{ skuId = $SkuId; quantity = 1 }); userCouponId = $null }
$ok = $created3.code -eq 200; if (-not $ok) { $failed++ }
Step 'C1 direct create order' $ok "msg=$($created3.msg)"
if ($ok) {
    $orderId3 = $created3.data.orders[0].orderId
    $cancel = Call 'Post' "/orders/$orderId3/cancel" $buyer $null
    $ok2 = $cancel.code -eq 200; if (-not $ok2) { $failed++ }
    Step 'C2 cancel direct order' $ok2 "orderId=$orderId3 msg=$($cancel.msg)"
}

Write-Host ""
Write-Host "regression failed=$failed"
if ($failed -gt 0) { exit 1 }
