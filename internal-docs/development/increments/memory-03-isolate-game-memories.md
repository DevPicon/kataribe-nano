# Memory increment 3: isolate the single save slot's game memories

Start Game opens the current campaign; it does not create a new save.
Successfully sealing a character already replaces the one save slot and
resets the story. That new campaign must not reuse the previous game's
lore or recap.

Allocate a new memory scope with the saved replacement character.
Filter retrieval by that scope before ranking, and namespace new
write IDs. A legacy snapshot and vector entries with no scope share the
legacy scope on resume. Leave older vector data intact when replacing
the slot. Do not introduce a save selector or delete earlier records.

Acceptance cases: resume the legacy save and recall its original facts;
seal a new character and never retrieve those facts or recap; reopen
the replacement and still only retrieve facts learned in that campaign;
leave legacy records intact even if a new campaign learns the same
authored fact.

## Validation and boundaries

Android debug build and 460 host tests passed. The regression uses
temporary snapshot and vector files; it removes the new field to
simulate pre-change v1 data. It verifies legacy resume, a failed new-game
save preserving the active disk slot, successful replacement before and
after restart, and independent learning of the same fact in the new
scope. The prior vector record remains intact.

Old unscoped data cannot be retroactively attributed to individual
pre-change games. It remains visible to the resumed legacy save only.
Only the latest snapshot is selectable; earlier memory records remain
in the existing vector file with no cleanup in this increment. No device
or live narrator test was run.
