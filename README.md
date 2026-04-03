# Java Quiz Server

## Quick Start

### Start Server
Double-click `start_server.bat` to start the server on http://localhost:3000

### Stop Server
Double-click `stop_server.bat` to stop the server

## Manual Commands

If you prefer using the terminal:

```bash
# Start server
java -cp "src;h2.jar" Main

# Stop server (find and kill process on port 3000)
netstat -ano | findstr :3000
taskkill /PID <PID> /F
```

## Requirements
- Java installed
- H2 database JAR file (h2.jar) in project root