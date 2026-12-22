@echo off
setlocal
title Termites 2.0 - Creative sandbox
pushd "%~dp0" || exit /b 1
echo Starting your separate Termites world. Leave this window open while playing.
echo Save and Quit to Title to save your progress, then quit Minecraft.
call gradlew.bat --offline --console=plain -PdefenseSandbox runTermiteSandbox
set "result=%errorlevel%"
if not "%result%"=="0" (
    echo Sandbox launch failed. Check the error above and run-termite-sandbox\defense\run-termite-sandbox\logs\latest.log
    pause
)
popd
exit /b %result%
