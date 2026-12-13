@echo off
REM Compile and start CampusMate without Maven (needs JDK 17+). Open http://localhost:8080
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
javac -encoding UTF-8 -d out -sourcepath src\main\java src\main\java\com\campusmate\CampusMateApp.java
if errorlevel 1 (
  echo Compilation failed. Is JDK 17 or newer installed and on PATH?
  pause
  exit /b 1
)
java -cp "out;src\main\resources" com.campusmate.CampusMateApp %*
pause
