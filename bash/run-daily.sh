#!/bin/bash
set -euo pipefail

# Unified daily orchestrator for TaifexDownloader (cron-safe on macOS).
# Usage: run-daily.sh [--force] [YYYY MM DD]

export PATH="/opt/homebrew/opt/openjdk@21/bin:/opt/homebrew/bin:/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin"
export TZ="Asia/Taipei"

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$PROJECT_DIR"

export TAIFEX_STREAM_DIR="${TAIFEX_STREAM_DIR:-$HOME/data/Taifex-stream}"
export TWSE_STREAM_DIR="${TWSE_STREAM_DIR:-$HOME/data/Twse-stream}"
export LOG_DIR="$PROJECT_DIR/var/logs"
STATE_DIR="$PROJECT_DIR/var/state"
LOCK_DIR="/tmp/taifex-downloader.lock"

mkdir -p "$LOG_DIR" "$STATE_DIR"

FORCE=0
FORCE_FLAG=()
DATE_ARGS=()
for arg in "$@"; do
    if [ "$arg" = "--force" ]; then
        FORCE=1
        FORCE_FLAG=("--force")
    else
        DATE_ARGS+=("$arg")
    fi
done

EXPLICIT_DATE=0
if [ "${#DATE_ARGS[@]}" -eq 3 ]; then
    EXPLICIT_DATE=1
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

TARGET_DATE="${YEAR}-${MONTH}-${DAY}"
TARGET_YYYYMM="${YEAR}_${MONTH}"
TARGET_COMPACT="${YEAR}${MONTH}${DAY}"
TODAY_STR="$(date +"%Y-%m-%d")"
CURRENT_HHMM="$(date +"%H%M")"
LOG_FILE="$LOG_DIR/daily-${YEAR}-${MONTH}.log"
LAST_SUCCESS_FILE="$STATE_DIR/last_success_date"
LAST_MONTH_FILE="$STATE_DIR/last_synced_month"

log() {
    echo "$(date '+%Y-%m-%d %H:%M:%S %Z') [run-daily] $*" | tee -a "$LOG_FILE"
}

acquire_lock() {
    if mkdir "$LOCK_DIR" 2>/dev/null; then
        echo "$$" > "$LOCK_DIR/pid"
        return 0
    fi
    if [ -f "$LOCK_DIR/pid" ]; then
        local old_pid
        old_pid="$(cat "$LOCK_DIR/pid" 2>/dev/null || true)"
        if [ -n "$old_pid" ] && kill -0 "$old_pid" 2>/dev/null; then
            log "SKIP: another instance is already running (pid=$old_pid)"
            exit 0
        fi
        log "WARN: removing stale lock (pid=${old_pid:-unknown})"
        rm -rf "$LOCK_DIR"
        if mkdir "$LOCK_DIR" 2>/dev/null; then
            echo "$$" > "$LOCK_DIR/pid"
            return 0
        fi
    fi
    log "SKIP: could not acquire lock $LOCK_DIR"
    exit 0
}

release_lock() {
    if [ -d "$LOCK_DIR" ] && [ -f "$LOCK_DIR/pid" ] && [ "$(cat "$LOCK_DIR/pid" 2>/dev/null || true)" = "$$" ]; then
        rm -rf "$LOCK_DIR"
    fi
}

acquire_lock
trap release_lock EXIT

# Time guard: TWSE margin/borrow data is not guaranteed ready until 21:00
if [ "$TARGET_DATE" = "$TODAY_STR" ] && [ "$FORCE" -eq 0 ] && [ "$CURRENT_HHMM" -lt 2100 ]; then
    log "SKIP: current time $CURRENT_HHMM is before 21:00 readiness cutoff (use --force to override)"
    exit 0
fi

# Idempotency guard: skip if today already completed with verified data
if [ "$FORCE" -eq 0 ] && [ -f "$LAST_SUCCESS_FILE" ] && [ "$(cat "$LAST_SUCCESS_FILE" 2>/dev/null || true)" = "$TARGET_DATE" ]; then
    log "SKIP: $TARGET_DATE already completed successfully"
    exit 0
fi

# Build only if JAR is missing or source/pom changed (never mvn clean)
JAR_PATH="$PROJECT_DIR/target/taifex-downloader-1.0-SNAPSHOT.jar"
NEEDS_BUILD=0
if [ ! -f "$JAR_PATH" ]; then
    NEEDS_BUILD=1
elif [ "$PROJECT_DIR/pom.xml" -nt "$JAR_PATH" ]; then
    NEEDS_BUILD=1
elif [ -n "$(find "$PROJECT_DIR/src/main" -type f -newer "$JAR_PATH" -print -quit 2>/dev/null || true)" ]; then
    NEEDS_BUILD=1
fi

if [ "$NEEDS_BUILD" -eq 1 ]; then
    log "Building JAR (mvn -q -DskipTests package)..."
    mvn -q -DskipTests package 2>&1 | tee -a "$LOG_FILE"
fi

# Previous-month catch-up on days 01..05 to recover missed month-end / CNY-boundary runs
if [ "$EXPLICIT_DATE" -eq 0 ] && [ "$((10#$DAY))" -le 5 ]; then
    PREV_DATE="$(python3 -c 'import datetime; d=datetime.date.today().replace(day=1)-datetime.timedelta(days=1); print(d.strftime("%Y %m %d"))')"
    read -r PREV_Y PREV_M PREV_D <<< "$PREV_DATE"
    PREV_YM="${PREV_Y}_${PREV_M}"
    LAST_MONTH="$(cat "$LAST_MONTH_FILE" 2>/dev/null || true)"
    if [ "$LAST_MONTH" != "$PREV_YM" ]; then
        log "Running previous-month catch-up for ${PREV_Y}-${PREV_M}-${PREV_D}..."
        CATCHUP_RC=0
        "$PROJECT_DIR/daily-taifex.sh" "$PREV_Y" "$PREV_M" "$PREV_D" 2>&1 | tee -a "$LOG_FILE" || CATCHUP_RC=$?
        "$PROJECT_DIR/daily-twse.sh" "$PREV_Y" "$PREV_M" "$PREV_D" 2>&1 | tee -a "$LOG_FILE" || CATCHUP_RC=$?
        if [ "$CATCHUP_RC" -eq 0 ]; then
            echo "$PREV_YM" > "$LAST_MONTH_FILE"
            log "Previous-month catch-up completed for $PREV_YM"
        else
            log "WARN: previous-month catch-up for $PREV_YM exited with rc=$CATCHUP_RC"
        fi
    fi
fi

log "Starting daily run for $TARGET_DATE (taifex=$TAIFEX_STREAM_DIR, twse=$TWSE_STREAM_DIR)"

TAIFEX_RC=0
TWSE_RC=0
"$PROJECT_DIR/daily-taifex.sh" ${FORCE_FLAG[@]+"${FORCE_FLAG[@]}"} "$YEAR" "$MONTH" "$DAY" 2>&1 | tee -a "$LOG_FILE" || TAIFEX_RC=$?
"$PROJECT_DIR/daily-twse.sh" ${FORCE_FLAG[@]+"${FORCE_FLAG[@]}"} "$YEAR" "$MONTH" "$DAY" 2>&1 | tee -a "$LOG_FILE" || TWSE_RC=$?

if [ "$TAIFEX_RC" -ne 0 ] || [ "$TWSE_RC" -ne 0 ]; then
    log "ERROR: run failed for $TARGET_DATE (taifex_rc=$TAIFEX_RC, twse_rc=$TWSE_RC)"
    exit 1
fi

# Verify whether today's data actually appeared (distinguishes holiday/late-publish from completed trading day)
HAS_CREDIT=0
HAS_BORROW=0
CREDIT_FILE="$TWSE_STREAM_DIR/CREDIT_TRANS/${TARGET_YYYYMM}.csv"
BORROW_FILE="$TWSE_STREAM_DIR/BORROW_SELL/${TARGET_YYYYMM}.csv"

if [ -f "$CREDIT_FILE" ] && grep -q "^${TARGET_COMPACT}," "$CREDIT_FILE"; then
    HAS_CREDIT=1
fi
if [ -f "$BORROW_FILE" ] && grep -q "^${TARGET_COMPACT}," "$BORROW_FILE"; then
    HAS_BORROW=1
fi

if [ "$HAS_CREDIT" -eq 1 ] && [ "$HAS_BORROW" -eq 1 ]; then
    echo "$TARGET_DATE" > "$LAST_SUCCESS_FILE"
    log "SUCCESS: $TARGET_DATE completed with verified CREDIT_TRANS and BORROW_SELL rows"
else
    log "OK (no data): $TARGET_DATE had CREDIT_TRANS=$HAS_CREDIT BORROW_SELL=$HAS_BORROW (holiday/CNY or late publish; state not finalized)"
fi
