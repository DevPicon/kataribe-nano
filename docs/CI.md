# Continuous integration

The GitHub Actions workflow in `.github/workflows/ci.yml` adapts the tracked local contracts; it
does not replace them. Pull requests and pushes to `main` run three jobs:

- Kotlin formatting/static analysis (`./quality-kotlin verify`).
- Kotlin common/Android host tests (`./quality-kotlin test`) and `:androidApp:assembleDebug`.
- Swift quality, Kotlin iOS arm64 compilation, and an unsigned iOS `build-for-testing` build on
  macOS.

The workflow never downloads the multi-gigabyte Gemma model and never claims physical-device or
store-signing validation. Those checks remain explicit release tasks. Job concurrency cancels a
stale run for the same ref so macOS capacity is not consumed by superseded commits.

Local parity:

```sh
./quality-kotlin verify
./quality-kotlin test
ANDROID_USER_HOME="$PWD/build/android-home" \
  GRADLE_USER_HOME="$PWD/build/gradle-user-home" \
  ./gradlew :androidApp:assembleDebug
./quality-swift verify
GRADLE_USER_HOME="$PWD/build/gradle-user-home" ./gradlew :shared:compileKotlinIosArm64
```

The local pre-commit hook is a fast staged-file gate. CI remains authoritative when the hook is
not installed or is bypassed. Current managed environments may block SwiftPM/CoreSimulator or the
Kotlin/Native cache; such failures should be reported as CI environment failures, not converted
into passing validation claims.
