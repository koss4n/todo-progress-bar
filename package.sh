#!/bin/bash
# build.sh first, then this: aligns and signs with tally.keystore.
set -e; cd "$(dirname "$0")"; T=${TOOLS:-/home/claude/tools}; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
python3 align.py build/unsigned.apk build/aligned.apk
java -cp $T/bin/apksig.jar Sign.java build/aligned.apk Tally.apk
