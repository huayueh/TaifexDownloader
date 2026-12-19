#!/bin/bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

mvn clean package

CLASSPATH=
for i in target/*.jar; do
    CLASSPATH=$CLASSPATH:$i
done
CLASSPATH=${CLASSPATH#:}
echo "$CLASSPATH"

#java -cp $CLASSPATH -Xms512m -Xmx2048m taifex.downloader.DwnRunner 2022 11 25
java -cp "$CLASSPATH" -Xms512m -Xmx2048m taifex.downloader.TaifexRunner $(date +"%Y %m %d")

"$SCRIPT_DIR/bash/2utf8.sh" target/Taifex

"$SCRIPT_DIR/bash/sync-stream.sh" ${1:+"$1"} target/Taifex "$HOME/Documents/Taifex-stream" '*.csv.bq'

echo "moved Taifex data to splunk folder"
#taifex date yyyy-mm-dd
#twse date yyyymmdd
