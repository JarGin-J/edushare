@echo off
chcp 65001 >nul
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "t01_auth_test.ps1"
echo.
echo ============================================
echo 测试结束，按任意键关闭窗口...
pause >nul
