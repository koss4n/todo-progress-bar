#!/bin/bash
# Builds the APK with aapt2, javac, d8 and apksig. TOOLS holds those jars and the framework jar.
set -e
cd "$(dirname "$0")"; T=${TOOLS:-/home/claude/tools}; O=build
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
JH=$(dirname $(dirname $(readlink -f $(which javac))))
rm -rf $O; mkdir -p $O/gen $O/classes $O/dex
$T/bin/aapt2 compile --dir res -o $O/res.zip
$T/bin/aapt2 link -I $T/bin/android-all-35.jar --manifest AndroidManifest.xml --java $O/gen -o $O/base.apk \
  --min-sdk-version 26 --target-sdk-version 35 --version-code 1 --version-name 1.0 $O/res.zip
javac -nowarn -Xlint:-options -source 17 -target 17 -parameters -g -cp $T/bin/android-all-35.jar -d $O/classes $(find src $O/gen -name '*.java') 2>&1 | grep -v '^warning\|^Note\|^1 warn' || true
[ -f $O/classes/app/tally/tasks/MainActivity.class ]
java -cp $T/bin/r8.jar com.android.tools.r8.D8 --release --min-api 26 --lib $T/bin/android-all-35.jar --lib $JH --output $O/dex $(find $O/classes -name '*.class')
cp $O/base.apk $O/unsigned.apk; (cd $O/dex && zip -q -X ../unsigned.apk classes.dex)
ls -l $O/unsigned.apk
