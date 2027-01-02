@echo off
rem Compile all sources into out\ and pack a double-clickable meatbox.jar
rem Needs a JDK 17 or newer (javac + jar on PATH).
if exist out rmdir /s /q out
rem One wildcard per package folder; -sourcepath also finds anything they use.
javac --release 17 -d out -sourcepath src src\meatbox\*.java src\meatbox\core\*.java src\meatbox\land\*.java src\meatbox\body\*.java src\meatbox\pathogen\*.java src\meatbox\medicine\*.java src\meatbox\illness\*.java src\meatbox\mind\*.java src\meatbox\report\*.java src\meatbox\ui\*.java src\meatbox\ui\ascii\*.java src\meatbox\tech\*.java src\meatbox\build\*.java src\meatbox\knowledge\*.java src\meatbox\society\*.java src\meatbox\people\*.java src\meatbox\lang\*.java src\meatbox\household\*.java src\meatbox\diet\*.java src\meatbox\weather\*.java src\meatbox\arts\*.java src\meatbox\law\*.java src\meatbox\market\*.java src\meatbox\hardship\*.java src\meatbox\wild\*.java src\meatbox\boats\*.java src\meatbox\play\*.java || goto :fail
jar --create --file meatbox.jar --main-class meatbox.Main -C out . || goto :fail
echo Built meatbox.jar
goto :eof
:fail
echo BUILD FAILED
exit /b 1
