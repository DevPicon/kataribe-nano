# LiteRT-LM runtime versions

Task 046 records the runtime inputs used by each native target. The versions are intentionally
not forced to match until the iOS package can be upgraded and validated without losing its local
package/linker workaround.

| Target | Runtime | Pin and provenance |
| --- | --- | --- |
| Android | `com.google.ai.edge.litertlm:litertlm-android` | `0.15.0` from Maven; previously resolved with `latest.release` on 2026-08-10 |
| iOS | Local Swift package `LiteRTLM` | upstream release `v0.12.0`, imported as a local package because the remote package's unsafe linker flags are rejected by SwiftPM |

The Android pin was chosen from the actual dependency graph, not from stale documentation:

```sh
GRADLE_USER_HOME=build/gradle-user-home \
  ./gradlew :shared:dependencies \
  --configuration androidHostTestCompileClasspath | rg 'litertlm-android'
```

The expected result includes:

```text
com.google.ai.edge.litertlm:litertlm-android:0.15.0
```

The iOS package remains at `v0.12.0` for this task. Its binary target URL and checksum are kept in
`iosApp/LocalPackages/LiteRTLM/Package.swift`; changing that package is a separate runtime-upgrade
task that must include package resolution, arm64 compilation, device startup, and narration
benchmarks.

## Upgrade policy

Any runtime upgrade must review upstream release notes and API changes, update the explicit pin or
binary checksum, perform a clean Android build and iOS package resolution/compile, then repeat
the same five-turn validation on the identified physical devices. Record latency, peak memory,
model-load failures, and narration differences before merging the upgrade.
