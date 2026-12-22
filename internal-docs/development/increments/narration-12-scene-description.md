# Narration 12 — Scene description on request

Date: 2026-12-22. Base: `e781b75`.
User objective: stop repeating the full scene description in every answer.
Status: implemented; stories and acceptance were recorded before code. See [Validation](#validation).

## Problem

The engine offered the optional scene reference `s0` in every turn, and Gemma selected it in 14 of 14 turns, both in the Narration 10 v2 traces and in the Inventory 11 run. The prompt wording did not change that, so the engine now decides when the description is shown.

## User stories and acceptance

| Story | Acceptance |
| --- | --- |
| N12-1 As a player, an ordinary action or question gets an answer without the scene description. | The engine leaves `s0` out of the answer even when the model selects it. The rest of the plan is delivered unchanged. (Changed after measuring; see [Why `s0` is still offered](#why-s0-is-still-offered).) |
| N12-2 As a player, arriving in a scene can describe it. | A turn with a destination offers `s0`, optional, with the destination's description. |
| N12-3 As a player, looking around describes where I am. | A `CUSTOM` or `INSPECT` request for the whole scene ("Look around", "Where am I?", "Inspect the room", the scene's title) makes `s0` a required reference. Naming one object or target does not. |
| N12-4 As a player, engine results do not change. | Destinations, authored outcomes, dice, granted and consumed items are the same. `i0` still works when `s0` is not shown, and the model selects the same memories as before. |

## Decisions and limits

- On a look request without other engine effects, the description is the answer. If `s0` stayed optional, the only valid plans would add "You have no confirmed answer to that request".
- `INSPECT` still rolls its check. A failed look around says so and still describes the scene: the description is always visible on screen, so it reveals nothing.
- Requests are recognized by their whole text in English, not by meaning. An unrecognized phrasing gets a normal answer without the description.
- The response schema and plan validator need no new rules. The validator never accepts `s0` as the only answer, so leaving it out cannot produce an empty answer.
- Diagnostics list the references that were shown. The raw response keeps what the model selected.

## Why `s0` is still offered

The first version of this change withheld `s0` from the model in ordinary turns. With the same retrieval and the real model, "Would the key be safe near the sigil floor?" selected the relevant memory in 10 of 10 runs on `main` and in 0 of 10 with `s0` withheld. References never varied between repeats of the same prompt, so this was the change and not chance.

Three corrections were compared on 19 questions; 18 had an expected answer fixed before measuring:

| Version | Relevant memory selected | "No confirmed answer" when nothing applies | Total |
| --- | --- | --- | --- |
| `main` | 12 of 12 | 3 of 6 | 15 of 18 |
| `s0` withheld | 11 of 12 | 2 of 6 | 13 of 18 |
| `s0` withheld and `i0` last (schema, wording, or both) | 12 of 12 | 0 of 6 | 12 of 18 |

The corrections only made the model select any memory it was offered. So the prompt of `main` stays, and the engine leaves the description out when it is not wanted. For all 19 questions the prompt and the schema are byte-identical to `main`. The cost is one reference the model may spend tokens on without effect.

See [counts per question](../../testing/scene-description-2026-12-22/memory-selection.json).

## Validation

Run on 2026-12-22:

- `./quality-kotlin verify`, `./quality-kotlin test` and `:shared:iosSimulatorArm64Test`: passed. Shared tests: 419 on the Android host and 374 on the iOS Simulator, zero failures.
- `SceneDescriptionTest` covers ordinary turns, look requests, failed and successful `INSPECT` checks, arrival, and that a selected `s0` is left out without changing the rest of the answer.

Real model, temporary Android emulator (4 GB, CPU), one run of the final version with `InventoryNarrationDeviceTest`: the 14 Inventory 11 cases plus five for this change.

- 19 of 19 valid plans, no engine repair.
- The 14 earlier cases select the same references as in Inventory 11, and none prints the description; before, all 14 did.
- "Look around" (`CUSTOM` and `INSPECT`) and "Where am I?" print it. "Inspect the obsidian gate" does not. Opening the gate keeps its authored text and adds the Inner Archive description.

See [raw answers](../../testing/scene-description-2026-12-22/native-narration.json).

Open points:

- The model often selects a memory that does not answer the question (3 of 6 cases on `main`, for example "How old is the custodian?"). This predates the change. Those cases fixed the retrieved memory by hand; how often real retrieval offers an unrelated one was not measured.
- On arrival the authored text and the description overlap: both mention the ledger on the reading desk. The authored text was not changed.
- Not run on a physical phone or on an iPhone.
