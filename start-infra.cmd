@echo off
rem Запуск инфраструктуры прототипа: PostgreSQL, Redis, веб-клиент (nginx)
chcp 65001 >nul
cd /d "%~dp0"
docker compose up -d
docker compose ps
echo.
echo Веб-клиент: http://localhost:3000
pause
