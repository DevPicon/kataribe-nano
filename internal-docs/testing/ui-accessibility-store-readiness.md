# UI, accessibility, and store-readiness audit

Task 049 records the current state without treating a debug build as a store release.

## UI test foundation

`UiStateContractTest` covers the smallest stable contracts below the composable layer:

- Story navigation requires both a ready model and a created character.
- Model setup exposes busy, retry, and ready gates.
- Character names are bounded to 40 characters and incomplete dossiers cannot be sealed.
- A generating story state rejects a second submit through `StoryUiState.canSubmitAction`.

These tests use plain state and callbacks, never a real model or network. A device-backed Compose
semantics harness is still required for node labels, focus, keyboard input, and layout assertions;
the current KMP Android library has no configured instrumented/device-test source set in this
checkout. That is a follow-up required before claiming full UI test coverage.

## Accessibility findings

| Severity | Finding | Required action |
|---|---|---|
| S1 | Physical screen-reader traversal and announcements are not yet recorded on Android/iOS. | Run the same model-free flow with TalkBack and VoiceOver; capture focus order and error/progress announcements. |
| S1 | Dynamic text, large-font, and narrow-viewport behavior has no automated screenshot/semantics matrix. | Add a device or screenshot harness before store submission. |
| S2 | The terminal visual language needs a full contrast and minimum-target measurement pass. | Measure enabled/disabled/loading/error states against WCAG/mobile target guidance. |
| S2 | Keyboard/focus behavior is not covered outside the input regression smoke. | Add Compose focus/key tests where the platform harness is available. |
| S3 | Reduced-motion and narration announcement policy is undocumented. | Decide whether progress updates are polite/non-interrupting and document it. |

The Task 040C Android input evidence remains valid for ordered text (`Karmon`); it is not a
substitute for screen-reader or dynamic-layout evidence.

## Store readiness — mandatory blockers vs recommendations

### Mandatory before publication

- Android release signing/upload key and Play App Signing configuration must be supplied and
  verified outside this repository. `bundleRelease` must produce an inspected AAB.
- iOS Team ID, signing certificate/profile, archive/export options, and App Store Connect account
  metadata are not present in the checkout.
- Provide store privacy disclosures and a support/privacy URL. The app requests Android
  `INTERNET` for first-run model download; gameplay inference is local after setup.
- Decide backup policy. Android currently has `android:allowBackup="true"`, so durable snapshots
  may participate in OS backup. Either document that behavior in the privacy disclosure or add an
  explicit backup policy before release.
- Disclose the approximately 2.59 GB Gemma download, storage requirement, verification time, and
  separate Google Gemma Terms of Use.
- Complete physical five-turn validation and the accessibility matrix on supported devices.

### Recommendations / non-blocking polish

- Add a privacy manifest for iOS if required by the final SDK/API inventory.
- Add release analytics/crash policy only if it remains compatible with the no-telemetry promise.
- Add screenshots, localized store copy, tablet/large-screen captures, and a first-run download
  cancellation/retry walkthrough.
- Consider disabling OS backup for model files while retaining an explicit user-facing snapshot
  export/backup story in a future task.

## Evidence commands

```sh
ANDROID_USER_HOME="$PWD/build/android-home" \
  GRADLE_USER_HOME="$PWD/build/gradle-user-home" \
  ./gradlew :androidApp:assembleDebug
./quality-kotlin test
```

The debug build and state contracts pass locally. Release signing, physical accessibility, and
store-account checks remain intentionally unresolved and are not inferred from the debug APK.
