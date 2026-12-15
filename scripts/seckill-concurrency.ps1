# 秒杀并发验证（会真实扣减秒杀库存并创建订单，请在测试环境运行）
# 验证明细：
#   T1 同一用户重复抢购 -> 只应成功一次（Redis Set 去重 + DB 唯一键）
#   T2 多用户并发抢购   -> 受理数与成功订单数均不应超过库存（防超卖）
#   T3 三方一致性       -> Redis 库存 / DB available_stock / 成功订单数
#
# 用法：
#   powershell -ExecutionPolicy Bypass -File scripts/seckill-concurrency.ps1 -DbPort 3307 -DbPass <库密码> -RedisPassword <Redis密码>
param(
    [string]$Base = 'http://localhost:8080/api',
    [long]$SeckillSkuId = 1,
    [string]$PhonePrefix = '138000001',
    [string]$Pwd = '123456',
    [int]$UserCount = 60,
    [string]$MysqlExe = 'mysql',
    [string]$DbHost = '127.0.0.1',
    [int]$DbPort = 3307,
    [string]$DbUser = 'root',
    [string]$DbPass = '',
    [string]$DbName = 'pinmall',
    [string]$RedisContainer = 'pinmall-redis',
    [string]$RedisPassword = '',
    [int]$ClaimIntervalSeconds = 6,
    [switch]$SkipT1
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http

$client = New-Object System.Net.Http.HttpClient
$client.Timeout = [TimeSpan]::FromSeconds(30)
$script:failed = 0

function SqlOne($sql) {
    $env:MYSQL_PWD = $DbPass
    $out = & $MysqlExe "-h$DbHost" "-P$DbPort" "-u$DbUser" "-D" $DbName -N -B -e $sql 2>$null
    return ($out | Out-String).Trim()
}

function RedisCli([string[]]$cliArgs) {
    # 通过 REDISCLI_AUTH 传密码，避免 -a 参数在命令行明文暴露并触发警告
    $oldPref = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        return @(& docker exec -e "REDISCLI_AUTH=$RedisPassword" $RedisContainer redis-cli @cliArgs 2>$null)
    } finally {
        $ErrorActionPreference = $oldPref
    }
}

function Reset-Seckill {
    # 秒杀下单会同时锁定普通 SKU 库存，重置时必须先释放，否则下一轮会因可售库存不足而失败
    SqlOne "UPDATE sku s JOIN (SELECT oi.sku_id, SUM(oi.quantity) AS qty FROM order_item oi JOIN seckill_order so ON so.order_id = oi.order_id GROUP BY oi.sku_id) t ON s.id = t.sku_id SET s.locked_stock = GREATEST(s.locked_stock - t.qty, 0)" | Out-Null
    SqlOne "DELETE oi FROM order_item oi JOIN seckill_order so ON so.order_id = oi.order_id" | Out-Null
    SqlOne "DELETE o FROM orders o JOIN seckill_order so ON so.order_id = o.id" | Out-Null
    SqlOne "DELETE FROM seckill_order WHERE seckill_sku_id = $SeckillSkuId" | Out-Null
    SqlOne "UPDATE seckill_sku SET available_stock = total_stock WHERE id = $SeckillSkuId" | Out-Null
    RedisCli @('DEL', "pinmall:seckill:stock:$SeckillSkuId", "pinmall:seckill:users:$SeckillSkuId") | Out-Null
    foreach ($pattern in 'pinmall:seckill:result:*', 'pinmall:seckill:rate:*') {
        $keys = @(RedisCli @('--scan', '--pattern', $pattern) | Where-Object { $_ -and $_ -notmatch '^Warning' })
        if ($keys.Count -gt 0) { RedisCli (@('DEL') + $keys) | Out-Null }
    }
}

function Login($phone, $pwd) {
    $body = @{ phone = $phone; password = $pwd } | ConvertTo-Json
    $r = Invoke-RestMethod -Uri "$Base/auth/login" -Method Post -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($body))
    if ($r.code -ne 200) { throw "登录失败 $phone : $($r.msg)" }
    return $r.data.token
}

function New-SeckillTask($token, $requestId) {
    $req = New-Object System.Net.Http.HttpRequestMessage([System.Net.Http.HttpMethod]::Post, "$Base/seckill/orders")
    $req.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue('Bearer', $token)
    $json = @{ seckillSkuId = $SeckillSkuId; requestId = $requestId } | ConvertTo-Json -Compress
    $req.Content = New-Object System.Net.Http.StringContent($json, [Text.Encoding]::UTF8, 'application/json')
    return $client.SendAsync($req)
}

function Await-All($tasks) {
    [System.Threading.Tasks.Task]::WaitAll($tasks)
    $out = @()
    foreach ($t in $tasks) {
        $resp = $t.Result
        $text = $resp.Content.ReadAsStringAsync().Result
        try { $obj = $text | ConvertFrom-Json } catch { $obj = $null }
        $out += [pscustomobject]@{ code = $obj.code; msg = $obj.msg; status = $obj.data.status }
    }
    return $out
}

function Step($name, $ok, $detail) {
    if (-not $ok) { $script:failed++ }
    $mark = if ($ok) { 'PASS' } else { 'FAIL' }
    Write-Host "[$mark] $name  $detail"
}

Write-Host "== 准备：登录 $UserCount 个测试用户 =="
$phones = @(1..$UserCount | ForEach-Object { "{0}{1}" -f $PhonePrefix, ('{0:D2}' -f $_) })
$tokens = @{}
foreach ($ph in $phones) { $tokens[$ph] = Login $ph $Pwd }
Write-Host "已登录 $($tokens.Count) 个用户"

# ================= T1 同一用户重复抢购 =================
Write-Host ""
if ($SkipT1) {
    Write-Host "== T1 已跳过（-SkipT1），用于干净的库存边界测试 =="
} else {
Write-Host "== T1 同一用户重复抢购（间隔 ${ClaimIntervalSeconds}s，绕开每用户限流） =="
Reset-Seckill
$token1 = $tokens[$phones[0]]
$acceptedT1 = 0
for ($k = 1; $k -le 3; $k++) {
    $rid = [guid]::NewGuid().ToString()
    $r = (Await-All @((New-SeckillTask $token1 $rid)))[0]
    if ($r.code -eq 200) { $acceptedT1++ }
    Write-Host ("  第 {0} 次: code={1} msg={2} status={3}" -f $k, $r.code, $r.msg, $r.status)
    if ($k -lt 3) { Start-Sleep -Seconds $ClaimIntervalSeconds }
}
Step 'T1 同一用户只成功一次' ($acceptedT1 -eq 1) "受理=$acceptedT1 期望=1"
}

# ================= T2 多用户并发抢购 =================
Write-Host ""
Write-Host "== T2 多用户并发抢购 =="
Reset-Seckill
Start-Sleep -Milliseconds 300
$stock = [int](SqlOne "SELECT total_stock FROM seckill_sku WHERE id = $SeckillSkuId")
$skuAvailable = [int](SqlOne "SELECT s.stock - s.locked_stock FROM sku s JOIN seckill_sku ss ON ss.sku_id = s.id WHERE ss.id = $SeckillSkuId")
if ($skuAvailable -lt $stock) {
    throw "普通 SKU 可售库存不足：可售=$skuAvailable，秒杀库存=$stock。秒杀下单会同时扣减普通 SKU 库存，请先释放锁定库存或补充库存。"
}

$tasks = @()
foreach ($ph in $phones) { $tasks += New-SeckillTask $tokens[$ph] ([guid]::NewGuid().ToString()) }
$res = Await-All $tasks

$ok = @($res | Where-Object { $_.code -eq 200 }).Count
$soldOut = @($res | Where-Object { $_.code -eq 4104 }).Count
$claimed = @($res | Where-Object { $_.code -eq 4105 }).Count
$limited = @($res | Where-Object { $_.code -eq 429 }).Count
$other = $res.Count - $ok - $soldOut - $claimed - $limited
Write-Host ("  库存={0} 请求={1} 受理={2} 售罄={3} 已抢过={4} 限流={5} 其他={6}" -f $stock, $res.Count, $ok, $soldOut, $claimed, $limited, $other)
Step 'T2 受理数不超过库存' ($ok -le $stock) "受理=$ok 库存=$stock"

# ================= 等待异步消费完成 =================
Write-Host ""
Write-Host "== 等待异步订单消费 =="
$deadline = (Get-Date).AddSeconds(25)
$prev = -1; $stable = 0
do {
    Start-Sleep -Milliseconds 700
    $done = [int](SqlOne "SELECT COUNT(*) FROM seckill_order WHERE seckill_sku_id = $SeckillSkuId AND status IN (1, 2)")
    if ($done -eq $prev) { $stable++ } else { $stable = 0; $prev = $done }
} while ((Get-Date) -lt $deadline -and $stable -lt 3)
Write-Host "  已落库记录=$prev"

# ================= T3 一致性校验 =================
Write-Host ""
Write-Host "== T3 三方一致性 =="
$success = [int](SqlOne "SELECT COUNT(*) FROM seckill_order WHERE seckill_sku_id = $SeckillSkuId AND status = 1")
$failRows = [int](SqlOne "SELECT COUNT(*) FROM seckill_order WHERE seckill_sku_id = $SeckillSkuId AND status = 2")
$dbStock = [int](SqlOne "SELECT available_stock FROM seckill_sku WHERE id = $SeckillSkuId")
$redisStockRaw = (RedisCli @('GET', "pinmall:seckill:stock:$SeckillSkuId") | Where-Object { $_ -notmatch '^Warning' } | Select-Object -First 1)
$redisStock = if ($redisStockRaw -match '^\d+$') { [int]$redisStockRaw } else { -1 }
$dup = [int](SqlOne "SELECT COUNT(*) FROM (SELECT success_key FROM seckill_order WHERE seckill_sku_id = $SeckillSkuId AND success_key IS NOT NULL GROUP BY success_key HAVING COUNT(*) > 1) t")

Write-Host ("  成功订单={0} 失败记录={1} DB剩余库存={2} Redis剩余库存={3} 重复success_key={4}" -f $success, $failRows, $dbStock, $redisStock, $dup)
Step 'T3.1 无超卖（成功订单 <= 库存）' ($success -le $stock) "成功=$success 库存=$stock"
Step 'T3.2 受理数与成功订单一致（无消息丢失）' ($ok -eq $success) "受理=$ok 成功=$success"
Step 'T3.3 DB 剩余库存 = 总库存 - 成功订单' ($dbStock -eq ($stock - $success)) "DB=$dbStock 期望=$($stock - $success)"
Step 'T3.4 Redis 库存与 DB 一致' ($redisStock -eq $dbStock) "Redis=$redisStock DB=$dbStock"
Step 'T3.5 无重复 success_key' ($dup -eq 0) "重复组=$dup"

Write-Host ""
Write-Host "seckill concurrency failed=$($script:failed)"
Write-Host "note: 本脚本会创建秒杀订单并扣减库存，如需重跑请先重置库存与订单。"
if ($script:failed -gt 0) { exit 1 }
