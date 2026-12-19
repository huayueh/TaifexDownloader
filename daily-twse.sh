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
java -cp "$CLASSPATH" -Xms512m -Xmx2048m taifex.downloader.TwseRunner $(date +"%Y %m %d")

"$SCRIPT_DIR/bash/sync-stream.sh" ${1:+"$1"} target/Twse "$HOME/Documents/Twse-stream" '*.csv'

echo "moved TWSE data to splunk folder"
#taifex date yyyy-mm-dd
#twse date yyyymmdd
