# Narration 10 — Engine-grounded narration

Date: 2026-11-27 (America/Santiago). Base: 5852936.
User objective: improve memory and make Gemma respect engine outcomes without invented consequences; work incrementally with progressive commits.
Status: active. Stories precede application-code changes.

## User stories and acceptance

| Story | Definition and scope | Acceptance cases |
| --- | --- | --- |
| N10-1 | As a player, receive narration limited to the result the engine actually authorized. | Explicit shared authority contract covers no-op/read-only turns, successful/failed checks, dialogue facts, item grants/consumption and scene transitions. Null effects are explicit prohibitions, not missing information. All prompt formats carry the same authority. Successful checks cannot silently authorize deaths, treasure, traps, paths or travel. |
| N10-2 | As a player, recall learned lore without the narrator executing its conditional consequences. | Brass-key questions must not open the gate; recalling the floor warning must not touch/trigger it. Retrieved lore, player text and recap are context, never new engine commands. Frozen EN/ES/PT-BR cases include prompt injection and unrelated retrieved facts. Genuine engine-authorized gate/route/choice outcomes must still be narrated. |
| N10-3 | As a player, avoid seeing a contradictory generated result accepted as authoritative. | Evaluate raw native outputs. If prompting alone remains insufficient, add a shared output boundary with explicit diagnostics/repair or rejection; do not claim regex checks establish general semantic truth. Any retry reuses the frozen resolution, never rerolls or duplicates inventory/history. Preserve failure/cancellation handling. |
| N10-4 | As a returning player, keep memory and saved mechanics independent from generated prose. | Contradictory/fabricated model text cannot create memory facts, grant items, move scenes or contaminate recap. Regression tests verify accepted and rejected narration through the orchestrator/ViewModel/memory seam. Existing source facts and profile/migration behavior remain compatible. |
| N10-5 | As a maintainer, assess fidelity using evidence rather than prompt inspection. | Preserve prior failing native traces. Freeze representative authored-game cases before evaluation, include both forbidden effects and legitimate changes, retain raw prompts/responses and delivered results, manually audit semantic assertions beyond automated checks. Android/iOS builds, relevant regressions and quality gates pass. Physical/simulator evidence remains distinct; no physical iOS claim without a device. |

## Increment sequence

1. Record scope/acceptance and the observed contradictions.
2. Remove conflicting prompt directives and derive a compact engine-authority envelope in commonMain; test all formats and engine effect combinations.
3. Run actual Gemma against representative game/memory scenarios; use failures to determine the output enforcement needed. Keep calibration and held-out evaluation separate.
4. Implement/verify the shared output boundary as needed, test state/memory independence and real native behavior, then commit validation and remaining limits.

## Root cause and design constraints

Memory 09 native runs retrieved correct facts, yet Gemma narrated opening the gate and revealing a passage during a recall question. Existing output rules simultaneously prohibit inventing consequences and require every successful action to reveal/change/escalate/progress the world. NarrativeIntentBuilder may add further action-type-specific pressure. The current prompt also omits explicit negative effects (no destination, no grant, no consumption), leaving an ambiguous success boolean.

Keep Gemma as the local storyteller, and preserve legitimate engine-authorized progress. Do not replace the requested behavior with an always-canned narrator or block every successful action. A prompt change is not a proof of semantic fidelity. Validate complete delivered turns and retain any model failures honestly.

No cloud judge, new gameplay rules/routes, whole-app modular rewrite or Task 051 closure. Native inference cannot be forcibly cancelled by this increment. Existing model assets and SQLite profiles remain pinned. Changes to context ordering/size must remain within the real runtime's 6000-character prompt limit on the tested supported cases.
