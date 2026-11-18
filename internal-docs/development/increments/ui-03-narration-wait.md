# UI increment 3 — Narration wait and independent draft

Date: 2026-11-17. Branch: `codex/narration-wait-increment-3`, base `4263444`.
Status: complete within the recorded scope. Stories and test cases were committed before application code.
See [validation, evidence and remaining limits](ui-03-validation.md).

## Stories and acceptance

| ID | Definition | Scope | Tests / acceptance |
| --- | --- | --- | --- |
| UI3-1 | As a player I want to prepare my next action while waiting without losing text. | Separate frozen submitted turn from the editable draft; action-type selection applies to the draft. | Type/edit/clear/change type during generation; completion/failure/retry retains exactly the latest draft and selection; next action is never sent automatically. |
| UI3-2 | As a player I want to understand which action is being narrated and how long I have waited. | Submitted action/type, truthful local-wait status and monotonic elapsed time; localized EN/ES/PT-BR; timer isolated in a small UI subtree. | Time starts with the attempt, survives screen re-entry/rotation/posture via existing ViewModel ownership, stops on failure/completion; no fabricated ETA/progress percentages or claims of native cancellation. |
| UI3-3 | As a player I want retry to keep the original action and dice outcome. | Resolve once, retain immutable resolution/character/recap/history while awaiting narration, explicit retry of that same prepared turn. | Rapid double send/retry: one resolver/native call; repeated narrator errors do not roll again or append history; edits to the next draft never alter the pending action. |
| UI3-4 | As a player I want a completed turn saved once even if saving needs retry. | Distinguish narration failure from snapshot failure. Commit UI history once; retry the same completed snapshot without rerolling or regenerating. | Snapshot fails before/after a write; retry does not append a second turn or invoke narrator/dice again; save success unlocks manual next send; derived memory extraction runs once after durable snapshot success. |
| UI3-5 | As a player I want reading/details and navigation to remain usable while waiting. | Preserve UI-01/02 layout and editing focus; keep the pending result visible; prevent character replacement and unsafe model mutations during active work. | Phone/IME/200%/fold changes retain draft and busy/error state; reading/details remain available. Main menu explains pending work, blocks character replacement until settled, and permits model repair after narration failure. |

## State and implementation boundary

Use shared immutable prepared-turn data and explicit narration/saving/failure phases. The engine still owns dice/outcomes; the model narrates. A ViewModel-owned single-flight gate must reserve the request before resolution. StateFlow updates merge with the current draft rather than assigning an old whole-screen snapshot. CancellationException is propagated; unrelated exceptions become explicit retryable phases.

Snapshot retry writes the same immutable completed snapshot; it never invokes narration or dice. Save the authoritative snapshot before best-effort derived memory extraction. This improves failure ordering without introducing a cross-store transaction; derived memory can still be missing after a crash or write failure.

One pending turn, one editable next draft, manual send only. While a turn is unsettled, character replacement is blocked visibly; model actions are blocked while narrating/saving and while completed state needs saving. After narrator failure, model preparation remains available for repair before retry.

The prepared turn, draft and timing are session state in the existing ViewModel. They survive configuration/posture changes and screen re-entry, not process death or a device reboot. No snapshot schema migration, durable draft queue or checkpoint/recovery format is introduced. The UI must not claim an in-memory pending action is durably saved. Process-death recovery remains a separate increment.

Out of scope: inference speed/model/runtime/prompt upgrades, cloud inference, native cancellation, automatic next-action execution, minimap/world graph, target resolver/game rules, full preparation/Settings redesign, closure of Task 051.

## Verification and delivery

- Shared state transition tests: frozen action/outcome, append once, draft merge, error retention and elapsed formatting.
- ViewModel tests with controlled suspended narrator, counting dice/extraction/store and injected monotonic time: double send, repeated retry, failed snapshot and post-write failure, cancellation, screen re-entry, guarded mutations and no autosubmit.
- Compose tests for editable draft during waiting, frozen action/type, timer/re-entry, retry/error controls, busy menu explanation, focus/layout regressions. Controlled viewports remain separate from the real-IME test.
- Build Android app/test APK and shared iOS Simulator arm64; run host tests and tracked Kotlin format/Detekt checks.
- Real offline Android smoke with the current local model: edit the next draft while generation runs, change posture/re-enter, verify draft survives and one turn is saved. Controlled failures test retry separately; do not fake production failures or narration for the real-model evidence.
- Commit scope first, then implementation/corrections and validation evidence as each becomes reviewable.
