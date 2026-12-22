# Narration 10 — Engine-grounded narration

Date: 2026-11-27 (America/Santiago). Base: 5852936.
User objective: improve memory and make Gemma respect engine outcomes without invented consequences; work incrementally with progressive commits.
Status: delivered within the validated MVP scope on 2026-11-27. Stories preceded application-code changes. See [delivery and limits](narration-10-validation.md).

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

## Evidence-driven memory correction

Calibration v1 on the S25 showed active runes during recollection, use of an unheld key and omission of an authorized grant. Prompting alone has not met N10-3. Held-out cases have not been run or tuned against yet.

Review also found that the extractor maps a successful attack check to “Defeated …” although the engine only resolves a Strength check (no defeat/HP/death state). N10-4 therefore includes correcting new combat facts and transactionally migrating only the exact historical producer shape, retaining backup payloads, scope/IDs and an idempotent receipt; invalidate/rebuild their vectors. A failed migration must roll back, and backup facts must not enter retrieval or survive logical deletion. Player raw requests must not be promoted to executed recap events when no engine event exists. Keep authoritative travel/choices and ordinary recorded checks.

## Output-boundary decision after calibration

Continue the full objective; prompt-only success is explicitly disproven. Implement a shared closed-world narrative-plan boundary: the engine supplies mandatory outcome atoms (including grants, consumption and destinations); Gemma selects presentation/order and relevant supplied lore using turn-local references. The final renderer accepts only validated references and authored/canonical realizations. Model-authored arbitrary effect prose must not be displayed as a resolved event. Unknown/foreign references, malformed plans and missing mandatory events need observable rejection/controlled repair using the same frozen resolution. Never reroll or rerun a game mutation to repair wording.

Preserve genuine progress, a useful answer to learned-fact questions, three supported languages and meaningful variation; an always-canned narrator or a filter that rejects all outcomes is not acceptance. Material facts are constrained by construction; stylistic choice remains the model's role. This intentionally trades unrestricted prose for verifiable consequences under the current small on-device model. Document that trade-off and measure valid-plan rate, required-event delivery and recall usefulness as well as forbidden effects. Do not describe the raw model as universally truthful or silently treat a repair as valid model output.

Retain the frozen v1 cases and failing calibration. Validate the boundary with malformed/adversarial plans, every current engine effect combination, legitimate routes/choices and the still-held-out native cases. Generated prose and player requests must remain absent from canonical memory facts/recap. Keep platform adapters thin and put policy/validation/rendering in commonMain. No cloud judge, new game rules or production-readiness claim is authorized by this design.

## Native constrained planning follow-up

N10-6: As a player, receive a usable grounded variation without frequent syntax repairs. Pass a turn-local JSON schema through the existing narrator/session boundary on Android and iOS using pinned LiteRT-LM 0.20.0 response-format support. Scope: syntax, version, tone and permitted reference vocabulary; mandatory effects, duplicate references, lore count and answer consistency remain common validation responsibilities. Test schema derivation, runtime forwarding and unchanged unconstrained callers; run native calibration before fresh heldout evaluation. SDK failure must remain visible and must never bypass common validation. No SDK upgrade or new dependency.

Native schema refinement: enumerate the finite valid beat arrays with engine effects as a fixed prefix and up to two lore references plus the optional scene. This constrains omissions/conflicting unknown answers without relaxing the common validator. The model retains tone, lore selection and optional beat order; required mechanical effects use canonical ordering. Test every generated combination against the independent common validator and verify real SDK support before accepting the implementation.
