# Memory increment 1: an authored dialogue fact

After a successful Talk check with the Whispering custodian in Vault
Antechamber, the game reveals and remembers one authored fact: the
sigil floor's runes flare when touched. The fact goes into the current
narration prompt and uses the existing persistent memory pipeline for
later recall. Use a stable, scene- and NPC-specific fact ID so repeated
conversations do not duplicate it.

Acceptance cases:

- Before the conversation, after a failed Talk, or when a different
  scene or NPC resolves the Talk, no warning is learned.
- A successful Talk provides the warning independently of model prose.
- Reopening the game preserves the warning and a later turn about
  “floor runes” retrieves it into the prompt. Unrelated terms do not
  retrieve it in the regression fixture.

Out of scope: extracting facts from generated prose, universal aliases,
campaign isolation, vector format changes, additional models, SQLite,
and physical-device validation.

## Validation

- Android debug build and all 458 Android host tests passed, including the
  scene/NPC scope check and a reopen test using fresh stores backed by
  temporary JSON files and the same retrieval pipeline as the app.
- The Kotlin quality hook passed after realigning 182 existing ktlint
  suppression coordinates. Raw lint output matches the parent revision by
  file, rule, message and column (1,803 findings, no additions).
- No physical device, native iOS build, or live narrator test was run.
