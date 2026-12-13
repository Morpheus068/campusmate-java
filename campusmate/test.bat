@echo off
REM Runs the built-in self-test (JSON, grading, CSV, passwords, concurrent storage, recovery).
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
javac -encoding UTF-8 -d out -sourcepath src\main\java src\main\java\com\campusmate\selftest\SelfTest.java
java -cp out com.campusmate.selftest.SelfTest
pause
