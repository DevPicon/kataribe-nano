# Task 040C — TerminalInput IME regression record

Date: 2026-08-10

## Root cause and correction

`TerminalInput` had two competing sources of truth: a local `TextFieldValue` and a plain
`String` arriving through the ViewModel. A delayed parent recomposition could therefore replace
the IME buffer between keystrokes. The previous local-state fix also reconciled that value during
composition, which did not protect against the observed `Karmon` → `monKar` failure.

The component now keeps the IME-facing `TextFieldValue` in `TerminalInputState`, reconciles
external values from a keyed effect, and ignores a stale parent value until the accepted callback
value is acknowledged. The callback returns the accepted text, so character-name normalization
(40-character limit) is applied before the next IME event. Both the character-name and story-action
fields use this component.

## Automated coverage

- `shared/src/commonTest/.../ui/components/TerminalInputStateTest.kt`
  - rapid `K`, `Ka`, `Kar`, `Karm`, `Karmo`, `Karmon` with lagging parent values remains `Karmon`;
  - accepted normalization moves selection to the safe end position;
  - an acknowledged external replacement updates the field and selection.
- `./quality-kotlin test` — PASS; `:shared:testAndroidHostTest` completed successfully.
- `./quality-kotlin verify` — PASS.

## Physical-device evidence

### Android — Samsung SM-S938U, Android 16 / API 36

- `adb devices -l` showed the authorized physical Samsung.
- `GRADLE_USER_HOME=build/gradle-user-home ./gradlew :androidApp:installDebug` — PASS;
  APK installed on one device.
- The app was launched, the character dossier opened, and the name field received the rapid
  sequence `K`, `a`, `r`, `m`, `o`, `n` through the device input service.
- `uiautomator dump` reported the focused `android.widget.EditText` text as `Karmon` (not
  `monKar`). This is a debug-build smoke; keyboard/predictive-text settings were not changed.
- Story-action physical smoke: BLOCKED because the installed build had no local model, so
  `START GAME` remained disabled. Re-test after a model-ready fixture or installed model.

### iOS — iPhone 12 mini, iOS 26.5

- `xcrun devicectl list devices` showed the paired physical iPhone with Developer Mode and
  developer services available.
- `xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -destination
  'id=<iPhone-12-mini>' -derivedDataPath build/XcodeDerivedData/Task040C
  -clonedSourcePackagesDirPath build/SourcePackages build` — BLOCKED during SwiftPM package
  resolution for the local LiteRT-LM package; no `.app` was produced. The escalated retry was
  stopped after the package graph made no progress.
- iOS input smoke: BLOCKED pending a successful physical-device build/install. Re-test with the
  command above when SwiftPM caches and CoreSimulator/Xcode services are responsive, then repeat
  the name and story-action cases.

The iOS block is environmental and is not evidence that the shared fix fails on iOS.
