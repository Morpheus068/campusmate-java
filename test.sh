#!/usr/bin/env sh
# Runs the built-in self-test (JSON, grading, CSV, passwords, concurrent storage, recovery).
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir -p out
javac -encoding UTF-8 -d out -sourcepath src/main/java src/main/java/com/campusmate/selftest/SelfTest.java
java -cp out com.campusmate.selftest.SelfTest
