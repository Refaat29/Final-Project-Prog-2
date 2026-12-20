#!/usr/bin/env bash
# Builds the whole Smart Hospital app from every team member's folder into ./out
# Usage: ./build.sh          build only
#        ./build.sh run      build, then start the app
#        ./build.sh test     build, then run every module's tests
set -e
cd "$(dirname "$0")"
P4="Person 4/SmartHospital/SmartHospital"
rm -rf out && mkdir -p out
{
  find "Shared core/src" -name '*.java'          # shared model + ui (single source of truth)
  find "Person 1/src" "Person 1/test" -name '*.java'                       # records + consultation
  find "Person 2/service" "Person 2/gui" "Person 2/test" -name '*.java'    # clinic (appointments + queue)
  find "Person 3/src" "Person 3/test" -name '*.java'                       # pharmacy + billing
  find "$P4/src/hospital/app" "$P4/test" -name '*.java'                    # login, storage, dashboard, main window
  echo "$P4/src/hospital/Main.java"
} | sed 's/.*/"&"/' > out/sources.txt
javac -encoding UTF-8 -d out @out/sources.txt
echo "BUILD OK"
case "$1" in
  run)  java -cp out hospital.Main ;;
  test) java -cp out hospital.AllTests ;;
esac
