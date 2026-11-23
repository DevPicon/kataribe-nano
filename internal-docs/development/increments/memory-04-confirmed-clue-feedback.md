# Memory increment 4: show the confirmed clue to the player

**Player story.** When the game teaches me a clue or I directly ask
about a known clue, I can see the game-confirmed fact even when the
local narrator omits it or invents a different detail.

The existing story log displays one system-confirmed clue before that
turn's generated narration and anchors the reading area there. The
text comes from the authored fact catalog, not narrator prose or
unverified retrieval text. A recalled clue requires a direct supported
request, an exact known fact ID with authored provenance, and the
active campaign scope. An unlearned fact, a different scope, a
compound topic or an incidental mention does not show a clue.
Repeated acquisition and consecutive repeats are not added to the log.

This increment does not alter the game state transitions, candidate
scoring, model, or save format. It is not unrestricted natural-language
recall. The generated prose can still contradict a clue; the system
entry is the game's authoritative record.

## Validation and limits

- Android debug and instrumentation APKs build; all 462 host tests
  passed. The integration test exercises a narrator contradicting the
  clue and confirms the story anchors the authored message on acquisition
  and after reopening. Separate guards reject mismatched in-store facts.
- A Compose UI test compiles to verify the clue gets the first visible
  position even before long narration. It was not run on a device.
- The [physical QA evidence](../../testing/android-memory-qa-2026-11-22.md)
  is from before this change. No new physical run was performed.
- Translated recall, an independent clue journal, broader retrieval
  precision and recovery when narration never completes remain out of
  scope.
