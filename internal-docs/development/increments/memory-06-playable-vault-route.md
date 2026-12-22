# Memory increment 6: a playable second vault room

**Player story.** I can get the custodian's brass key, use it on the
obsidian gate, and remember what I learned after entering the next
room or reopening the game.

The [vault scenario](../../testing/cross-platform-tuning-notes.md#scenario-manifest-prepared-for-a)
already pairs the brass key with the gate. This increment authors one
deterministic source for the key: a successful Talk to the Whispering
custodian on the brass-key topic. The custodian hands it over, not the
narrator, and does not give duplicates.

Use Item on the named obsidian gate requires the right item and actual
inventory possession. Failure keeps the current scene. Success opens
the gate and enters Inner Archive, one text-only room with an
inspectable ledger. The key is retained. New location and inventory
persist with the existing campaign save; long-term memory stays scoped
to that campaign. System feedback identifies the item, denial, or
arrival independently of generated narration.

Acceptance: use of a missing or wrong key stays in Vault Antechamber;
successful acquisition persists one key; successful opening advances
the current scene and survives reopening; the ledger is actionable and
a previously learned clue remains recallable. No new save format,
reverse travel, broader campaign, model changes, or phone test.

## Validation and next chapter

Android debug and instrumentation APKs compiled; all 464 Android host
tests passed. The route regression uses real action resolution and
temporary save files: failed opening without a key, successful Talk,
key persisted once, wrong-item denial, authorized opening, ledger
inspection after reopening, and a cross-scene clue without changing
campaign scope. Saves made before this increment use the same file
format; players who learned only the clue previously need to ask the
custodian for the actual key. No physical-device test was performed.

The longer-term goal is a role-playing game enjoyable on a long flight
with its model downloaded beforehand and a dependable local save.
A useful intermediate target is a playtested 20–30 minute first
chapter with a few authored rooms, NPCs, meaningful choices and
consequences that survive reopening. This two-room route is a
foundation for that target, not a claim that the chapter or flight-length
experience exists. Keep travel, items and lasting consequences in
deterministic game state; use the model to narrate those outcomes.
