@echo off
rem All tests: fixed-seed regression and the 6-seed fingerprint, then shortage, coverage,
rem journal, making (catalogue + needs order), people (names, personalities, thought log), knowledge, society, land, region, language, biology, glyph (camp map) and calibration.
rem Pass --update to accept new numbers as the baseline and fingerprints.
rem Pass --quick for a ~10 second check while tidying: fingerprint, coverage, journal, making, people.
rem Needs a JDK 17 or newer (javac on PATH).
if exist out-test rmdir /s /q out-test
javac --release 17 -d out-test -sourcepath src src\meatbox\*.java src\meatbox\core\*.java src\meatbox\land\*.java src\meatbox\body\*.java src\meatbox\pathogen\*.java src\meatbox\medicine\*.java src\meatbox\illness\*.java src\meatbox\mind\*.java src\meatbox\report\*.java src\meatbox\ui\*.java src\meatbox\ui\ascii\*.java src\meatbox\tech\*.java src\meatbox\build\*.java src\meatbox\knowledge\*.java src\meatbox\society\*.java src\meatbox\people\*.java src\meatbox\lang\*.java src\meatbox\household\*.java src\meatbox\diet\*.java src\meatbox\weather\*.java src\meatbox\arts\*.java src\meatbox\law\*.java src\meatbox\market\*.java src\meatbox\hardship\*.java src\meatbox\wild\*.java src\meatbox\boats\*.java src\meatbox\play\*.java test\meatbox\*.java || goto :fail
if "%1"=="--quick" goto :quick
java -cp out-test meatbox.RegressionTest %*
if errorlevel 1 exit /b 1
java -cp out-test meatbox.FingerprintTest %*
if errorlevel 1 exit /b 1
if "%1"=="--update" exit /b 0
java -cp out-test meatbox.ShortageTest
if errorlevel 1 exit /b 1
goto :rest
:quick
java -cp out-test meatbox.FingerprintTest
if errorlevel 1 exit /b 1
:rest
java -cp out-test meatbox.CoverageTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.JournalTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.MakingTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.IndustryTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.EducationTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.PeopleTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.KnowledgeTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.SocietyTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.HouseholdTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.LandTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.RegionTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.WeatherTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.ArtsTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.MarketTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.BoatTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.PlayTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.FaultsTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.WildTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.HardshipTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.LawTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.RearingTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.LanguageTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.BiologyTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.GlyphTest
if errorlevel 1 exit /b 1
java -cp out-test meatbox.CalibrationTest
exit /b %errorlevel%
:fail
echo BUILD FAILED
exit /b 1
