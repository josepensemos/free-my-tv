#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p out/original-tests
"${JAVA_HOME:+$JAVA_HOME/bin/}javac" -encoding UTF-8 -d out/original-tests \
  app/src/io/freemytv/OriginalRecord.java tests/OriginalRecordTest.java
"${JAVA_HOME:+$JAVA_HOME/bin/}java" -cp out/original-tests io.freemytv.OriginalRecordTest
