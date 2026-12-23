#!/bin/bash
set -euo pipefail

# Convert TAIFEX CP950/BIG5-HKSCS CSVs to UTF-8, normalize dates to YYYY-MM-DD,
# replace only standalone '-' placeholders with '0' (preserving negative signs),
# and drop trailing blank/note lines so files stay strictly header + data rows.
if [ "$#" -ne 1 ]; then
    echo "Usage: $0 <dir>" >&2
    exit 1
fi

TARGET_DIR="$1"
if [ ! -d "$TARGET_DIR" ]; then
    exit 0
fi

FAILED=0
while IFS= read -r file; do
    tmp_utf8="${file}.utf8.tmp.$$"
    tmp_out="${file}.bq.tmp.$$"

    if iconv -f utf-8 -t utf-8 "$file" > "$tmp_utf8" 2>/dev/null; then
        :
    elif iconv -f CP950 -t utf-8 "$file" > "$tmp_utf8" 2>/dev/null; then
        :
    elif iconv -f BIG5-HKSCS -t utf-8 "$file" > "$tmp_utf8" 2>/dev/null; then
        :
    else
        echo "ERROR: $file failed UTF-8/CP950/BIG5-HKSCS decoding; aborting conversion" >&2
        rm -f "$tmp_utf8" "$tmp_out"
        FAILED=1
        continue
    fi

    tr -d '\r' < "$tmp_utf8" \
        | sed 's/[[:blank:]]//g' \
        | sed -E 's#^([0-9]{4})/([0-9]{1,})/([0-9]{1,})#\1-\2-\3#; s/(^|,)-(,|$)/\10\2/g; s/(^|,)-(,|$)/\10\2/g' \
        | grep -E '^(日期|交易日期|[0-9]{4}-)' > "$tmp_out" || true
    rm -f "$tmp_utf8"

    if [ -s "$tmp_out" ]; then
        mv "$tmp_out" "$file.bq"
        echo "$file done"
    else
        rm -f "$tmp_out"
        echo "WARN: $file produced no matching rows (holiday/empty); skipping" >&2
    fi
    rm -f "$file"
done < <(find "$TARGET_DIR" -type f -name '*.csv' | sort)

if [ "$FAILED" -ne 0 ]; then
    exit 1
fi
