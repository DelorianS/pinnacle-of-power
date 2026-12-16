#!/bin/sh
# Offline audit and pictures of the apartments. Starts no game. Run from the repository root after `gradlew build`.
# Usage: tools/apartment-preview/run.sh audit | picture <name> <width> <height> <out.png>
set -e
export JAVA_HOME="${JAVA_HOME:-C:/Program Files/Java/jdk-17.0.4}"
OUT=build/apartment-preview
mkdir -p "$OUT/classes"
if [ ! -f "$OUT/classpath.txt" ]; then
  cat > "$OUT/classpath.gradle" <<'G'
allprojects { afterEvaluate { tasks.register('printCp') { doLast { new File(rootDir, 'build/apartment-preview/classpath.txt').text =
        (sourceSets.main.compileClasspath.files + sourceSets.main.runtimeClasspath.files).join(';') } } } }
G
  ./gradlew.bat -I "$OUT/classpath.gradle" printCp -q
fi
CP="$OUT/classes;$(cat "$OUT/classpath.txt")"
"$JAVA_HOME/bin/javac" -proc:none -nowarn -encoding UTF-8 -cp "$CP" -d "$OUT/classes" tools/apartment-preview/*.java
MAIN=Audit; [ "$1" = picture ] && MAIN=Picture
shift
"$JAVA_HOME/bin/java" -Xmx5g -cp "$CP" "com.pinnacle.pop.city.$MAIN" "$@"
