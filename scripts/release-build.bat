@echo off
rem Release build (signed GitHub APK and signed Play AAB). BL-075.
rem The actual work is done by release-build.ps1. See the README section on release builds.
rem release-build.ps1 also validates the arguments and scripts/version.properties, and
rem exits with code 1 without building when a value is invalid.
rem pwsh (PowerShell 7) is preferred when available; otherwise Windows PowerShell 5.1 is used.
rem Signing values: run scripts\register-signing-secrets.ps1 once before the first build.
rem Example: release-build.bat
rem Example: release-build.bat -VersionCode 2 -VersionName 0.2.0
where pwsh >nul 2>nul
if %errorlevel%==0 (
    pwsh -NoProfile -ExecutionPolicy Bypass -File "%~dp0release-build.ps1" %*
) else (
    powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0release-build.ps1" %*
)
exit /b %errorlevel%
