@echo off
setlocal
set "BOLT_JAVA=%LOCALAPPDATA%\RuneLite\jre\bin\javaw.exe"
if exist "%BOLT_JAVA%" goto launch
if defined JAVA_HOME set "BOLT_JAVA=%JAVA_HOME%\bin\javaw.exe"
if exist "%BOLT_JAVA%" goto launch
echo Java was not found. Install RuneLite or set JAVA_HOME to a JDK 11 or newer.
pause
exit /b 1
:launch
set "BOLT_JAR=%~dp0build\libs\bolt-enchant-helper-0.1.0-all.jar"
if not exist "%BOLT_JAR%" (
  echo Build the development client first with gradlew.bat shadowJar.
  pause
  exit /b 1
)
start "" "%BOLT_JAVA%" -ea -jar "%BOLT_JAR%" --developer-mode --debug
endlocal
