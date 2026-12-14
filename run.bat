@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"
echo === AVERON: запуск Minecraft 26.1.2 с читом (dev-режим) ===
call :check || exit /b 1
call :wrapper || exit /b 1
call gradlew.bat runClient
pause
exit /b 0

:check
java -version 2>&1 | findstr /C:"25" >nul
if errorlevel 1 (
  echo [ОШИБКА] Нужна Java 25. Установи JDK 25 ^(Temurin^) и перезапусти cmd.
  echo Проверка: java -version
  exit /b 1
)
exit /b 0

:wrapper
if exist gradlew.bat exit /b 0
where gradle >nul 2>&1
if errorlevel 1 (
  echo [ОШИБКА] Не найден Gradle. Установи Gradle 9.5.0 ^(https://gradle.org/install^) и перезапусти cmd.
  exit /b 1
)
echo Создаю Gradle wrapper...
call gradle wrapper --gradle-version 9.5.0
exit /b %errorlevel%
