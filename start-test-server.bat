@echo off
cd /d "%~dp0"
call gradlew.bat runServer --offline --console=plain
