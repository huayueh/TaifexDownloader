#!/bin/bash
set -euo pipefail

export TZ="Asia/Taipei"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

FORCE_FLAG=()
DATE_ARGS=()
for arg in "$@"; do
    if [ "$arg" = "--force" ]; then
        FORCE_FLAG=("--force")
    else
        DATE_ARGS+=("$arg")
    fi
done

if [ "${#DATE_ARGS[@]}" -eq 3 ]; then
    YEAR="${DATE_ARGS[0]}"
    MONTH="${DATE_ARGS[1]}"
    DAY="${DATE_ARGS[2]}"
elif [ "${#DATE_ARGS[@]}" -eq 0 ]; then
    YEAR="$(date +"%Y")"
    MONTH="$(date +"%m")"
    DAY="$(date +"%d")"
else
    echo "Usage: $0 [--force] [YYYY MM DD]" >&2
    exit 1
fi

STREAM_DIR="${TAIFEX_STREAM_DIR:-$HOME/data/Taifex-stream}"
LOG_DIR="${LOG_DIR:-$SCRIPT_DIR/var/logs}"
mkdir -p "$LOG_DIR"

JAVA_BIN="${JAVA_BIN:-java}"
if ! command -v "$JAVA_BIN" >/dev/null 2>&1 && [ -x /opt/homebrew/opt/openjdk@21/bin/java ]; then
    JAVA_BIN="/opt/homebrew/opt/openjdk@21/bin/java"
fi

if [ ! -f "$SCRIPT_DIR/target/taifex-downloader-1.0-SNAPSHOT.jar" ]; then
    mvn -q -DskipTests package
fi

CLASSPATH=""
for i in target/*.jar; do
    CLASSPATH="$CLASSPATH:$i"
done
CLASSPATH="${CLASSPATH#:}"

# Clear only this runner's staging subdir to prevent append=true duplicates on reruns
rm -rf target/Taifex
mkdir -p target/Taifex

"$JAVA_BIN" -Duser.timezone=Asia/Taipei -Dlog.location="$LOG_DIR" -cp "$CLASSPATH" -Xms512m -Xmx2048m taifex.downloader.TaifexRunner "$YEAR" "$MONTH" "$DAY"

"$SCRIPT_DIR/bash/2utf8.sh" target/Taifex

"$SCRIPT_DIR/bash/sync-stream.sh" ${FORCE_FLAG[@]+"${FORCE_FLAG[@]}"} target/Taifex "$STREAM_DIR" '*.csv.bq'

echo "synced Taifex data to $STREAM_DIR"
