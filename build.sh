#!/bin/bash
# Compila o plugin MortePosition e instala o jar em ../plugins/MortePosition.jar
set -e
cd "$(dirname "$0")"
SERVER_DIR="$(cd .. && pwd)"
JAVAC=$(ls "$SERVER_DIR"/tools/jdk-*/bin/javac | head -1)
JAR=$(ls "$SERVER_DIR"/tools/jdk-*/bin/jar | head -1)
# A API do Purpur/Paper depende de outras libs do servidor (Adventure, Gson...)
CLASSPATH=$(find "$SERVER_DIR/libraries" -name '*.jar' | paste -sd: -)

rm -rf build/classes
mkdir -p build/classes
"$JAVAC" -encoding UTF-8 -cp "$CLASSPATH" -d build/classes \
  src/main/java/re/bia/morteposition/MortePositionPlugin.java
cp src/main/resources/plugin.yml build/classes/plugin.yml
"$JAR" --create --file "$SERVER_DIR/plugins/MortePosition.jar" -C build/classes .
cp "$SERVER_DIR/plugins/MortePosition.jar" ./MortePosition.jar
echo "OK: $SERVER_DIR/plugins/MortePosition.jar"
ls -lh "$SERVER_DIR/plugins/MortePosition.jar"
