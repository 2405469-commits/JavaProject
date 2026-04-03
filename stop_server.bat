@echo off
echo Stopping Java Quiz Server...
for /f "tokens=5" %%a in ('netstat -ano ^| findstr :3000 ^| findstr LISTENING') do (
    taskkill /PID %%a /F >nul 2>&1
    echo Server stopped.
    goto :end
)
echo No server found running on port 3000.
:end
pause