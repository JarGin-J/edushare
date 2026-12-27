# 智学汇（EduShare）接口自动化测试 — T01 认证

> **运行方式**：在本目录（`verify/`）打开 PowerShell，执行：
> ```
> .\t01_auth_test.ps1
> ```
> 若提示"禁止运行脚本"，先执行：
> ```
> Set-ExecutionPolicy -Scope Process -Force Bypass
> ```
>
> **零依赖**：只用 Windows 自带的 PowerShell + `Invoke-RestMethod`，不用装任何东西。

$ErrorActionPreference = "Continue"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$BaseUrl = "http://localhost:8080"
$script:pass = 0
$script:fail = 0

function Write-OK { param($m) Write-Host $m -ForegroundColor Green }
function Write-NG { param($m) Write-Host $m -ForegroundColor Red }

# 调用接口并按 code 断言；返回响应对象供后续提取 token
function Invoke-Api {
    param(
        [Parameter(Mandatory=$true)][string]$Name,
        [Parameter(Mandatory=$true)][string]$Method,
        [Parameter(Mandatory=$true)][string]$Path,
        [hashtable]$Body,
        [string]$Token,
        [Parameter(Mandatory=$true)][int]$ExpectCode
    )
    $url = "$BaseUrl$Path"
    $headers = @{ "Accept" = "application/json" }
    if ($Body)    { $headers["Content-Type"]  = "application/json" }
    if ($Token)   { $headers["Authorization"] = "Bearer $Token" }

    try {
        $params = @{ Uri = $url; Method = $Method; Headers = $headers }
        if ($Body) { $params["Body"] = ($Body | ConvertTo-Json -Compress) }
        $r = Invoke-RestMethod @params
        if ([int]$r.code -eq $ExpectCode) {
            Write-OK "PASS | $Name | code=$($r.code)"
            $script:pass++
        } else {
            Write-NG "FAIL | $Name | 期望 code=$ExpectCode，实际 code=$($r.code) msg=$($r.message)"
            $script:fail++
        }
        return $r
    } catch {
        Write-NG "FAIL | $Name | 请求异常: $($_.Exception.Message)"
        $script:fail++
        return $null
    }
}

Write-Host "==============================================" -ForegroundColor Cyan
Write-Host " 智学汇接口自动化测试 — T01 认证" -ForegroundColor Cyan
Write-Host " 目标服务: $BaseUrl" -ForegroundColor Cyan
Write-Host "==============================================" -ForegroundColor Cyan
Write-Host ""

# 用时间戳生成唯一用户名，避免重复运行受脏数据干扰
$uname = "test" + [DateTime]::Now.ToString("HHmmss")
$pwd   = "testpass123"

Invoke-Api -Name "注册(新用户)" -Method "POST" -Path "/api/v1/auth/register" `
    -Body @{ username = $uname; password = $pwd; nickname = "自动化测试" } -ExpectCode 200 | Out-Null

$login = Invoke-Api -Name "登录(取token)" -Method "POST" -Path "/api/v1/auth/login" `
    -Body @{ username = $uname; password = $pwd } -ExpectCode 200

$token = $null
if ($login -and $login.data -and $login.data.token) { $token = $login.data.token }
if (-not $token) { Write-NG "WARN | 未取到 token，跳过需要鉴权的用例" }

if ($token) {
    Invoke-Api -Name "当前用户(带token)" -Method "GET" -Path "/api/v1/users/me" `
        -Token $token -ExpectCode 200 | Out-Null
}

Invoke-Api -Name "登录(错误密码)" -Method "POST" -Path "/api/v1/auth/login" `
    -Body @{ username = $uname; password = "wrongpassword" } -ExpectCode 1002 | Out-Null

Invoke-Api -Name "注册(重复用户名)" -Method "POST" -Path "/api/v1/auth/register" `
    -Body @{ username = $uname; password = $pwd } -ExpectCode 1001 | Out-Null

Write-Host ""
Write-Host "==============================================" -ForegroundColor Cyan
if ($script:fail -eq 0) {
    Write-Host " 全部通过：PASS=$script:pass  FAIL=0" -ForegroundColor Green
} else {
    Write-Host " 存在失败：PASS=$script:pass  FAIL=$script:fail" -ForegroundColor Red
}
Write-Host "==============================================" -ForegroundColor Cyan
