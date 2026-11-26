#!/bin/sh
# one script for everything (mac / linux / git bash):
#    ./sim.sh          builds then opens the dashboard
#    ./sim.sh test     builds then runs every automated test in the console
#    ./sim.sh build    only builds
cd "$(dirname "$0")"

mkdir -p out
javac --release 17 -encoding UTF-8 -d out src/model/*.java src/engine/*.java src/managers/*.java src/tests/*.java src/dashboard/*.java || { echo "BUILD FAILED"; exit 1; }

case "$1" in
   build) echo "Build finished." ;;
   demo)  java -cp out dashboard.MilestoneDemo ;;
   test)  java -cp out tests.TestRunner ;;
   *)     java -cp out dashboard.SimulatorDriver ;;
esac
