#!/usr/bin/env bash
set -euo pipefail
mkdir -p out
find src/main/java/com/ridehailing -name "*.java" > sources.txt
javac --release 17 -encoding UTF-8 -d out @sources.txt
rm -f sources.txt
echo "Running SelfCheck..."
java -cp out com.ridehailing.check.SelfCheck
echo ""
echo "Running ChennaiRideApp..."
java -cp out com.ridehailing.app.ChennaiRideApp
