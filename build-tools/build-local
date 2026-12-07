#!/usr/bin/env bash
set -euo pipefail

readonly JAVA_HOME_PATH="/usr/lib/jvm/java-25-graalvm"
readonly ROOT_DIR="$(cd -- "$(dirname -- "$0")/.." && pwd)"

if [ ! -x "$JAVA_HOME_PATH/bin/java" ]; then
    echo "Java executable not found under '$JAVA_HOME_PATH'" >&2
    exit 1
fi

if [ ! -x "$JAVA_HOME_PATH/bin/native-image" ]; then
    echo "native-image is not available under '$JAVA_HOME_PATH'" >&2
    exit 1
fi

export JAVA_HOME="$JAVA_HOME_PATH"
export PATH="$JAVA_HOME/bin:$PATH"

mvn -B -f "$ROOT_DIR/pom.xml" -pl \
    versioning-tool/versioning-tool-core,changelog-tool/changelog-tool-core \
    -am clean package
