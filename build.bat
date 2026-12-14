@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"
echo === AVERON: сборка jar и установка в папку mods ===
java -version 2>&1 | findstr /C:"25" >nul
if errorlevel 1 (
  echo [ОШИБКА] Нужна Java 25. Установи JDK 25 и перезапусти cmd.
  pause
  exit /b 1
)
if not exist gradlew.bat (
  where gradle >nul 2>&1
  if errorlevel 1 (
    echo [ОШИБКА] Не найден Gradle 9.5.0.
    pause
    exit /b 1
  )
  call gradle wrapper --gradle-version 9.5.0
)
call gradlew.bat build --no-daemon
if errorlevel 1 (
  echo [ОШИБКА] Сборка не удалась. Скопируй текст выше ^(What went wrong / error:^) и пришли ассистенту.
  pause
  exit /b 1
)
set MODS=%APPDATA%\.minecraft\mods
if not exist "%MODS%" mkdir "%MODS%"
del /q "%MODS%\averon-*.jar" 2>nul
for %%F in (build\libs\averon-*.jar) do (
  echo %%F | findstr /C:"-sources" >nul
  if errorlevel 1 copy /y "%%F" "%MODS%\" >nul && echo Установлено: %%~nxF
)
echo Готово. Нужен Fabric API 0.155.0+26.1.2 в папке mods. Запускай профиль Fabric Loader 26.1.2.
pause
