@echo off
setlocal
cd /d "%~dp0"

rem Find Java and the tools installed beside this project.
if not defined MAVEN_HOME set "MAVEN_HOME=%~dp0..\finora-tools\apache-maven-3.9.9"
if not defined CATALINA_HOME set "CATALINA_HOME=%~dp0..\finora-tools\apache-tomcat-10.1.30"
if not defined CATALINA_BASE set "CATALINA_BASE=%CATALINA_HOME%"
if not defined JAVA_HOME (
    for /f "tokens=2,*" %%A in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /c:"java.home ="') do set "JAVA_HOME=%%B"
)

if not exist "%JAVA_HOME%\bin\javac.exe" (
    echo Java JDK not found. Install Java 17 or newer and set JAVA_HOME.
    goto failed
)
if not exist "%MAVEN_HOME%\bin\mvn.cmd" (
    echo Maven not found. Set MAVEN_HOME to the Maven installation directory.
    goto failed
)
if not exist "%CATALINA_HOME%\bin\catalina.bat" (
    echo Tomcat not found. Set CATALINA_HOME to the Tomcat installation directory.
    goto failed
)

set "URL=http://localhost:8080/finora/"
curl.exe -fs --max-time 2 -o nul "%URL%login"
if not errorlevel 1 goto open

echo Building FINORA...
call "%MAVEN_HOME%\bin\mvn.cmd" package -q
if errorlevel 1 goto failed
copy /Y "target\finora.war" "%CATALINA_BASE%\webapps\finora.war" >nul
if errorlevel 1 goto failed

set "CATALINA_OPTS=%CATALINA_OPTS% -Dfinora.db.path="%CD%\src\db\finora.db""
call "%CATALINA_HOME%\bin\startup.bat"
if errorlevel 1 goto failed

echo Waiting for FINORA to start...
set /a attempts=0
:wait
curl.exe -fs --max-time 2 -o nul "%URL%login"
if not errorlevel 1 goto open
set /a attempts+=1
if %attempts% geq 60 goto failed
timeout /t 1 /nobreak >nul
goto wait

:open
start "" "%URL%"
exit /b 0

:failed
echo FINORA could not start. Check the messages above.
pause
exit /b 1
