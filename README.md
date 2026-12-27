# GradePulse — Student Grade Tracker (Java)

A full-stack Java Student Grade Tracker featuring a **Java 21 REST backend** (`com.sun.net.httpserver.HttpServer`) using `ArrayList` and `double[]` arrays, paired with a **modern interactive Web UI** and a **synchronized console menu**.

## Features
- **Student & Grade Management**: Add, edit, and delete students with multiple subjects and scores (0–100 validation).
- **Real-time Analytics**: Computes per-student and class-wide **average**, **highest**, and **lowest** scores, pass rate, and A–F grade distribution.
- **Interactive Dashboard**: Search by name/roll number, filter by letter grade, sort by average/name/ID, toggle Dark/Light mode.
- **Summary Report & Export**: View and print/copy the formatted Summary Report or export all student records to CSV.
- **Console Mode**: Includes a live terminal menu (`--console` for terminal-only mode).

## Quick Start (Windows)
```bat
run.bat
```
Or compile and run manually:
```powershell
mkdir out -Force
javac -encoding UTF-8 -d out src\com\gradetracker\model\*.java src\com\gradetracker\service\*.java src\com\gradetracker\web\*.java src\com\gradetracker\test\*.java src\com\gradetracker\Main.java
java -cp out com.gradetracker.Main
```

## Run Unit Tests
```powershell
java -cp out com.gradetracker.test.GradeTrackerTest
```
