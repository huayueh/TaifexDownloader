#!/bin/bash
set -euo pipefail

# Append-only sync into Splunk-monitored stream directories to prevent
# in-place truncation/overwrite from re-triggering full-file indexing.
# Usage: sync-stream.sh [--force] <src_dir> <dst_dir> <filename_glob>

FORCE=0
if [ "${1:-}" = "--force" ]; then
    FORCE=1
    shift
fi

if [ "$#" -ne 3 ]; then
    echo "Usage: $0 [--force] <src_dir> <dst_dir> <filename_glob>" >&2
    exit 1
fi

SRC_DIR="$1"
DST_DIR="$2"
PATTERN="$3"

mkdir -p "$DST_DIR"
TMP_PARENT="$(dirname "$DST_DIR")"
TMP_FILE=""
cleanup() {
    if [ -n "$TMP_FILE" ] && [ -f "$TMP_FILE" ]; then
        rm -f "$TMP_FILE"
    fi
}
trap cleanup EXIT

if [ ! -d "$SRC_DIR" ]; then
    exit 0
fi

DIVERGED=0
while IFS= read -r src; do
    rel="${src#"$SRC_DIR"/}"
    dst="$DST_DIR/$rel"
    mkdir -p "$(dirname "$dst")"

    src_bytes=$(wc -c < "$src" | tr -d ' ')
    if [ "$src_bytes" -eq 0 ]; then
        echo "WARN: $src is empty (0 bytes); skipping sync for $dst" >&2
        continue
    fi

    if [ ! -f "$dst" ]; then
        TMP_FILE="$TMP_PARENT/.sync_tmp.$$"
        cp "$src" "$TMP_FILE"
        mv "$TMP_FILE" "$dst"
        TMP_FILE=""
        echo "created $dst"
        continue
    fi

    if cmp -s "$src" "$dst"; then
        echo "unchanged $dst"
        continue
    fi

    dst_bytes=$(wc -c < "$dst" | tr -d ' ')

    if [ "$dst_bytes" -gt 0 ]; then
        last_byte=$(tail -c 1 "$dst" | od -An -tx1 | tr -d ' \n')
        if [ "$last_byte" != "0a" ]; then
            echo "WARN: $dst does not end with newline (possible torn write); skipping append (use --force to replace)" >&2
            DIVERGED=1
            continue
        fi
    fi

    if [ "$dst_bytes" -gt 0 ] && [ "$src_bytes" -gt "$dst_bytes" ] && head -c "$dst_bytes" "$src" | cmp -s - "$dst"; then
        tail -c "+$((dst_bytes + 1))" "$src" >> "$dst"
        echo "appended $((src_bytes - dst_bytes)) bytes to $dst"
    elif [ "$FORCE" -eq 1 ]; then
        TMP_FILE="$TMP_PARENT/.sync_tmp.$$"
        cp "$src" "$TMP_FILE"
        mv "$TMP_FILE" "$dst"
        TMP_FILE=""
        echo "force-replaced $dst"
    else
        echo "WARN: $dst diverges before EOF (src=$src_bytes, dst=$dst_bytes); skipping overwrite to avoid Splunk duplicates (use --force to replace)" >&2
        DIVERGED=1
    fi
done < <(find "$SRC_DIR" -type f -name "$PATTERN" | sort)

if [ "$DIVERGED" -ne 0 ]; then
    exit 2
fi
