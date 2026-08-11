#!/bin/sh
set -eu

PROJECT_ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
SOURCE="$PROJECT_ROOT/.quality/hooks/pre-commit"
HOOKS_DIR=$(git -C "$PROJECT_ROOT" rev-parse --git-path hooks)
TARGET="$HOOKS_DIR/pre-commit"

[ -f "$SOURCE" ] || {
    printf 'Tracked pre-commit hook not found: %s\n' "$SOURCE" >&2
    exit 1
}

mkdir -p "$HOOKS_DIR"

if [ -e "$TARGET" ] && ! cmp -s "$SOURCE" "$TARGET"; then
    printf 'Refusing to replace a different existing hook: %s\n' "$TARGET" >&2
    exit 1
fi

cp "$SOURCE" "$TARGET"
chmod +x "$TARGET"
printf 'Installed Kataribe quality hook at %s\n' "$TARGET"
