# 三端接口冒烟测试（只读，不修改数据）
# 用法：powershell -ExecutionPolicy Bypass -File scripts/smoke.ps1
param(
    [string]$Base = 'http://localhost:8080/api',
    [string]$BuyerPhone = '13900000001',
    [string]$BuyerPwd = '123456',
    [string]$SellerPhone = '13900000003',
    [string]$SellerPwd = '123456',
    [string]$AdminPhone = '13900000009',
    [string]$AdminPwd = '123456'
)

$ErrorActionPreference = 'Stop'

function Login($phone, $pwd) {
    $body = @{ phone = $phone; password = $pwd } | ConvertTo-Json
    $r = Invoke-RestMethod -Uri "$Base/auth/login" -Method Post -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body)) -TimeoutSec 20
    if ($r.code -ne 200) { throw "login failed for $phone : $($r.msg)" }
    return $r.data.token
}

function GetOne($path, $token) {
    try {
        $r = Invoke-RestMethod -Uri "$Base$path" -Method Get -Headers @{ Authorization = "Bearer $token" } -TimeoutSec 20
        if ($r.code -ne 200) { return "BIZ_$($r.code): $($r.msg)" }
        return 'OK'
    } catch {
        return "HTTP_FAIL: $($_.Exception.Message)"
    }
}

$buyer = Login $BuyerPhone $BuyerPwd
$seller = Login $SellerPhone $SellerPwd
$admin = Login $AdminPhone $AdminPwd

$cases = @(
    @('C', '/categories'),
    @('C', '/spu/2'),
    @('C', '/spu/2/reviews?page=1&size=5'),
    @('C', '/spu/2/reviews/stat'),
    @('C', '/cart'),
    @('C', '/orders?page=1&size=5'),
    @('C', '/orders/unreviewed?page=1&size=5'),
    @('C', '/orders/refunds?page=1&size=5'),
    @('C', '/orders/refunds?status=2&page=1&size=5'),
    @('C', '/addresses'),
    @('C', '/coupons?page=1&size=5'),
    @('C', '/coupons/user-coupons/me?status=0&page=1&size=5'),
    @('C', '/coupons/user-coupons/me?status=1&page=1&size=5'),
    @('C', '/coupons/user-coupons/me?status=2&page=1&size=5'),
    @('C', '/coupons/user-coupons/options?totalAmount=3000.00'),
    @('C', '/notifications?page=1&size=5'),
    @('C', '/notifications?isRead=0&page=1&size=5'),
    @('C', '/notifications/unread-count'),
    @('C', '/groupons/mine?page=1&size=5'),
    @('C', '/groupons/2/spu?page=1&size=5'),
    @('C', '/favorites?page=1&size=5'),
    @('C', '/favorites/2/status'),
    @('C', '/users/me'),
    @('C', '/users/me/balance'),
    @('C', '/users/me/balance/logs?page=1&size=5'),
    @('B', '/b/merchant/mine'),
    @('B', '/b/merchant/dashboard'),
    @('B', '/b/logistics/companies'),
    @('B', '/b/orders?page=1&size=5'),
    @('B', '/b/orders?status=1&page=1&size=5'),
    @('B', '/b/spu?page=1&size=5'),
    @('B', '/b/spu/2'),
    @('B', '/b/refunds?page=1&size=5'),
    @('B', '/b/groupons?page=1&size=5'),
    @('B', '/b/reviews?page=1&size=5'),
    @('B', '/b/reviews/stat'),
    @('A', '/a/dashboard'),
    @('A', '/a/dashboard/refunds'),
    @('A', '/a/users?page=1&size=5'),
    @('A', '/a/merchant?page=1&size=5'),
    @('A', '/a/categories'),
    @('A', '/a/spu?page=1&size=5'),
    @('A', '/a/orders?page=1&size=5'),
    @('A', '/a/orders/refunds?page=1&size=5'),
    @('A', '/a/groupons?page=1&size=5'),
    @('A', '/a/coupons?page=1&size=5'),
    @('A', '/a/coupons/1/records?page=1&size=5'),
    @('A', '/a/reviews?page=1&size=5')
)

$tokens = @{ C = $buyer; B = $seller; A = $admin }
$fail = 0
foreach ($c in $cases) {
    $res = GetOne $c[1] $tokens[$c[0]]
    if ($res -ne 'OK') {
        $fail++
        Write-Host "[FAIL] $($c[0]) $($c[1]) -> $res"
    }
}

Write-Host ""
Write-Host "smoke total=$($cases.Count) failed=$fail"
if ($fail -gt 0) { exit 1 }
