# Memory increment 5: verify a clue across scenes

**Player story.** After learning a clue in one location, I can recall
it in another location in the same game without being shown a clue
from a previous game or an unlearned clue.

Vault Antechamber is the only scene reachable in the current app.
Start Game resumes the save, and successful character creation resets
the save to Vault Antechamber. The action resolver does not produce
scene transitions. Scene and campaign scope are persisted already.

This host regression learns the brass-key clue by playing the real
Vault dialogue, then explicitly saves Ashwood Crossing as the current
scene of the same campaign. Ashwood Crossing is an existing memory
fixture in `MemoryStorageIntegrationTest`, not a new playable
location. Reopening the file exercises normal scene restoration,
retrieval and confirmed-clue delivery. Competing local and
foreign-campaign records test relevance and scope. No production
scene, navigation, ranking or model behavior changes here.

Smallest playable follow-up: agree on a second authored location and
one explicit travel action from Vault Antechamber, with a deterministic
destination rather than an LLM-generated transition. Save the new
scene in the same campaign, resume there, and run the same positive
and negative clue checks through the real route. This test does not
cover that route or establish product-wide precision.

## Results

Android debug build and 463 host tests passed. The recalled system clue
was exact, the model substitute omitted it, and the active scene and
campaign were restored from disk. Requesting the unlearned floor
warning produced no system clue. The exact-query foreign candidate
was absent from the results and the prompt.

The generic Ashwood notice had overlapping words and ranked first;
the canonical vault fact ranked second and still appeared in the
prompt and as the confirmed clue. The regression keeps both local
candidates to exercise this case without locking in their current
order. This single fixture does not establish ranking quality.
