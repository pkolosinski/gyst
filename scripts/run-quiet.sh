#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -lt 2 ]; then
    echo "Usage: $0 <label> <command...>" >&2
    exit 2
fi

label="$1"
shift

log_file="$(mktemp)"
trap 'rm -f "$log_file"' EXIT

if "$@" >"$log_file" 2>&1; then
    printf '✓ %s\n' "$label"
else
    status=$?
    printf '✗ %s (exit %d)\n' "$label" "$status" >&2
    cat "$log_file" >&2
    exit "$status"
fi
