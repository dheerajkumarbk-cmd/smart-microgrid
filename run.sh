#!/bin/sh
# Compile and start the Smart Microgrid Power Manager (needs Java 17 or newer).
# Usage: ./run.sh            (extra options are passed on, e.g. ./run.sh --port 8090 --no-browser)
cd "$(dirname "$0")" || exit 1

rm -rf out
mkdir out

# List every .java file (all packages, including ai, live, sim and assistant).
find src -name '*.java' > out/sources.txt

echo "Compiling Java code..."
if ! javac -d out -cp "lib/*" -sourcepath src @out/sources.txt; then
  echo "Compilation failed."
  exit 1
fi

exec java -cp "out:lib/*" microgrid.Main "$@"
