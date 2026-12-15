param(
    [string]$TargetHost = "127.0.0.1",
    [int]$Port = 8080,
    [string]$Protocol = "http",
    [int]$Users = 20,
    [int]$Duration = 60,
    [int]$Ramp = 5,
    [int]$ThinkTime = 100,
    [int]$ThinkJitter = 200,
    [string]$Phone = "13900000001",
    [string]$Password = "123456",
    [switch]$DebugRaw
)

$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$jmx = Join-Path $scriptDir "load-test.jmx"
$resultFile = Join-Path $scriptDir "load-test-result.jtl"
$reportDir = Join-Path $scriptDir "load-test-report"
$debugFile = Join-Path $scriptDir "load-test-debug.xml"

if (-not (Get-Command jmeter -ErrorAction SilentlyContinue)) {
    Write-Error "未找到 jmeter，请确认 JMeter 已安装并加入 PATH"
}

$jmeterArgs = @(
    "-n", "-t", $jmx,
    "-Jhost=$TargetHost", "-Jport=$Port", "-Jprotocol=$Protocol",
    "-Jusers=$Users", "-Jduration=$Duration", "-Jramp=$Ramp", "-JthinkTime=$ThinkTime", "-JthinkJitter=$ThinkJitter",
    "-Jphone=$Phone", "-Jpassword=$Password"
)

if ($DebugRaw) {
    if (Test-Path $debugFile) {
        Remove-Item $debugFile -Force
    }
    $jmeterArgs += @(
        "-Jjmeter.save.saveservice.output_format=xml",
        "-Jjmeter.save.saveservice.requestHeaders=true",
        "-Jjmeter.save.saveservice.responseHeaders=true",
        "-Jjmeter.save.saveservice.response_data=true",
        "-Jjmeter.save.saveservice.response_data.on_error=true",
        "-l", $debugFile
    )
    Write-Host "调试模式: 只生成 XML 结果，不生成 HTML 报告"
    & jmeter @jmeterArgs
    if ($LASTEXITCODE -ne 0) {
        Write-Error "JMeter 执行失败，退出码 $LASTEXITCODE"
    }
    Write-Host "调试结果: $debugFile"
    exit 0
}

if (Test-Path $resultFile) {
    Remove-Item $resultFile -Force
}
if (Test-Path $reportDir) {
    Remove-Item $reportDir -Recurse -Force
}

$jmeterArgs += @("-l", $resultFile, "-e", "-o", $reportDir)
Write-Host "开始压测: ${Protocol}://${TargetHost}:$Port, 并发=$Users, 持续=${Duration}s, 爬坡=${Ramp}s"

& jmeter @jmeterArgs

if ($LASTEXITCODE -ne 0) {
    Write-Error "JMeter 执行失败，退出码 $LASTEXITCODE"
}

Write-Host ""
Write-Host "压测完成"
Write-Host "HTML 报告: $reportDir\index.html"
Write-Host "原始结果: $resultFile"
