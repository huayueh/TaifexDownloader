#!/bin/bash
set -euo pipefail

# Append-only sync into Splunk-monitored stream directories to prevent
# in-place truncation/overwrite from re-triggering full-file indexing.
# When a file diverges before EOF (e.g. TAIFEX TB_FUTURE_HIS returning
# single-month then spread blocks, or TWSE retroactively renaming a stock),
# append only rows whose leading date column is strictly newer than dst's max
# date — keeping existing dst bytes untouched to avoid Splunk duplicates.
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
        # Safe append-only fallback for date-keyed CSVs when prefix bytes differ
        # (reordered blocks or retroactive upstream label edits).
        append_status=0
        python3 - "$src" "$dst" <<'PY' || append_status=$?
import collections
import re
import sys

src_path, dst_path = sys.argv[1], sys.argv[2]
DATE_RE = re.compile(r"^(?:\d{4}-\d{2}-\d{2}|\d{8})$")

with open(src_path, "rb") as fs, open(dst_path, "rb") as fd:
    src_lines = fs.read().splitlines(keepends=True)
    dst_lines = fd.read().splitlines(keepends=True)

if len(src_lines) < 2 or len(dst_lines) < 2 or src_lines[0] != dst_lines[0]:
    sys.exit(2)

def parse_rows(lines):
    rows = []
    for raw in lines[1:]:
        head = raw.split(b",", 1)[0].decode("ascii", "ignore")
        if not DATE_RE.match(head):
            return None
        rows.append((head, raw))
    return rows

src_rows = parse_rows(src_lines)
dst_rows = parse_rows(dst_lines)
if not src_rows or not dst_rows:
    sys.exit(2)

max_dst_date = max(d for d, _ in dst_rows)
src_le = [r for d, r in src_rows if d <= max_dst_date]
src_gt = [r for d, r in src_rows if d > max_dst_date]
dst_all = [r for _, r in dst_rows]

if collections.Counter(dst_all) == collections.Counter(src_le):
    kind = "reordered"
else:
    dst_counts = collections.Counter(d for d, _ in dst_rows)
    src_le_counts = collections.Counter(d for d, _ in src_rows if d <= max_dst_date)
    if dst_counts != src_le_counts:
        sys.exit(2)
    dst_set = set(dst_all)
    changed = sum(1 for r in src_le if r not in dst_set)
    kind = f"revised:{changed}"

if src_gt:
    with open(dst_path, "ab") as fd:
        for r in src_gt:
            fd.write(r if r.endswith(b"\n") else r + b"\n")
    if kind == "reordered":
        print(f"appended {len(src_gt)} new-date rows (reordered prefix unchanged) to {dst_path}")
    else:
        changed = kind.split(":", 1)[1]
        print(f"WARN: {dst_path} had {changed} revised row(s) on dates <= {max_dst_date} (row counts match); preserved existing prefix and appended {len(src_gt)} new-date rows", file=sys.stderr)
else:
    if kind == "reordered":
        print(f"unchanged {dst_path} (reordered prefix unchanged)")
    else:
        changed = kind.split(":", 1)[1]
        print(f"WARN: {dst_path} had {changed} revised row(s) on dates <= {max_dst_date} (row counts match); no new-date rows to append", file=sys.stderr)
PY
        if [ "$append_status" -ne 0 ]; then
            echo "WARN: $dst diverges before EOF (src=$src_bytes, dst=$dst_bytes); skipping overwrite to avoid Splunk duplicates (use --force to replace)" >&2
            DIVERGED=1
        fi
    fi
done < <(find "$SRC_DIR" -type f -name "$PATTERN" | sort)

if [ "$DIVERGED" -ne 0 ]; then
    exit 2
fi
