#!/bin/bash
set -euo pipefail

# On-demand pull from oracle-vm into local ~/data (for catch-up after Mac sleep).
# Uses append-only sync-stream.sh for Taifex-stream/Twse-stream to avoid Splunk
# duplicates, and --ignore-existing for immutable Tick ZIPs.
# Usage: pull-from-remote.sh [--dry-run] [taifex|twse|tick|all]

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
REMOTE_HOST="${ORACLE_VM_HOST:-oracle-vm}"
REMOTE_DATA="${REMOTE_DATA_DIR:-/home/ubuntu/data}"
LOCAL_DATA="${LOCAL_DATA_DIR:-$HOME/data}"

DRY_RUN=0
TARGET="all"
for arg in "$@"; do
    case "$arg" in
        --dry-run) DRY_RUN=1 ;;
        taifex|twse|tick|all) TARGET="$arg" ;;
        *) echo "Usage: $0 [--dry-run] [taifex|twse|tick|all]" >&2; exit 1 ;;
    esac
done

RSYNC_DRY=()
if [ "$DRY_RUN" -eq 1 ]; then
    RSYNC_DRY=("--dry-run")
fi

STAGING=""
cleanup() {
    if [ -n "$STAGING" ] && [ -d "$STAGING" ]; then
        rm -rf "$STAGING"
    fi
}
trap cleanup EXIT

pull_stream() {
    local name="$1" pattern="$2"
    local src="${REMOTE_HOST}:${REMOTE_DATA}/${name}/"
    local dst="${LOCAL_DATA}/${name}"
    if [ "$DRY_RUN" -eq 1 ]; then
        echo "=== DRY-RUN: $name ==="
        rsync -av --dry-run "$src" "$dst/"
        return 0
    fi
    STAGING="$(mktemp -d)"
    echo "=== Staging $name from $REMOTE_HOST ==="
    rsync -a --include='*/' --include="$pattern" --exclude='*' "$src" "$STAGING/"
    "$SCRIPT_DIR/sync-stream.sh" "$STAGING" "$dst" "$pattern"
    rm -rf "$STAGING"
    STAGING=""
}

pull_tick() {
    local src="${REMOTE_HOST}:${REMOTE_DATA}/Tick/"
    local dst="${LOCAL_DATA}/Tick/"
    mkdir -p "$dst"
    echo "=== Pulling Tick (--ignore-existing) from $REMOTE_HOST ==="
    rsync -av --ignore-existing ${RSYNC_DRY[@]+"${RSYNC_DRY[@]}"} "$src" "$dst"
}

case "$TARGET" in
    taifex) pull_stream "Taifex-stream" '*.csv.bq' ;;
    twse)   pull_stream "Twse-stream" '*.csv' ;;
    tick)   pull_tick ;;
    all)
        pull_stream "Taifex-stream" '*.csv.bq'
        pull_stream "Twse-stream" '*.csv'
        pull_tick
        ;;
esac
