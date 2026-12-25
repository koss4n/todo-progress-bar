#!/bin/bash
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; T=${TOOLS:-/home/claude/tools}
rm -rf build/t; mkdir -p build/t/com/android/tools
cat > build/t/com/android/tools/test_config.properties <<X
android_merged_manifest=$PWD/AndroidManifest.xml
android_resource_apk=$PWD/build/base.apk
android_custom_package=app.tally.tasks
X
CP=build/t:build/classes:$(ls $T/testlibs/*.jar | tr '\n' ':')
javac -nowarn -g -d build/t -cp $CP:$T/bin/android-all-35.jar test/app/tally/tasks/*.java 2>&1 | grep -v '^Note' 
java -Xmx4g -Drobolectric.offline=true -Drobolectric.dependency.dir=$T/sdkjars -Drobolectric.usePreinstrumentedJars=false \
 --add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/java.util=ALL-UNNAMED --add-opens java.base/java.io=ALL-UNNAMED --add-opens java.base/java.net=ALL-UNNAMED --add-opens java.base/java.lang.reflect=ALL-UNNAMED --add-opens java.base/java.text=ALL-UNNAMED --add-opens java.desktop/java.awt.font=ALL-UNNAMED --add-opens java.base/jdk.internal.access=ALL-UNNAMED --add-opens java.base/java.nio=ALL-UNNAMED \
 -cp $CP:$T/bin/android-all-35.jar org.junit.runner.JUnitCore app.tally.tasks.TallyTest 2>&1 | grep -vE '^\s+at (org\.(junit|robolectric)|java|jdk|sun)' 
