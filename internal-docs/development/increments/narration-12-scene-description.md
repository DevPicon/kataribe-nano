# Narration 12 — Scene description on request

Date: 2026-12-22. Base: `837aec4` (Inventory 11, not yet in `main`).
User objective: stop repeating the full scene description in every answer.
Status: implemented; stories and acceptance were recorded before code. See [Validation](#validation).

## Problem

The engine offered the optional scene reference `s0` in every turn, and Gemma selected it in 14 of 14 turns, both in the Narration 10 v2 traces and in the Inventory 11 run. The prompt wording did not change that, so the decision moves to the engine.

## User stories and acceptance

| Story | Acceptance |
| --- | --- |
| N12-1 As a player, an ordinary action or question gets an answer without the scene description. | `s0` is in neither the request, the prompt rules nor the response schema. A plan that names it anyway is rejected as an unknown reference. |
| N12-2 As a player, arriving in a scene can describe it. | A turn with a destination offers `s0`, optional, with the destination's description. |
| N12-3 As a player, looking around describes where I am. | A `CUSTOM` or `INSPECT` request for the whole scene ("Look around", "Where am I?", "Inspect the room", the scene's title) makes `s0` a required reference. Naming one object or target does not. |
| N12-4 As a player, engine results do not change. | Destinations, authored outcomes, dice, granted and consumed items are the same. `i0` still works when `s0` is not offered. |

## Decisions and limits

- On a look request without other engine effects, the description is the answer. If `s0` stayed optional, the only valid plans would add "You have no confirmed answer to that request".
- `INSPECT` still rolls its check. A failed look around says so and still describes the scene: the description is always visible on screen, so it reveals nothing.
- Requests are recognized by their whole text in English, not by meaning. An unrecognized phrasing gets a normal answer without the description.
- The description stays in the prompt's current-scene section as context for the model. Only the reference that would print it is withheld.
- The response schema and plan validator need no new rules: both already work from the references offered in the turn.

## Validation

Run on 2026-12-22:

- `./quality-kotlin verify`, `./quality-kotlin test` and `:shared:iosSimulatorArm64Test`: passed. Shared tests: 419 on the Android host and 374 on the iOS Simulator, zero failures.
- `SceneDescriptionTest` covers ordinary turns, look requests, failed and successful `INSPECT` checks, arrival and the prompt rules.

Real model, temporary Android emulator (4 GB, CPU), one run of `InventoryNarrationDeviceTest`: the 14 Inventory 11 cases plus five for this change.

- 19 of 19 valid plans, no engine repair.
- The 14 earlier cases no longer offer or print the description; before, all 14 printed it. The seven `i0` turns still selected `i0`.
- "Look around" (`CUSTOM` and `INSPECT`) and "Where am I?" print it. "Inspect the obsidian gate" does not. Opening the gate keeps its authored text and adds the Inner Archive description.
- Memory selection changed in two of the 14 cases. "Remember the brass key clue" added a second memory. "Would the key be safe near the sigil floor?" now selects `u0` instead of the relevant warning it selected before.

See [raw answers](../../testing/scene-description-2026-12-22/native-narration.json).

Open points:

- One run per version cannot tell whether the lost sigil-floor warning is caused by this change or by variation between runs. Repeat that case before drawing a conclusion.
- On arrival the authored text and the description overlap ("A ledger rests on the reading desk" twice in other words). The model chose to add `s0`; the authored text was not changed.
- Not run on a physical phone or on an iPhone.
