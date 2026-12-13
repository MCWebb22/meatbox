@echo off
rem Compare the sim's demography with real forager and early-farmer data (see docs\calibration.md).
rem Rewrites docs\calibration-results.md. Options: --seeds N --years N --warmup N --strict
cd /d "%~dp0"
if exist out-cal rmdir /s /q out-cal
javac --release 17 -d out-cal -sourcepath src src\meatbox\*.java src\meatbox\core\*.java src\meatbox\land\*.java src\meatbox\body\*.java src\meatbox\illness\*.java src\meatbox\mind\*.java src\meatbox\report\*.java src\meatbox\ui\*.java src\meatbox\tech\*.java src\meatbox\build\*.java src\meatbox\society\*.java src\meatbox\people\*.java || exit /b 1
java -XX:+UseSerialGC -Xmx1g -cp out-cal meatbox.report.Calibration %* > docs\calibration-results.md
set status=%errorlevel%
type docs\calibration-results.md
exit /b %status%
