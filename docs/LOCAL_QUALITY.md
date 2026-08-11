# Kataribe Nano Local Quality Contracts

Status: implemented for local adoption; CI is tracked separately in Task 048.

## Goal

Kataribe Nano keeps Kotlin and Swift verification reproducible without making either platform
toolchain a prerequisite for the other. The tracked commands are the source of truth; the local
Git hook is a convenience dispatcher and is not the only enforcement boundary.

```text
./quality-kotlin verify   # ktlint + Detekt, non-writing
./quality-kotlin format   # explicit Kotlin formatting
./quality-kotlin test     # shared Android host tests

./quality-swift verify    # SwiftFormat + SwiftLint, non-writing
./quality-swift format    # explicit Swift formatting
./quality-swift test      # generic iOS build-for-testing
```

## Kotlin contract

The Kotlin contract covers `commonMain`, Kotlin platform source sets, Kotlin tests, Gradle Kotlin
files, and Android app Kotlin. It pins ktlint 1.8.0 and Detekt 1.23.8 and verifies each downloaded
archive with SHA-256 before execution. Tool archives are cached under the ignored
`.quality/kotlin/cache/` directory.

The initial Detekt configuration intentionally disables only rules that are either noisy for this
Compose/KMP MVP or already represented by a more focused check. The function-parameter threshold
is 10 to avoid treating existing screen-level Compose contracts as a new finding; larger UI
surfaces remain visible in the reviewed baseline. New findings fail verification; baseline debt
must be introduced narrowly and explained in the task that creates it. The only naming exception
is PascalCase for functions annotated `@Composable`.

## Swift contract

The Swift contract owns `iosApp/iosApp` and excludes the vendored
`iosApp/LocalPackages/LiteRTLM` overlay. It pins SwiftFormat 0.62.1 and SwiftLint 0.65.0 with
SHA-256-verified portable archives cached under `.quality/swift/cache/`.

`quality-swift test` runs `xcodebuild build-for-testing` against the `iosApp` project on a generic
iOS destination. It proves source/package compilation, not physical-device execution.

## Hook dispatch

Install the optional tracked hook with:

```sh
./scripts/install-quality-hook.sh
```

The hook reads `git diff --cached --name-only --diff-filter=ACMR`:

- Kotlin/Gradle changes run only `quality-kotlin verify`.
- Swift/Xcode changes run only `quality-swift verify`.
- Mixed commits run Kotlin first, then Swift, and fail fast.
- Documentation-only commits skip both platform contracts.
- Hook/configuration changes run both contracts.

The installer is idempotent for the tracked hook and refuses to overwrite a different existing
local hook. Verification never formats files automatically.

The dispatcher checks the current working tree, as is normal for a local hook. Contributors should
avoid mixing unstaged platform changes with a commit that triggers that platform's verification.

## Verification record

Task 043 is complete only after all of the following pass:

- `./scripts/test-quality-hook.sh` dispatches Kotlin-only, Swift-only, mixed, documentation-only,
  and collision fixtures correctly.
- `./quality-kotlin verify` and `./quality-kotlin test` pass.
- `./quality-swift verify` and `./quality-swift test` pass, or the exact environment blocker is
  recorded with a re-test action.
- `verify` leaves the working tree unchanged.
- `format` is run separately, its diff is inspected, and verification is rerun.

### Current verification record

On 2026-08-10, `quality-kotlin verify`, `quality-kotlin test`, `quality-swift verify`,
`scripts/test-quality-hook.sh`, and `git diff --check` passed. Kotlin host tests completed with
32 actionable Gradle tasks. `quality-swift test` reached Xcode package resolution, but this
environment could not complete SwiftPM/CoreSimulator service access; the escalated retry made no
progress and was stopped. Re-run `./quality-swift test` on a macOS/Xcode session with writable
SwiftPM caches and CoreSimulator services before relying on the iOS build result.

## Upgrade policy

Tool upgrades are explicit tasks. Update one platform at a time, review release notes, update the
checksum, run the formatter in lint mode, run static analysis and tests, inspect the diff, and only
then adopt the new version. Vendored LiteRT-LM sources are upgraded through the LiteRT-LM runtime
task, not through this quality contract.
