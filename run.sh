#!/usr/bin/env sh
# Compile and start CampusMate without Maven (needs JDK 17+). Open http://localhost:8080
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir -p out
javac -encoding UTF-8 -d out -sourcepath src/main/java src/main/java/com/campusmate/CampusMateApp.java
java -cp "out:src/main/resources" com.campusmate.CampusMateApp "$@"
