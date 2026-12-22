# Inventory 11 — Possession-checked item use

Date: 2026-12-22. Base: `ab7747c`.
User objective: stop the game from accepting items the player does not hold, and from ignoring items the player does hold. English only.
Status: implemented; see [Validation](#validation) for what was and was not run.

## Problem

- Outside the authored routes, `USE_ITEM` always succeeded without checking possession. The false success entered the recap and could create a "Used …" memory.
- The starting kit and weapon were shown to the player but never reached the inventory the engine and the prompt read.
- The current inventory was in the prompt, but no narrative reference could express it, so inventory questions had no confirmed answer.
- Spanish and Portuguese were offered although commands, targets and authored routes only understand English.

## User stories and acceptance

| Story | Acceptance |
| --- | --- |
| I11-1 As a player, I can only use what I carry. | Naming an absent, consumed or unknown item never succeeds. A carried item without an authored effect here reports that nothing happens. None of these enter the recap or memory. No dice are rolled. |
| I11-2 As a player, my starting kit and weapon count as carried. | One derived list covers weapon, kit and acquired items. Existing saves work without migration. |
| I11-3 As a player, I can ask what I carry. | Inventory and "do I have …" questions are answered by the engine from the current list. |
| I11-4 As a player, a carried item I mention is available to the narrator. | A turn without engine effects offers a reference for the mentioned items. |
| I11-5 As a player, the game does not offer a language it cannot play. | The app resolves to English for every saved or system language. Existing translations stay in the code, unused. |

## Decisions and limits

- Authored routes keep priority. The new check only replaces the automatic success.
- Carried items are derived from the stored loadout plus the acquired inventory. Nothing in the starting kit can be consumed yet; when that changes, consumption must be persisted or the item will reappear.
- Item names match by words, not by meaning. "The key" matches a carried brass key; "the silver key" does not.
- Naming an absent item never reveals an item the player has not named in full.
- To offer another language again, its commands, targets and item names must be playable first; then add it to `RELEASED_LANGUAGES`.

## Validation

Run on 2026-12-22:

- `./quality-kotlin verify` and `./quality-kotlin test`: passed. Shared tests: 414 on the Android host and 369 on the iOS Simulator, zero failures.
- `InventoryRulesTest` covers absent, consumed, unknown and ineffective items, short names, inventory questions, authored-route priority, recap and memory exclusion, and the narrator reference.
- `:androidApp:assembleDebug`, `:androidApp:assembleDebugAndroidTest` and `:shared:compileKotlinIosArm64`: passed.

Real model, Android emulator (API 36.1, 4 GB, CPU), one run of 14 cases fixed beforehand in `InventoryNarrationDeviceTest`:

- 14 of 14 valid plans, no engine repair. The seven turns that offered `i0` all selected it; the other seven did not offer it.
- Naming an item the player does not hold ("Could my rope help here?") produced no claim about it.
- Retrieval was fixed per case, so this does not measure semantic recall. One run on an emulator says nothing about phone timings.
- In the app, a system set to Spanish stays in English, the dossier lists carried items after restoring a save, and a full turn mentions the carried cloak.

See [raw answers](../../testing/inventory-2026-12-22/native-narration.json), [dossier](../../testing/inventory-2026-12-22/dossier.png) and [Settings](../../testing/inventory-2026-12-22/settings-english-only.png).
Repeat it with an isolated `-PqaApplicationId`, the narrator model in the QA app's `files/models/`, and `-e inventoryNarrationValidation true`.

Found, not changed here:

- Gemma adds the scene description to every answer (14 of 14). The Narration 10 v2 traces already did (14 of 14), so it predates this work, but it makes turns repetitive.
- Settings has no way back to the menu. On Android the system Back gesture leaves the app.
- Not run on a physical phone or an iPhone.
