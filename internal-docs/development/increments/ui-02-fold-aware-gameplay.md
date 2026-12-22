# UI increment 2 — Fold-aware gameplay

Date: 2026-11-17. Branch: `codex/fold-aware-gameplay-increment-2`, base `69c8532`.
Status: implemented and verified within the stated boundary. Stories were defined before application code.
[Validation, native observations and limits](ui-02-validation.md).

## User stories, scope and acceptance

| ID | Definition | Scope | Cases / acceptance |
| --- | --- | --- | --- |
| UI2-1 | As a player using book posture I want story and controls to avoid a separating/occluding fold. | Android WindowManager feature stream; shared window-coordinate geometry; header/story/composer in one region, character/dice in the other. | Zero-width crease, thick/off-centre hinge, real content origin/system insets; no interactive/gameplay text bounds intersect the excluded fold band; one-pane fallback in the larger region if text scaling or size prevents two usable panes. |
| UI2-2 | As a player using tabletop posture I want to read above the fold and act below it. | Shared horizontal partition; bottom context and bounded scrollable composer. | Horizontal feature, off-centre fold, 200%, IME reducing the lower region or hiding it entirely; never join space across a hinge to satisfy minimum widths/heights; send remains reachable by scrolling in cramped regions. |
| UI2-3 | As a player I want fold/unfold and window changes to preserve my session. | Existing ViewModel/runtime owner, movable narrative/composer and saved input/list state. | Book/tabletop/flat/compact transitions, draft/cursor/reading anchor, no duplicate turn, no extra model mount or generation on posture change; tablet with no fold keeps UI-01 adaptive policy. |
| UI2-4 | As a player I want action selection and details to stay on a usable screen region. | Inline action/tool menus while a fold is reported; game detail tools render inside the reading region rather than window-wide modal sheets. | Open menus/details while folded, close them, change posture with an open tool; all controls stay in safe regions and draft survives; Android Back dismisses the active folded menu/tool before leaving gameplay. |

## Boundary

Gameplay only: the preparation/main menu/Settings and their sheets are not redesigned in this increment. No minimap, new game graph, rules/target resolver changes, model/runtime upgrades, memory changes, download/readiness redesign, queued draft or inference cancellation. UI-01 generation lock remains. No external inference.

Android supplies a semantic optional fold rectangle/orientation to shared UI. Other platforms default to no native fold and retain size adaptation; iOS simulator compilation verifies source compatibility, not iOS posture support. No imaginary device-specific APIs.

Use WindowManager `1.5.1` (stable verified in Android official release notes), lifecycle-aware Activity-owned collection, and existing lifecycle/Compose versions. A thin native mapper admits only separating or fully occluding features. Fold bounds are window pixels, translated using the actual gameplay viewport origin after system bars and IME. Layout policy and placement remain commonMain.

Valid folds span the perpendicular window dimension. Geometry clips to the usable viewport, reserves clearance even for a zero-width crease and uses the larger safe region when two readable panes are impossible. A feature completely outside the usable viewport does not force a split. Cover invalid/edge cases deterministically. One native spanning fold per window is supported; do not claim arbitrary multi-hinge hardware support.

Trade-off: in folded gameplay, secondary tools appear inside the reading region and menus expand within the composer; this prevents popup/modal windows from crossing a hinge without platform-specific dialog positioning. Header and composer must share the same safe primary region. When the IME leaves a very short control area, the composer scrolls; do not shrink typography.

## Verification / commits

1. Commit stories and scope first.
2. Shared geometry unit tests; Android native feature mapping tests; Compose tests for book/tabletop, off-centre/insets/IME, text-scale fallback, menus, state continuity and UI-01 regressions.
3. Build Android app/test APK and shared iOS Simulator arm64; run host tests and tracked Kotlin quality checks.
4. Native foldable emulator smoke: actual WindowInfoTracker events and fold/unfold/book/tabletop where the emulator supports them; tablet emulator with no folding feature. Capture viewport/feature/element bounds and distinguish simulated test fixtures from actual platform observations.
5. Use a dedicated AVD or direct `adb install -r` + instrumentation: default Gradle connected tests uninstall app data. Preserve model/save and test offline after preparation.
6. Commit implementation, any observed corrections and validation evidence as work progresses. Report actual emulator/device limitations; no physical-device certification.

## Primary references

- https://developer.android.com/jetpack/androidx/releases/window
- https://developer.android.com/reference/androidx/window/layout/DisplayFeature
- https://developer.android.com/reference/androidx/window/layout/FoldingFeature
- https://developer.android.com/develop/adaptive-apps/guides/foldables/make-your-app-fold-aware
