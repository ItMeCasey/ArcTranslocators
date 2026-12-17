@echo off
cd /d "%~dp0neoforge-26.3"
python "%USERPROFILE%\.claude\tools\showcase-options.py" "%~dp0neoforge-26.3\run"
set "ARCTRANSLOCATORS_TOUR=play"
"C:\Program Files\Git\usr\bin\bash.exe" "%USERPROFILE:\=/%/.claude/tools/gradle-slot.sh" ./gradlew runClient -PdevTools --no-daemon
