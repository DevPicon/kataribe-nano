# LiteRT-LM runtime versions

Both native targets are pinned to LiteRT-LM `0.20.0`. They were aligned on 2026-11-26 in commit
`8044afe` (Memory 09), which needed the embedding API on Android and iOS. Response schemas for
[grounded narration](grounded-narrative-plans.md) use the same version.

| Target | Runtime | Pin and provenance |
| --- | --- | --- |
| Android | `com.google.ai.edge.litertlm:litertlm-android` | `0.20.0` from Maven, set by `litertlm` in `gradle/libs.versions.toml` |
| iOS | Local Swift package `LiteRTLM` | upstream release `v0.20.0`, imported as a local package because the remote package's unsafe linker flags are rejected by SwiftPM |

Two modules use the Android dependency: `:shared` for narration and `:memory:runtime` for
embeddings. To check the resolved version:

```sh
./gradlew :shared:dependencies \
  --configuration androidHostTestCompileClasspath | rg 'litertlm-android'
```

The expected result includes:

```text
com.google.ai.edge.litertlm:litertlm-android:0.20.0
```

The iOS binary target URL and checksum are kept in `iosApp/LocalPackages/LiteRTLM/Package.swift`.
The Swift sources beside it must come from the same upstream release as the binary.

## Validation of 0.20.0

| Environment | Evidence |
| --- | --- |
| Galaxy S25 (`SM-S931B`), CPU | Embeddings, narration, model coexistence and constrained plans |
| Android emulator with networking unavailable | Semantic memory and narration with both local models |
| iPhone 16 Pro Simulator, iOS 18.5 | Full app link, semantic recall, narration and restart |
| Physical iPhone | **Not run on 0.20.0**; only arm64 compilation |

See the [Memory 09](../development/increments/memory-09-validation.md) and
[Narration 10](../development/increments/narration-10-validation.md) reports.

The upgrade therefore does not yet meet the full policy below: the five-turn run has not been
repeated on a physical iPhone. Peak memory was not measured, and narration quality was not
compared between 0.15.0 and 0.20.0.

## History

| Date | Android | iOS | Notes |
| --- | --- | --- | --- |
| 2026-08-10 | `0.15.0` | `v0.12.0` | Task 046 replaced Android's `latest.release` with an explicit pin |
| 2026-11-26 | `0.20.0` | `v0.20.0` | Aligned by Memory 09 |

Reports dated before 2026-11-26 describe the older versions and are kept as historical evidence.
That includes the [iPhone 12 mini five-turn run](../testing/cross-platform-tuning-notes.md) of
2026-08-11 on `v0.12.0`.

## Upgrade policy

Any runtime upgrade must review upstream release notes and API changes, update the explicit pin or
binary checksum, perform a clean Android build and iOS package resolution/compile, then repeat
the same five-turn validation on the identified physical devices. Record latency, peak memory,
model-load failures, and narration differences before merging the upgrade.
