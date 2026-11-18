# Adaptive gameplay presentation

UI-01 and UI-02 keep game rules, save format, narration and runtime ownership unchanged. See the [UI-02 scope](../development/increments/ui-02-fold-aware-gameplay.md).

## Platform boundary

Android's Activity observes `WindowInfoTracker.windowLayoutInfo` with lifecycle-aware Compose collection. The thin Android mapper admits separating folds or full occlusions and supplies `WindowFold` (window-pixel rectangle plus orientation). Empty/non-separating flat information preserves normal size adaptation. One spanning feature is supported; arbitrary multi-hinge arrangements are not.

`App` and the plain app root pass that value to shared gameplay UI. Neither ViewModel nor game persistence knows about postures. Android WindowManager is an Android application dependency, not a common game dependency. No new permissions or network requests are needed for posture observation. Other platforms supply null by default; no iOS fold detection is claimed.

## Shared policy and placement

`GameplayFoldPlan` translates fold bounds using the actual gameplay origin in the app window and the current constrained size after system/IME insets. It reserves 12 dp of clearance on each side of a crease/hinge, including zero-width folds. It never assumes a centred hinge or uses equal pane weights across one.

Vertical: header, reading and composer occupy the first safe region, character/dice the second. Horizontal: header/reading above, supporting information and composer below. Both use bounded scrollable composers. If the regions cannot meet the conservative font-scaled minimum, the larger safe region hosts the single-pane experience. A fold outside the usable viewport does not divide visible space. Pane rendering is clipped and positioned in absolute window geometry, independent of RTL layout direction.

The minimap remains absent until backed by real world/route state. Preparation/main menu/Settings adaptation remains separate from gameplay.

## UI state and secondary tools

A single common Layout keeps reading, supporting content and composer under stable parents across all modes, changing measurement and placement only. Reparenting the focused field when the tabletop IME opened made Android close the keyboard; the native-size IME regression covers this. The parameterized content retains input composition/selection; explicit immutable content arguments carry current render state. Do not capture updated render values implicitly in remembered movable-content closures: UI-02 regression tests exposed a menu that changed owner state without refreshing its moved UI. Tests now also check the send lock, editable next draft and incoming narration after moving the composer/list.

List position and input selection remain saveable; the ViewModel owns the draft/game state. Fold changes never call model load, narration or action submission. UI-01's trailing reading room preserves the current anchor even when the expanded window can fit the entire history. Automatic draft queues and process-death draft restoration remain out of scope.

When a fold is reported, menu choices expand within the bounded composer. Detail tools occupy the safe reading viewport; they do not create an independent popup/dialog window over a hinge. Normal handset/tablet windows retain standard menus and sheets. The active menu/tool is screen-owned. A leaf expect/actual Back hook dismisses these inline tools on Android; iOS has no Android system Back action and uses a no-op actual. Existing screen Close controls remain available.

## Verification boundary

Pure geometry, platform mapping and controlled-screen tests cover off-centre/thick/zero-width folds, window origins, font scaling, IME clipping, safe fallback, menus/Back, cursor/draft and current render data. Runtime foldable/tablet observations and their limits are recorded separately in the increment validation report; synthetic geometry is not physical-device certification.

Primary API references: [WindowManager releases](https://developer.android.com/jetpack/androidx/releases/window), [DisplayFeature bounds](https://developer.android.com/reference/androidx/window/layout/DisplayFeature), [FoldingFeature](https://developer.android.com/reference/androidx/window/layout/FoldingFeature).


## UI-03: pending turn and editable draft

The ViewModel reserves a single-flight gate before resolving an action. A transient PreparedStoryTurn freezes character/action/resolution and the prior story/recap; TurnWork expresses narrating, narration-failed, saving or save-failed. The current input/type is a separate editable next draft. Completion merges into current StateFlow state and appends the frozen turn once. No next action is sent automatically.

Narration retry reuses the same resolution. Save retry writes the same completed snapshot without narration or another history append. Authoritative snapshot save precedes best-effort derived memory extraction. Cancellation propagates; cancelling derived memory cannot leave a durable turn blocked as unsaved. There is no cross-store transaction or process-death recovery protocol.

A monotonic TimeMark lives with the pending work; only the elapsed UI subtree ticks. Navigation and fold/IME remeasurement keep that session state. No native cancellation or inference optimization is introduced. Character replacement is guarded while unsettled; model mutation is guarded except after narration failure for repair.

See [UI-03 stories](../development/increments/ui-03-narration-wait.md) and [validation](../development/increments/ui-03-validation.md).
