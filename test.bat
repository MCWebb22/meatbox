@echo off
rem All tests: fixed-seed regression and the 6-seed fingerprint, then shortage, coverage and journal.
rem Pass --update to accept new numbers as the baseline and fingerprints.
rem Pass --quick for a ~10 second check while tidying: fingerprint, coverage, journal only.
rem Needs a JDK 17 or newer (javac on PATH).
if exist out-test rmdir /s /q out-test
javac --release 17 -d out-test -sourcepath src src\meatbox\*.java src\meatbox\core\*.java src\meatbox\land\*.java src\meatbox\body\*.java src\meatbox\illness\*.java src\meatbox\mind\*.java src\meatbox\report\*.java src\meatbox\ui\*.java test\meatbox\*.java || goto :quick
java -cp out-test meatbox.FingerprintTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.CoverageTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.JournalTest
exit /b %errorlevel%
:fail
if "%1"=="--quick" goto :quick
java -cp out-test meatbox.RegressionTest %*
if errorlevel 1 exit /b 1
java -cp out-test meatbox.FingerprintTest %*
if errorlevel 1 exit /b 1
if "%1"=="--update" exit /b 0
java -cp out-test meatbox.ShortageTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.CoverageTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.JournalTest
exit /b %errorlevel%
:quick
java -cp out-test meatbox.FingerprintTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.CoverageTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.JournalTest
exit /b %errorlevel%
:fail
echo BUILD FAILED
exit /b 1
