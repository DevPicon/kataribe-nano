#!/bin/sh
set -eu

PROJECT_ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
FIXTURE_ROOT=$(mktemp -d "${TMPDIR:-/tmp}/kataribe-quality-hook.XXXXXX")
trap 'rm -rf "$FIXTURE_ROOT"' EXIT HUP INT TERM

new_fixture() {
    name=$1
    fixture="$FIXTURE_ROOT/$name"
    mkdir -p "$fixture/.quality/hooks"
    cp "$PROJECT_ROOT/.quality/hooks/pre-commit" "$fixture/.quality/hooks/pre-commit"
    chmod +x "$fixture/.quality/hooks/pre-commit"

    (
        cd "$fixture"
        git init -q
        git config user.email quality-test@example.com
        git config user.name 'Quality Hook Test'
    )

    cat >"$fixture/quality-kotlin" <<'EOF'
#!/bin/sh
set -eu
[ "${1:-}" = verify ]
printf 'kotlin\n' >>"$QUALITY_TEST_LOG"
EOF
    cat >"$fixture/quality-swift" <<'EOF'
#!/bin/sh
set -eu
[ "${1:-}" = verify ]
printf 'swift\n' >>"$QUALITY_TEST_LOG"
EOF
    chmod +x "$fixture/quality-kotlin" "$fixture/quality-swift"
    printf '%s\n' "$fixture"
}

assert_log() {
    expected=$1
    actual_file=$2
    actual=$(cat "$actual_file")
    [ "$actual" = "$expected" ] || {
        printf 'Expected log "%s", got "%s"\n' "$expected" "$actual" >&2
        exit 1
    }
}

assert_fails() {
    if "$@" >/dev/null 2>&1; then
        printf 'Expected command to fail: %s\n' "$*" >&2
        exit 1
    fi
}

android_fixture=$(new_fixture kotlin)
QUALITY_TEST_LOG="$android_fixture/quality.log"
export QUALITY_TEST_LOG
: >"$QUALITY_TEST_LOG"
printf 'fun main() = Unit\n' >"$android_fixture/Sample.kt"
git -C "$android_fixture" add Sample.kt
(cd "$android_fixture" && ./.quality/hooks/pre-commit)
assert_log kotlin "$QUALITY_TEST_LOG"

swift_fixture=$(new_fixture swift)
QUALITY_TEST_LOG="$swift_fixture/quality.log"
export QUALITY_TEST_LOG
: >"$QUALITY_TEST_LOG"
printf 'let sample = true\n' >"$swift_fixture/Sample.swift"
git -C "$swift_fixture" add Sample.swift
(cd "$swift_fixture" && ./.quality/hooks/pre-commit)
assert_log swift "$QUALITY_TEST_LOG"

mixed_fixture=$(new_fixture mixed)
QUALITY_TEST_LOG="$mixed_fixture/quality.log"
export QUALITY_TEST_LOG
: >"$QUALITY_TEST_LOG"
printf 'fun main() = Unit\n' >"$mixed_fixture/Sample.kt"
printf 'let sample = true\n' >"$mixed_fixture/Sample.swift"
git -C "$mixed_fixture" add Sample.kt Sample.swift
(cd "$mixed_fixture" && ./.quality/hooks/pre-commit)
assert_log "kotlin
swift" "$QUALITY_TEST_LOG"

docs_fixture=$(new_fixture docs)
QUALITY_TEST_LOG="$docs_fixture/quality.log"
export QUALITY_TEST_LOG
: >"$QUALITY_TEST_LOG"
printf '# Documentation\n' >"$docs_fixture/README.md"
git -C "$docs_fixture" add README.md
(cd "$docs_fixture" && ./.quality/hooks/pre-commit)
assert_log '' "$QUALITY_TEST_LOG"

collision_fixture=$(new_fixture collision)
printf '# existing hook\n' >"$collision_fixture/.git/hooks/pre-commit"
chmod +x "$collision_fixture/.git/hooks/pre-commit"
if (cd "$collision_fixture" && "$PROJECT_ROOT/scripts/install-quality-hook.sh") >/dev/null 2>&1; then
    printf 'Expected installer to refuse a different existing hook.\n' >&2
    exit 1
fi

printf 'Quality hook dispatch tests passed.\n'
