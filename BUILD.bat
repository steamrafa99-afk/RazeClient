@echo off
cd /d "%~dp0"
call gradlew.bat build || goto :fail
echo OK: veja a pasta build\libs
pause
exit /b 0
:fail
echo ERRO: copie as mensagens acima. O Java 21 esta instalado?
pause
exit /b 1
