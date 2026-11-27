# Grounded narrative plans — Narration 10

The engine remains the only author of material events. Shared narration now derives mandatory, turn-local atoms from the frozen SceneResolutionResult and optional references from retrieved campaign memories. Gemma proposes only JSON containing a version, a finite tone and an ordered list of these references. It cannot supply an item, destination, effect sentence or new reference.

A common validator requires every engine atom, rejects unknown/duplicate references and extra fields, bounds response size and memory selections, and prevents a scene description from substituting for an answer. The renderer uses canonical engine/lore content and owned EN/ES/PT-BR realizations. Conditional knowledge remains conditional. AuthoredOutcome is presentation metadata assigned by existing engine branches; a schema verifies that it agrees with the actual success, grant, consumption and destination fields. Gameplay predicates and mutations are unchanged.

A malformed response is never displayed as successful model prose. A deterministic engine-only repair preserves all mandatory facts and carries a localized explanation plus NarrativeDiagnostics identifying repair, raw response, reasons and selected references. SDK failures and cancellation still propagate; repairing wording never invokes a resolver, rerolls dice or commits state. NarrationOrchestrator applies this boundary by default, including native Android/iOS callers and all three prompt formats.

Trade-off: Gemma selects tone, order, scene emphasis and relevant remembered facts instead of writing unrestricted consequence prose. This is deliberate after the retained S25 prompt-only calibration failed. Variation must be demonstrated by valid real model plans and useful recalled answers; a permanently repaired/canned narrator is not acceptance. Unknown future authored content uses the engine's own passage until a localized catalog entry is supplied, rather than silently translating it into an existing unrelated outcome.

This increment is not yet certified by mobile evaluation. See [stories and remaining gates](../development/increments/narration-10-fidelity.md) and [retained calibration](../testing/narration-fidelity-2026-11-27/PROGRESS.md).

## Native response constraints

The pinned LiteRT-LM 0.20.0 Android and Swift adapters now accept an optional response schema through the same session lifecycle. Ordinary unconstrained callers retain null as default. The per-turn schema enumerates valid beat arrays with canonical engine effects first, then a choice/order of up to two lore references and the optional scene. An unknown-answer branch cannot coexist with lore. Tone remains a model choice. All enumerated arrays are checked by the independent common validator in tests; the validator remains mandatory for every output and for fake/custom adapters.

A vocabulary-only schema left S25 calibration at 4/6 valid plans. The finite-array schema plus explicit answer-relevance instructions produced 6/6 valid plans without repair on the same calibration cases; these are tuned cases, not heldout evidence. Original outputs and earlier failures remain retained. Native schema support was exercised on Android; Swift app linking passed before the finite-array refinement, and final iOS runtime evidence is still pending.
