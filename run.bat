@echo off
setlocal
if not exist out mkdir out
javac -encoding UTF-8 -d out src\com\gradetracker\model\*.java src\com\gradetracker\service\*.java src\com\gradetracker\web\*.java src\com\gradetracker\test\*.java src\com\gradetracker\Main.java
if errorlevel 1 (
    echo Compilation failed.
    exit /b 1
)
java -cp out com.gradetracker.Main %*
