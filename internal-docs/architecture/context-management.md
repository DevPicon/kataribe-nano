# Context Management Strategy

## Purpose

This document defines the context management strategy for Kataribe Nano.

It is the authoritative source for how prompt context is assembled, bounded,
and maintained across an RPG session without passing full story transcripts into
the local LLM.

This document was established in Task 025.

**Current implementation note (2026-08-10):** The prompt remains bounded by the same 6,000-char
`MAX_PROMPT_CHARS` guard, while campaign snapshots and vector memories are now file-backed in the
production ViewModel. Historical sections below retain their original task context; when they
describe process-scoped storage or fake embeddings, treat them as superseded design history.

---

## Why Context Management Matters Here

### The on-device constraint

Kataribe Nano runs inference locally on Gemma 4 E2B — a 2-billion-parameter
model. The default context window is 4096 tokens (input + output combined). On
a mobile device with no cloud backend, every token has a direct cost:

- **Latency cost**: larger prompts take longer to process on CPU-only inference
  (~15–60 seconds per narration already observed on Android hardware).
- **Memory cost**: the KV cache for the active context sits in RAM, which is
  limited and shared with the OS and other processes.
- **Quality cost**: small on-device models degrade under long, noisy, or
  repetitive input. A well-curated short prompt consistently outperforms a
  bloated long one for models in the 1–7B range.

### Why "just send everything" fails

A naive approach would accumulate every narration output, every dice roll, and
every player action into an ever-growing transcript and append it to each new
prompt. This pattern fails for Kataribe Nano because:

1. **Token exhaustion**: A 30-action session generates thousands of tokens of
   transcript. Once the transcript exceeds the context window, the model starts
   losing early context, making it unable to reason about facts it saw earlier.

2. **Prompt drift**: Each new narration is influenced by old narration text. Old
   narrations may contain model-invented details (hallucinations), creative
   liberties, or contradictions that compound over time. Sending old narrations
   as "context" trains the model on its own errors.

3. **Repetition and stagnation**: Narration models given long transcripts tend
   to begin echoing their own previous outputs, producing repetitive phrasing
   and storytelling that feels stale.

4. **Token waste on low-signal content**: Most transcript lines are low-signal
   ("You swing your sword. The guard staggers."). Only a small fraction carry
   facts the narrator actually needs for the next scene.

5. **Latency increase**: Every extra token in the prompt adds inference time.
   On a mobile CPU this is non-trivial — a prompt twice as long takes noticeably
   longer to process, degrading the player experience.

6. **Hallucination amplification**: When old narration text is treated as
   authoritative, the model can anchor on invented details from previous outputs
   and propagate them, producing increasingly divergent fiction.

The conclusion is architectural: the system must curate what reaches the prompt,
not accumulate it.

---

## Bounded Context Philosophy

Kataribe Nano does **not** send the full story transcript to the model.

Instead, narration uses **bounded context**: a small, intentionally curated set
of facts assembled fresh for each narration call.

The core rule:

> **Prompt context must remain intentionally small and curated. Each narration
> call assembles only what is needed for that turn, from authoritative sources,
> not from prior model outputs.**

The prompt is not a transcript viewer. It is a briefing document.

### The seven context sections

Every narration prompt is assembled from these sections, in order:

**A. System Rules**
The stable instruction layer. What the model is, what it does, what it must
not do. Fixed across all turns. Does not change based on story state.

**B. Character State**
Who the player character is right now. Class, stats, loadout. Derived from
the shared character model, not from narration text. Always current.

**C. Current Scene**
The active scene: title, description, relevant targets or adversaries.
Authoritative from the game engine. Not narration-generated.

**D. Short Recap**
A summarized account of 3–5 recent meaningful events. Written by the recap
system (not the narrator), updated at session boundaries and key moments.
Short-term narrative continuity.

**E. Retrieved Lore**
0–5 long-term memories surfaced by the retrieval engine for this turn.
Relevance-ordered. Each entry summarizes a past fact (a named NPC, a promise
made, a discovered location). Comes from the vector store, not the transcript.

**F. Player Action**
The player's declared action this turn: structured action type and raw input
text. Raw input must be preserved verbatim. This is always the most recent
authoritative statement from the player.

**G. Resolution Result**
The engine's deterministic outcome for this action: roll total, difficulty
class, success or failure. The model narrates this result — it does not
override or re-decide it.

**H. Output Format Rules**
Instructions for how the model should respond: length, tone, what to avoid,
what to include. Placed last so it is the most recent instruction in context.

---

## Context Budget

The assembled prompt should target **≤2048 tokens** for the input, leaving
the remainder of the 4096-token window for the model's output.

At current prompt density, narration responses should use 100–350 tokens.
This leaves comfortable room for future prompt growth without hitting the
context ceiling.

### Section budget guidance (first-pass MVP)

| Section | Token target | Notes |
|---|---|---|
| System rules | 100–150 | Fixed per session; rarely changes |
| Character state | 80–180 | Name, class, 6 stats, key loadout items |
| Current scene | 100–200 | Title + description + relevant targets |
| Short recap | 150–350 | 3–5 events, summarized prose |
| Retrieved lore | 0–300 | 0–5 entries, ~60 tokens each max |
| Player action | 30–100 | Type label + raw input |
| Resolution result | 60–120 | Roll total, DC, success/failure |
| Output format rules | 40–80 | Response length and tone guidance |
| **Total target** | **560–1480** | Well within 2048 ceiling |

These are guidance ranges, not hard per-section limits. The binding constraint
is the total assembled prompt size. Individual sections can grow slightly if the
total stays within budget.

### What must never appear in the prompt

- Full story transcript or narration history
- Previous narration text as "context"
- Every dice roll from the session
- Every failed action attempt
- Redundant or duplicated facts
- Raw system or debug log output
- UI state or model readiness messages
- Temporary or transient interaction details that carry no narrative weight

### Justification

The character state section uses live engine data, not transcript-derived
character history, because the engine is authoritative. A narrator does not need
to read 20 past narrations to know the character's current STR score — it is
always provided directly.

The short recap replaces full transcript because 3–5 summarized events give the
model enough narrative continuity without requiring it to process thousands of
tokens of prior output. The model does not benefit from reading its own prior
outputs in full.

Retrieved lore replaces encyclopedia-style world-dumps because only facts
relevant to the current turn should be present. A named NPC from 4 hours ago
does not need to appear in every prompt — only in prompts where it is relevant.

The player action and resolution result are always present because they are the
subject of the current narration. Omitting them would leave the model without
the most important inputs.

---

## Recap Strategy

### What recap is

Recap is **short-term narrative continuity**. It answers: "what has recently
happened that the narrator needs to know?"

Recap is written by the system, not by the model. It is not model output
accumulated into context.

### What counts as recap-worthy

An event should enter the recap if it:

- Represents a meaningful success or failure (not a trivial swing that missed)
- Introduces a named character, faction, or significant object
- Changes the state of a quest, goal, or relationship
- Reveals a discovery: a new location, secret, lore, or hidden mechanic
- Leaves an unresolved consequence that will matter in future turns
- Marks a major transition: entering a new area, starting a fight, finishing
  a negotiation

**Examples of recap-worthy events:**

- "The player defeated the bandit leader after a close fight (two rounds, near
  KO)."
- "Lyra the herbalist revealed the ruins are haunted by the cult's first
  victims."
- "The party accepted the mayor's quest: recover the stolen seal before dawn."
- "The player's lockpick attempt failed — the vault is still sealed."
- "The player found the underground passage behind the eastern wall."

**Examples of events that should NOT enter recap:**

- "The player attacked the training dummy." (trivial, no consequence)
- "The player inspected the empty barrel." (no discovery)
- "The player said 'I look around.'" (ambient, low-signal)
- "The player rolled a 7, failed, rolled again." (repeated failure with no
  narrative outcome)
- "The player returned to the main menu." (UI/system event)

### Recap Admission Filtering (Task 027)

Not every completed turn produces a recap entry. A deterministic admission
filter (`RecapAdmissionFilter`) decides whether a resolved turn's outcome is
meaningful enough to enter the recap buffer.

**Default exclusion list:**

The following action types are excluded from recap by default because they
represent low-signal ambient exploration that adds no narrative weight:

- `INSPECT` — trivial look-around and examination attempts

(LOOK, WAIT, MOVE, OPEN_INVENTORY are not present in the current MVP
`ActionType` enum but would be excluded if added.)

**Always-admitted action types:**

- `ATTACK` — combat actions, always meaningful
- `TALK` — NPC interaction, always meaningful
- `CAST_SPELL` — magic actions, always meaningful
- `USE_ITEM` — item interaction, always meaningful
- `SNEAK` — stealth actions, always meaningful
- `CUSTOM` — freeform player actions, always meaningful

**Meaningful-outcome override for excluded types:**

An excluded action can still enter recap if its resolution indicates a
meaningful outcome:

- Success with DC ≥ 14 (`MEANINGFUL_DC_THRESHOLD`) — a genuinely difficult
  check was overcome, implying a non-trivial discovery.
- Success on a named target — the player interacted with a specific, noteworthy
  entity.
- Failures of excluded types are never admitted — "found nothing" is not recap.

**Rationale:**

This filter prevents transcript-lite accumulation. Without it, the recap buffer
fills up with low-signal ambient turns (inspect wall, inspect floor, look
around, wait) that displace genuinely meaningful events and reduce narrative
continuity quality. Task 026A documented this gap; Task 027 closes it.

No NLP, no embeddings, no model inference. All rules are deterministic.

### When recap is updated

Recap entries are added after each completed turn that passes the admission
filter (see "Recap Admission Filtering" above). Not every completed turn
creates an entry.

The current turn's player action and resolution result are always included
directly in prompt sections F and G — they do not need to be recapped.

### Deterministic Recap Compression (Task 027)

When recap entries are rendered for the prompt, they are compressed into a
single natural-language sentence using a lightweight template — no LLM, no
summarization inference, no second prompt.

**Compression format:**

- 0 entries → `""` (recap section omitted from prompt)
- 1 entry  → `"Event."`
- 2 entries → `"Event and event."`
- 3+ entries → `"Event, event, and event."` (Oxford comma)

Example output from 3 entries:
```
Attacked the custodian, spoke with an NPC, and cast a spell.
```

**Compression goals:**
- Concise (target 80–180 tokens for the full recap section)
- Readable (natural sentence flow)
- Deterministic (same entries always produce the same output)
- Stable wording (no stochastic variation)

The per-entry summary format is also deterministic, generated by
`buildTurnSummary()` in `StoryUiState`:
- `ATTACK` success → "Attacked [target or 'the adversary']"
- `ATTACK` failure → "Failed to defeat [target or 'the adversary']"
- `TALK` → "Spoke with [target or 'an NPC']"
- `INSPECT` (admitted) → "Examined [target or 'the area']"
- `USE_ITEM` success → "Used [target or 'an item']"
- `CAST_SPELL` success → "Cast a spell"
- `SNEAK` success → "Moved stealthily"
- `CUSTOM` → first 50 characters of raw player input

### Chronological Rendering (Task 027)

Storage order and rendering order are intentionally different in `RecapState`:

- **Storage order** (in `RecapState.entries`): importance descending, then
  creation turn descending for ties. This ordering maximises retention value
  when the list is trimmed — the most important events survive eviction.

- **Rendering order** (in `toRecapString()`): chronological by
  `RecapEntry.createdAtTurn` ascending (nulls sorted last). This produces
  natural narrative flow in the prompt:
  > "You met Seraphine, recovered the Moon Sigil, and escaped the crypt."
  
  NOT:
  > "Recovered Moon Sigil. Escaped crypt. Met Seraphine."

The prompt always receives recap in chronological order, regardless of which
entries were evicted from the bounded list by importance sorting.

**Why no second LLM call:**
A second model inference call for recap summarization would:
- Double latency for every turn (already 15–60 seconds per narration)
- Introduce non-determinism (model-generated summaries are not stable)
- Risk hallucination in the context layer (the recap layer must be authoritative)
- Require the model to be loaded before recap updates (blocks save/restore)

Deterministic templates produce stable, predictable output at zero latency cost.

### Recap ≠ memory

Recap serves short-term continuity. It ages out.

An event that was recap-worthy in the last 3 turns should eventually be
compressed or dropped as newer events become more relevant. Recap should not
grow without bound.

Events that should persist beyond recap (because they carry long-term narrative
weight) should be extracted into named memory entries in the vector store. This
is the job of the future memory extraction system (Task 029).

---

## Recap Schema Contract

Recap is stored as a structured list, not as a raw transcript or unstructured
prose blob.

### RecapState

| Field | Type | Description |
|---|---|---|
| `entries` | `List<RecapEntry>` | Ordered list of summarized events, newest last. Capped at `maxEntries`. |
| `maxEntries` | `Int` | Hard cap on entry count. Default: 5. |
| `currentSceneId` | `String?` | Scene ID active when recap was last updated. |
| `lastUpdatedTurn` | `Int?` | Turn number of the most recent recap update. |
| `lastUpdatedSceneId` | `String?` | Scene ID of the most recent recap update. |

### RecapEntry

| Field | Type | Description |
|---|---|---|
| `id` | `String` | Stable identifier for this entry (UUID or slug). |
| `summary` | `String` | Summarized factual event in plain prose. |
| `importance` | `Float` | In `[0.0, 1.0]`. Governs retention and promotion priority. |
| `sourceSceneId` | `String?` | Scene ID where the event occurred. |
| `sourceTurn` | `Int?` | Turn number where the event occurred. |
| `tags` | `List<String>` | Optional classification tags (e.g. `"npc"`, `"quest"`, `"location"`). |
| `createdAtTurn` | `Int?` | Turn when this entry was first added to recap. |
| `shouldPromoteToMemory` | `Boolean` | When true: entry is a candidate for lore extraction at the next checkpoint. |

### Contract rules

- Recap is not a single unstructured blob.
- Recap is not raw transcript.
- Recap is not prior narration output.
- Recap entries are summarized factual events written by the game system, not
  by the narrator.
- Max 5 entries enforced via `RecapState.maxEntries`.
- `RecapEntry.importance` uses the same `[0.0, 1.0]` scale as `MemoryEntry`.

### Task 026 note

Task 026 (recap persistence) must persist `RecapState` as part of `GameSnapshot`
or `GameProgress`. Task 026 must not invent a different schema shape. The exact
Kotlin class names and field types are implementation decisions for Task 026, but
the logical structure defined here is the contract.

### Task 026A: Recap admission limitation

Task 026 creates a `RecapEntry` for **every completed turn**, regardless of
narrative significance. Importance is assigned heuristically: `0.5f` for a
successful action, `0.4f` for a failure. There is no meaningfulness filter —
low-significance turns ("I wait and listen.") produce the same entry rate as
high-significance turns.

This is a known limitation of the MVP implementation. Task 027 must address it
by introducing a recap admission filter before entries are written, so that only
turns with meaningful narrative consequences generate recap entries.

Until Task 027 ships, the recap will accumulate at a rate of one entry per
completed turn, bounded by `RecapState.maxEntries = 5`. High-volume turn
sequences will displace earlier (possibly more significant) entries if importance
scores are equal.

### Task 026A: shouldPromoteToMemory limitation

`RecapEntry.shouldPromoteToMemory` is defined in the schema contract but is
**always set to `false`** by Task 026. No promotion logic is implemented yet.

Task 029 (memory extraction) must not rely on `shouldPromoteToMemory` being
pre-computed. Task 029 is responsible for applying the promotion threshold rules
defined in "Recap Age and Promotion Threshold" below, without reading
`shouldPromoteToMemory` as a pre-set signal.

`shouldPromoteToMemory` may be removed or repurposed in a future task once
Task 029 defines its own extraction heuristics.

---

## Recap Age and Promotion Threshold

### When recap entries should be promoted or dropped

Recap entries age out as new events accumulate. The following rules govern when
an entry should be promoted to long-term memory, dropped, or retained.

**Promotion candidates:**

An entry becomes a promotion candidate when:
- It is older than 2 completed scenes, OR
- It is older than 10 player actions from the current turn.

**Promotion condition:**

A promotion candidate is extracted to the vector store as a `MemoryEntry` only
when `importance >= 0.7`. If `importance < 0.7`, the entry may be dropped when
recap needs to make room for newer entries.

**Immediate promotion:**

Entries with `importance >= 0.9` should be promoted to long-term memory
immediately, without waiting for the 2-scene or 10-action threshold. These
represent world-changing, irreversible events that must survive beyond recap
lifespan.

**Tie-breaking:**

When recap exceeds `maxEntries`, resolve conflicts in this order:

1. Keep higher importance entries first.
2. If importance is equal, keep more recent entries first.
3. Prefer unresolved consequences over resolved events at equal importance and
   recency.
4. Drop the lowest-importance, oldest, resolved events first.

### Mid-scene recap updates

Recap can update mid-scene when a major event occurs. Scene-boundary checkpoints
are the default trigger, but the following events warrant immediate mid-scene
addition:

- A critical failure that changes future consequences for the player.
- An NPC makes a meaningful promise or threat.
- The player obtains a key item or plot-relevant object.
- A new named location is discovered.
- A major combat injury or victory that leaves a lasting consequence.

Mid-scene additions do not replace sections F and G — those always carry the
immediate player action and resolution result. Mid-scene recap entries record
the durable consequence, not the per-turn detail.

---

## Memory (Retrieved Lore) Strategy

### What retrieved lore is

Retrieved lore is **long-term important memory**. It answers: "what
do we know from earlier in the campaign that is specifically relevant to this
turn?"

Unlike recap, lore persists across sessions. Unlike the transcript, lore is
curated: only events deemed sufficiently important are stored as memory entries.

### Recap vs. lore: the distinction

| | Recap | Retrieved Lore |
|---|---|---|
| Time horizon | Recent turns (short-term) | Any past session (long-term) |
| Mechanism | Written by system at key moments | Extracted to vector store by future Task 029 |
| Retrieval | Always included (when non-empty) | Retrieved by relevance to current turn |
| Format | Summarized prose narrative | Discrete named memory entries |
| Replaces transcript? | Yes, for recent history | Yes, for distant history |

**Example:**

The player met a witch named Seraphine in Session 1. By Session 5, Seraphine
should NOT be in recap — she is not a recent event. She SHOULD exist as a lore
memory entry: "Seraphine the witch at Ashwood Crossing — bargained for the
player's name, may appear again." When the player encounters something related
to Seraphine (a mention, a rune she taught, a threat she made), that memory
entry is retrieved and included in the prompt. Otherwise it is absent.

This keeps the prompt relevant without forcing the model to process the entire
session history on every turn.

### Retrieval budget philosophy

The lore cap is 5 entries by default (enforced via `PromptBuildInput.maxRetrievedLore`
in the shared prompt assembly layer). This cap exists because:

1. Five entries at ~60 tokens each represents 300 tokens — a reasonable slice
   of the 2048-token budget without crowding other sections.
2. More than 5 retrieved entries rarely improves narration quality for small
   models. The model cannot effectively attend to dozens of retrieved facts
   within a 2048-token window.
3. The retrieval ranking (by `RetrievedMemory.relevanceScore`) ensures that if
   10 entries are retrieved but only 5 survive the cap, the 5 most relevant
   ones are kept.

The cap can be lowered for specific call sites if context is very tight. It
should not be raised above 5 without measuring the effect on narration quality
and prompt size.

### Retrieved lore supplements recap

Retrieved lore does not replace recap. It fills a different time horizon. The
expected flow is:

1. Recent events → short recap (in prompt always)
2. Distant but relevant events → retrieved lore (in prompt when retrieved)
3. Distant irrelevant events → not in prompt (stays in vector store)

This means a player could encounter references to events from many sessions ago
without the prompt ever carrying the full session transcript. The retrieval
system surfaces only what matters for this turn.

### Per-entry lore token budget

Each retrieved lore entry should target **40–80 tokens** of assembled text.
Long memory entries must be compressed before prompt insertion.

The 5-entry lore cap combined with a 40–80 token per-entry target produces
a lore section of 200–400 tokens — within the section guidance of 0–300 tokens
at typical prompt density.

**Enforcement responsibility:**

Prompt assembly is the last defense against oversized lore entries. The
preferred enforcement order is:

1. At `MemoryEntry` creation time — store entries that are already concise.
2. In `RetrievalEngine` — truncate or compress entries before returning results.
3. In prompt assembly — apply a final safety cap if entries remain too long.

Task 028 (retrieval integration) and Task 029 (memory extraction) must define
the exact enforcement mechanism. The decision is deferred to those tasks, but
prompt assembly must not blindly render arbitrarily long lore entries regardless
of the enforcement point chosen.

---

## Future Memory Extraction Rules (Task 029 Guidance)

When the memory extraction engine is implemented, it should evaluate each
narration outcome against the following criteria to decide whether to store a
memory entry.

### What SHOULD become a memory entry

- Named NPCs: full name, role, last known state, any promise or threat made
- Promises and obligations: made by or to the player character
- Active quests and objectives
- Important discovered locations: name, what was found, any linked entity
- Discoveries and secrets: revealed lore, hidden passages, plot twists
- Unresolved mysteries and consequences
- Meaningful betrayals and alliances
- Significant inventory changes: unique or plot-relevant items acquired or lost
- Significant loadout or ability changes
- Meaningful failures with lasting consequence (not every failed roll)
- Meaningful victories that change the world state

### What should NOT become a memory entry

- Every narration line (most narration is flavor, not fact)
- Transient description details ("the room smelled of mildew")
- Duplicate facts already in the vector store
- Low-signal flavor text with no lasting consequence
- Repeated failed actions with no new outcome
- UI or system events
- Model-generated text that contradicts established engine facts

### Importance heuristics (0.0 – 1.0)

| Importance | Description | Examples |
|---|---|---|
| 0.9–1.0 | World-changing, irreversible, high player impact | Killing a major NPC, completing the central quest, breaking an important alliance |
| 0.7–0.89 | Significant story beat, will likely affect future turns | Named NPC introduced, quest accepted, location discovered, promise made |
| 0.5–0.69 | Relevant context, moderate future use | Minor NPC mentioned, temporary alliance, location described but not fully explored |
| 0.3–0.49 | Background detail, may be relevant in specific situations | Ambient lore, uncertain facts, low-confidence recollections |
| 0.1–0.29 | Low signal, unlikely to retrieve | Trivial observations, filler details |
| 0.0–0.09 | Do not store | Ephemeral content, duplicate, contradictory |

The extraction engine should prefer over-including at importance 0.5+ and
aggressively exclude below 0.3. When in doubt, store and let retrieval ranking
handle selection.

### Extraction timing

Memory extraction should happen **after** a scene ends or at a session
checkpoint, not inline with every action. Running extraction after every action
would:
- Add latency to the action resolution loop
- Risk storing model hallucinations from fresh narration
- Create duplicate entries for events revisited in subsequent narration

Batch extraction at scene/checkpoint boundaries is safer and produces cleaner
entries.

### Update-vs-insert rule

When the extraction engine encounters a new event involving an entity that
already exists in the vector store, it should **update the existing entry**
rather than inserting a duplicate.

**Update the existing entry** when the new event involves a stable entity:
- A named NPC (matched by name and category)
- A named location (matched by name)
- A quest or thread (matched by quest ID or thread title)
- A named faction or organization
- A plot-relevant named object

**Insert a new entry** only when:
- The event represents a wholly new entity not already in the vector store.
- The event represents a distinct occurrence that should remain separate from
  the existing entry (e.g., a second encounter with a location that reveals
  fundamentally different information).
- A major irreversible state transition should be preserved alongside the prior
  state (e.g., "Lyra was an ally" and "Lyra betrayed the player" are separate
  entries if the transition itself is narratively load-bearing).

**MVP deduplication heuristic:**

During MVP, use the following matching order:
1. Explicit source IDs when available (entity key, quest ID, scene ID).
2. Normalized title or key match (case-insensitive, trimmed entity name).
3. Category + entity name combination (e.g., `NPC / Seraphine`).
4. Text similarity is deferred — do not implement fuzzy matching now.

When in doubt, update rather than insert. Duplicate entries dilute retrieval
ranking and waste vector store space.

---

## Canonical Context Assembly Order

The canonical order for context sections within an assembled prompt is:

```
1. SYSTEM RULES
2. CHARACTER STATE
3. CURRENT SCENE
4. SHORT RECAP
5. RETRIEVED LORE
6. PLAYER ACTION
7. RESOLUTION RESULT
8. OUTPUT FORMAT RULES
```

### Rationale for this ordering

**Why system rules first**: The model should read its persona and behavioral
constraints before any story content. This reduces the risk of the model
ignoring instructions that appear late in a long prompt.

**Why character state and scene before recap**: These provide the stable
grounding facts (who, where) before the model encounters narrative content
(what happened). A reader needs to know who and where before understanding
what.

**Why recap before retrieved lore**: Recap covers recent events; lore covers
distant ones. Ordering recent before distant mirrors natural narrative
comprehension: recent events are the bridge from past to present action.

**Why player action and resolution result last (before output rules)**: The most
recent, most action-relevant information should appear closest to the point where
the model begins generating. Small models with limited attention tend to weight
recent context more heavily. Placing the player's declared action and the
engine's resolution immediately before the output instructions ensures these
are the freshest facts at generation time.

**Why output format rules at the very end**: Output instructions are the final
signal before generation. Placing them last maximizes the chance the model
follows them. Burying output rules mid-prompt leads to poorer instruction
following in small models.

### Trade-offs

This ordering is not universally optimal across all models or prompt formats.
Some models respond better to task instructions at the very start (before
all context), then context, then a restatement of the task at the end. If
narration quality degrades with a specific prompt format (XML, JSON), the
assembly order can be adjusted per `PromptFormat` without changing this
canonical specification — callers should consult this document and the
`PromptBuilder` implementations.

The canonical order above is the MVP default for `MARKDOWN_SECTIONS`.

---

## Guardrails

The following rules are mandatory. No implementation should break them.

### Hard limits

- **Never exceed the lore cap.** The maximum retrieved lore entries in any
  prompt is bounded by `PromptBuildInput.maxRetrievedLore` (default 5). This
  value may be lowered but must not be raised above 5 without explicit
  measurement and documentation of the quality/latency trade-off.

- **Never send raw transcript.** The story log displayed in the UI is a UI
  concern. It must not be serialized into the prompt as-is. Narration outputs
  must never be fed back as context.

- **Never send raw narration outputs as facts.** Prior narrator responses are
  not authoritative. The engine is authoritative. If a prior narration
  contradicts the engine state, the engine state wins.

- **Avoid duplicated facts.** If the current scene already includes a fact
  (e.g., "the enemy has 10 HP remaining"), the recap and lore sections must not
  repeat it. Duplication wastes tokens and creates contradiction risk.

- **Preserve deterministic resolution.** The engine's success/failure verdict
  must appear in the prompt exactly as resolved. No prompt assembly step may
  soften, reframe, or omit the resolution result.

- **Preserve player wording.** The player's raw action input must appear in the
  prompt verbatim. Paraphrasing or normalizing player input is forbidden — it
  removes player agency and degrades the narrator's ability to reflect the
  player's intent accurately.

- **Prefer compression over accumulation.** When context grows, compress.
  Summarize recap events rather than appending more events. Drop old lore that
  is no longer relevant rather than adding new lore on top of it.

- **Summarize, do not append.** Recap must be a compressed summary, not a
  growing list. When a session generates more recap-worthy events than fit
  the recap budget, older events should be dropped or summarized into a single
  line. The oldest low-importance events are dropped first.

### Budget conflict priority

When the assembled prompt exceeds the ≤2048-token target, reduce sections in
this order:

1. **Drop lowest-relevance lore entries first.** Remove retrieved lore entries
   with the lowest `relevanceScore` until the budget is satisfied.
2. **Compress recap entries.** Shorten or drop the oldest, lowest-importance
   recap entries until recap fits the budget.
3. **Compress current scene descriptive detail.** Remove ambient scene flavor
   while preserving actionable facts (targets, HP, active threats, spatial
   constraints relevant to the current turn).
4. **Compress character loadout detail.** Remove secondary loadout items while
   preserving class, core stats, and active abilities.
5. **Never remove the latest player action.** Section F is mandatory.
6. **Never remove the deterministic resolution result.** Section G is mandatory.
7. **Never remove core system rules.** Section A is mandatory.

This order ensures the model always receives the minimum context required to
narrate correctly: who the player character is (class and stats), what the
player declared, and what the engine resolved. Long-term memory and ambient
context yield to these invariants.

### Future failure modes to watch for

- **Lore retrieval noise**: If the retrieval system is poorly tuned, it will
  surface low-relevance entries that consume token budget without helping
  narration. Monitor retrieved entry relevance scores and enforce a minimum
  score threshold before including entries.

- **Recap inflation**: If recap update logic is too permissive, the recap
  section will grow until it crowds out other sections. Recap should be bounded
  to 3–5 events, replacing older entries rather than appending.

- **Engine/narrator contradiction**: If narration hallucinates mechanical facts
  (invented dice rolls, invented success outcomes), those facts must not
  propagate into the next turn's context. Only engine-resolved facts belong in
  sections A–G.

- **Model anchoring on lore artifacts**: If old lore entries reference entities
  no longer relevant to the current story arc, the model may hallucinate
  connections between them and the current scene. Old lore should be pruned from
  the vector store or downweighted when its relevance score drops below the
  retrieval threshold.

---

## Relationship to Other Documents

| Document | Relationship |
|---|---|
| `prompt-assembly.md` | Defines prompt format strategy (Markdown/XML/JSON). This document governs what goes into each section. |
| `persistence-and-memory-notes.md` | Defines what is persisted and how recap and lore are stored separately from full gameplay state. |
| `model-management.md` | Defines the default model (Gemma 4 E2B, 4096 token context). Informs the 2048-token prompt budget. |
| `litert-lm-integration.md` | Defines platform inference boundaries. Context management feeds into the prompt that inference consumes. |

---

## Future Tasks Enabled by This Document

| Task | Description |
|---|---|
| Task 026 | Recap persistence — store and restore recap across sessions |
| Task 027 | Recap summarization — automatically compress the recap at scene boundaries |
| Task 028 | Retrieval integration — wire `RetrievalEngine` into `NarrationOrchestrator` |
| Task 029 | Memory extraction — identify recap-worthy events and store them as `MemoryEntry` objects |
| Task 030 | Context quality measurement — evaluate prompt relevance and narration coherence |
| Phase 9 | Cross-platform context tuning — compare Android and iOS narration quality under identical bounded prompts |

---

## Revision History

- **Task 025** — Initial document. Established bounded context philosophy,
  section budget, recap strategy, lore strategy, memory extraction heuristics,
  canonical assembly order, and guardrails.

- **Task 025A** — Context strategy hardening. Added: recap schema contract
  (`RecapState` / `RecapEntry`), recap age and promotion threshold rules,
  mid-scene recap update guidance, per-entry lore token budget, enforcement
  responsibility order, update-vs-insert rule for memory extraction, MVP
  deduplication heuristic, and budget conflict priority (section reduction
  order when prompt exceeds target). Closes prerequisites for Task 026.

- **Task 026A** — Recap persistence hardening. Fixed `RecapState.entries`
  KDoc (was "newest last"; correct order is importance DESC, then turn DESC).
  Fixed null regression in `RecapState.withEntry()` — `lastUpdatedTurn` and
  `lastUpdatedSceneId` now preserve existing values when the new entry has null
  `createdAtTurn` or `sourceSceneId`. Added ViewModel-level autosave/restore
  tests. Documented recap admission limitation (every completed turn creates an
  entry; Task 027 must add filtering). Documented `shouldPromoteToMemory`
  limitation (always false in Task 026; Task 029 must not rely on it).

- **Task 027** — Recap summarization. Added `RecapAdmissionFilter` — a
  deterministic filter that excludes low-signal actions (INSPECT by default)
  from recap unless they produce a meaningful outcome (DC ≥ 14 or named
  target). Updated `RecapState.toRecapString()` to render entries
  chronologically (ascending `createdAtTurn`) and compress them into a
  single natural-language sentence using Oxford-comma format. Updated
  `buildTurnSummary()` in `StoryUiState` to produce concise verb-phrase
  summaries per action type. Documented admission filtering, deterministic
  compression, and chronological rendering rationale. Closes transcript-lite
  risk introduced by Task 026.

- **Task 028** — Retrieval integration. Wired `RetrievalEngine` into
  `NarrationOrchestrator` as a constructor dependency (default:
  `NoOpRetrievalEngine`). The orchestrator now calls `retrieve()` before every
  narration call, builds a deterministic `MemoryQuery` from the player's raw
  input, named target (if any), and current scene title, and passes the result
  to `PromptBuildInput.retrievedLore`. Retrieval is isolated as optional
  enrichment: a thrown exception or empty result falls back to `emptyList()`
  and narration proceeds normally. Fixed canonical section ordering in all three
  prompt builders (Markdown, XML, JSON) — Short Recap and Retrieved Lore now
  appear before Player Action, matching the ordering specified in this document.
  No real vector search or embedding generation is implemented; `NoOpRetrievalEngine`
  returns an empty list. Real semantic retrieval is deferred to Task 029+.

- **Task 029** — Deterministic memory extraction. Implemented
  `MemoryExtractionEngine` interface and `DeterministicMemoryExtractionEngine`
  (pure computation, no IO, no coroutines). Extraction produces `List<MemoryEntry>`
  from a `MemoryExtractionRequest` using the rule table below. No embeddings,
  no vector database, no NLP. Storage integration is future work — the engine
  output is not yet written to `VectorStore` (blocked on embedding service).

  **Implemented extraction rules:**

  | ActionType | Target | Success required | Category | Importance |
  |---|---|---|---|---|
  | TALK | NPC (named) | No | NPC | 0.7 |
  | ATTACK (success) | CREATURE or NPC (named) | Yes | EVENT | 0.7 |
  | ATTACK (failure) | CREATURE or NPC (named) | No | EVENT | 0.5 |
  | INSPECT | PLACE (named) | Yes | WORLD_LORE | 0.7 |
  | INSPECT | OBJECT (named) | Yes | WORLD_LORE | 0.5 |
  | INSPECT | NPC (named) | Yes | NPC | 0.5 |
  | USE_ITEM | OBJECT (named) | Yes | EVENT | 0.5 |
  | CAST_SPELL | Any named target | Yes | EVENT | 0.5 |
  | SNEAK | — | — | (no entry) | — |
  | CUSTOM | — | — | (no entry) | — |
  | blank rawInput | — | — | (no entry) | — |

  ID generation: `"${category.name.lowercase()}-${normalizedDisplayName}"`.
  Normalization: lowercase → non-alphanumeric → `-` → split/filter/join → take(40).
  Stable entity names always map to the same ID, enabling future upsert.

  Unsupported in MVP: quest detection, faction relationships, promise/oath detection,
  trap activation, inventory changes. Deferred to Task 030+.

- **Task 030** — Deterministic memory storage and retrieval. Completed the full
  RAG pipeline for architecture validation without embeddings or semantic search.

  **New components:**
  - `FakeEmbeddingStrategy` — deterministic hash-based placeholder that produces
    a stable 16-dimensional `EmbeddingVector` from text. Satisfies the
    `VectorStoreItem` contract. Carries no semantic information. Replace with a
    real embedding model when semantic retrieval is introduced.
  - `InMemoryVectorStore` — process-scoped `VectorStore` implementation. Storage
    survives process lifetime only; no persistence across app relaunch. Search
    uses keyword-based scoring (ignores embedding values). Scoring:
    `(wordOverlap + tagOverlap × 0.5) × entry.importance`. Results sorted
    by score DESC, capped at `maxResults`. Hard filters for tags and categories
    applied before scoring.
  - `DeterministicRetrievalEngine` — `RetrievalEngine` implementation wrapping
    `InMemoryVectorStore`. Applies a minimum score threshold of 0.1f so that
    zero-overlap entries never surface as retrieved lore.

  **Wiring in ViewModel:**
  `KataribeNanoAppViewModel` creates `InMemoryVectorStore`, passes it to
  `DeterministicRetrievalEngine`, which is injected into `NarrationOrchestrator`.
  After each completed turn, `storeMemories()` calls `DeterministicMemoryExtractionEngine.extract()` then `vectorStore.upsertAll()`. Narration now
  calls the retrieval engine before prompt assembly; lore appears in prompts when
  the stored entity name appears verbatim in the query.

  **Retrieval scoring strategy:**
  ```
  queryTokens  = tokenize(query.text) − stopwords (length ≥ 3)
  contentTokens = tokenize(entry.content) − stopwords
  tagTokens    = tokenize(entry.tags joined)

  rawScore     = |queryTokens ∩ contentTokens| + |queryTokens ∩ tagTokens| × 0.5
  finalScore   = rawScore × entry.importance
  ```
  Minimum threshold: `finalScore ≥ 0.1`. With `importance ≥ 0.5`, a single
  meaningful token match scores `≥ 0.5 × 1 = 0.5 > 0.1`.

  **Keyword retrieval limitation (documented):**
  Entity names must appear verbatim in both the stored memory content and the
  query text. Synonym resolution (e.g., "the witch" matching "Seraphine"),
  embedding-based similarity, and re-ranking are deferred. The architecture is
  fully wired; only the scoring algorithm changes when semantic retrieval lands.

  **Process-scope limitation:**
  `InMemoryVectorStore` is cleared on app relaunch. Memories do not survive
  sessions. Cross-session persistence (file-backed store) is a future task.

- **Task 030A** — Memory pipeline hardening. Small seam improvements before real
  embeddings are introduced. No behavior changes.

  **EmbeddingStrategy interface:**
  `EmbeddingStrategy` (`memory/engine/EmbeddingStrategy.kt`) is a new shared
  interface with a single method `computeFor(text: String): EmbeddingVector`.
  `FakeEmbeddingStrategy` now implements this interface. `KataribeNanoAppViewModel`
  accepts `embeddingStrategy: EmbeddingStrategy = FakeEmbeddingStrategy` as a
  constructor parameter. A future real embedding model can be injected without
  modifying call sites.

  **Failure-safe memory write:**
  `storeMemories()` is now wrapped in a `try/catch(Exception)`. If extraction or
  `vectorStore.upsertAll()` throws, the exception is swallowed: the completed turn
  and narration remain visible, snapshot save still runs, and the memory write
  failure does not reach the UI as a validation error. Non-fatal for MVP; a logging
  hook should be added when a logging framework is introduced.

  **Thread-safety note (`InMemoryVectorStore`):**
  Uses a plain `MutableMap` — safe for the current single-`viewModelScope.launch`
  write path. If concurrent write paths are added, protect with a `Mutex` or a
  thread-safe data structure.

  **`MINIMUM_SCORE` calibration note:**
  `DeterministicRetrievalEngine.MINIMUM_SCORE = 0.1f` is calibrated for
  keyword-based scoring only. Cosine similarity uses a different scale; this
  constant must be recalibrated when real embeddings are introduced.

  **Injection seams added to ViewModel:**
  `memoryExtractionEngine: MemoryExtractionEngine = DeterministicMemoryExtractionEngine()`
  is now also injectable for test isolation (failure safety tests require it).

- **Task 031** — Target-aware action resolution for real memory generation. Closes
  the ViewModel target gap: `StoryUiState.submitAction()` now resolves an
  `ActionTarget` from the current scene before dispatching to the action resolver.

  **Root cause fixed:**
  `StoryUiState.pendingAction` creates `PlayerAction` without a target. All
  extraction rules (`DeterministicMemoryExtractionEngine`) require a named target.
  Result: the memory pipeline was fully wired but produced zero entries in normal
  gameplay. Task 031 adds a resolution step inside `submitAction()` that attaches a
  target when the player's input names a known scene entity.

  **`TargetResolver` interface (`story/engine/TargetResolver.kt`):**
  Pure, deterministic contract: `fun resolveTarget(rawInput, actionType, scene): ActionTarget?`.
  No IO, no coroutines, no semantic lookups. A null result is always valid.

  **`SceneTargetResolver` (`story/engine/SceneTargetResolver.kt`):**
  MVP implementation using token overlap against `Scene.suggestedTargets`.
  Both the input and each candidate's `displayName` are lowercased, split on
  non-alphanumeric runs, filtered to tokens of length ≥ 3, and intersected.
  The candidate with the highest overlap count wins; ties break by declaration order.
  Returns null when overlap is zero. No synonym resolution, fuzzy matching, or
  semantic embeddings — intentionally deferred.

  **Integration in `StoryUiState.submitAction()`:**
  Accepts `targetResolver: TargetResolver = SceneTargetResolver()` as a parameter.
  Before calling `actionResolver.resolve()`, attaches a target when the resolved
  action has none: `targetResolver.resolveTarget(rawInput, type, scene)`. If the
  resolver returns null the action proceeds unmodified (graceful zero-entry path).

  **End-to-end result:**
  A player action like "Talk to the custodian about the vault." now resolves
  "Whispering custodian" (NPC) from the default scene's `suggestedTargets`, attaches
  it to the `PlayerAction`, and the extraction engine produces a `MemoryEntry` that
  is stored in the `VectorStore`. On the next turn, the retrieval engine surfaces that
  memory as "Retrieved Lore" in the narration prompt.

- **Task 032** — Narrative intent enrichment for meaningful story advancement.

  **Problem addressed:**
  Narration quality was mechanically correct but narratively weak. The model received
  mechanical facts (success/failure, dice, summary) but no guidance on what kind of
  narrative response was appropriate. Outputs like "resolved successfully" or
  "inspection succeeded" were technically valid but gave the player no new information.

  **Design philosophy:**
  Move from "mechanical resolution only" to "mechanical resolution + narrative intent"
  without adding a second LLM call, chain-of-thought prompting, semantic planning, or
  agent workflows. The goal is richer information going into the existing single-model
  inference call, not more inference calls.

  **New prompt section — Narrative Intent:**
  Added between Resolved Dice/Result Data and Output Rules. The canonical assembly order
  is now:
  ```
  System Rules → Character State → Current Scene → Short Recap → Retrieved Lore
  → Player Action → Resolved Dice/Result Data → Narrative Intent → Output Rules
  ```
  Target budget: 40–120 tokens per turn.

  **`NarrativeIntentBuilder` (`narration/prompt/NarrativeIntentBuilder.kt`):**
  A pure, deterministic internal object. Input: `SceneResolutionResult` (gives
  `ActionType`, `ActionTarget`, `success`). Output: a concise narrative guidance string.
  No IO, no randomness, no LLM call. Action-specific rules:
  - TALK: encourage in-character dialogue, personality, and forward motion.
  - INSPECT: encourage sensory details, hidden clues, environmental storytelling.
  - ATTACK: encourage cinematic consequence and enemy reaction.
  - CAST_SPELL: encourage magical effect with sensory detail.
  - USE_ITEM: encourage interaction outcome and environmental change.
  - SNEAK: encourage tension, uncertainty, and stealth atmosphere.
  - CUSTOM: encourage interpreting player intent and meaningful advancement.
  Success and failure each produce distinct guidance. Named targets are embedded in
  the intent string for additional specificity.

  **Strengthened Output Rules (`PromptBuildInput.DEFAULT_OUTPUT_RULES`):**
  Replaced "Reflect the resolved action and mechanical summary." with:
  - "Reflect the resolved mechanics but always move the story world forward."
  - "Avoid narrations that only state success or failure."
  - "Successful actions should reveal, change, escalate, or meaningfully progress the situation."
  - "NPC interactions should include dialogue or personality when appropriate."
  - "Environmental actions should reveal details or consequences."
  - "Keep narration concise but meaningful."

  **Prompt budget impact:**
  Narrative Intent adds 40–120 tokens per turn. Full worst-case prompt with all sections
  (5 lore entries) is estimated at ~820 tokens — well within the 2048-token input target.

  **Limitations for small on-device models (Gemma 4 E2B):**
  Narrative guidance is instructional, not prescriptive. A small model may follow the
  intent partially or inconsistently. The improvement is probabilistic: better input
  context should shift outputs toward dialogue, detail, and consequence — but is not
  a guarantee. Evaluating actual narration quality requires on-device testing.

- **Task 033** — Memory quality validation. Establishes a systematic framework for
  understanding what the deterministic pipeline stores, what it retrieves, and what
  must be in place before replacing the placeholder components with real embeddings
  and file-backed storage.

  **What was validated:**
  Six gameplay scenarios were tested end-to-end: NPC continuity, object/place
  discovery, combat continuity, noise rejection, entry update vs. duplicate, and
  irrelevant retrieval rejection. All scenarios passed with the current keyword-based
  pipeline.

  **Memory content quality criteria (all verified):**
  - Content is concise (≤ 200 characters per entry).
  - Content contains no dice notation, no transcript echo, no narration preamble.
  - `sourceSceneId` is propagated from the resolution scene to every entry.
  - Importance is always in [0.0, 1.0].
  - Category is correct per action type: TALK → NPC, ATTACK → EVENT,
    INSPECT-PLACE → WORLD_LORE.
  - Tags are meaningful: TALK has "npc","dialogue"; ATTACK has "combat".

  **What constitutes a useful vs. noisy memory:**
  - Useful: a concise, named, importance-weighted fact derived from a deterministic
    engine outcome ("Spoke with X in Y.", "Defeated X in Y.", "Examined X in Y.").
  - Noisy: a verbatim transcript of player input, a narration excerpt, a fact without
    a named entity, or an entry produced by SNEAK/CUSTOM (actions with no named outcome).
  - Gate: actions without a resolved `ActionTarget` produce no memory entries.
    The extraction engine requires named targets for all non-CUSTOM, non-SNEAK types.

  **How retrieved lore should be judged:**
  - Relevant: entity name in query overlaps with entity name in stored entry content.
  - Irrelevant: zero keyword overlap after tokenization (length ≥ 3, stopword-filtered).
  - The `DeterministicRetrievalEngine.MINIMUM_SCORE = 0.1f` gate ensures zero-overlap
    entries are excluded even if the keyword store assigns them a tiny score.
  - Retrieved lore injected into the prompt must name a specific entity the current
    action is about — not a generic scene description or unrelated character.

  **Documented keyword retrieval limitations:**
  - Synonym queries fail: "witch" does not retrieve a stored entry about "Seraphine".
    Entity name must appear verbatim in both stored content and query text.
  - Keyword retrieval is literal and case-insensitive. No stemming or fuzzy matching.
  - FakeEmbeddingStrategy produces no semantic information — all similarity is zero.
    `InMemoryVectorStore` ignores embedding values during search.
  - Memory is process-scoped. All entries are lost on app relaunch.

  **Validation checklist and full failure mode catalog:**
  See `internal-docs/testing/memory-quality-validation.md`.

  **Criteria before real embeddings (Tasks 035–036):**
  Quality assertions validated, keyword limitations documented, deduplication verified,
  and the `VectorStoreItem` storage contract (entry + embedding as a unit) is stable.
  File-backed persistence (Task 034) must be complete before embedding replacement
  so that fake embeddings can be swapped for real ones without data migration.

- **Task 034 / 034A** — File-backed vector store and review fixes.
  `FileBackedVectorStore` persists `VectorStoreItem` (entry + embedding) to JSON via
  a `VectorStorePersistence` abstraction. Cross-session memory is now structurally
  possible; platform file adapters are wired in a later task. `InMemoryVectorStore`
  remains the runtime default. `VectorStoreSnapshot` carries an `embeddingDimensions`
  field (added in Task 035) for detecting strategy changes at load time.

- **Task 035** — Deterministic embedding strategy (production default).

  `DeterministicEmbeddingStrategy` replaces `FakeEmbeddingStrategy` as the
  `KataribeNanoAppViewModel` default.

  **What changed:**
  - Embedding vectors are now 64-dimensional (up from 16).
  - Tokens are hashed individually, summed, then L2-normalized to unit magnitude.
  - Texts sharing tokens produce vectors with partial alignment — cosine similarity
    will be higher for related texts than unrelated ones once Task 036 wires it.
  - `FakeEmbeddingStrategy` remains injectable for test isolation.

  **What did NOT change:**
  - Retrieval scoring is still keyword-based. `DeterministicRetrievalEngine` still
    uses token overlap, not cosine similarity. Retrieved lore behavior is unchanged.
  - `MINIMUM_SCORE` was recalibrated to `0.25f` in Task 036 for hybrid scoring.
  - The runtime `vectorStore` default is still `InMemoryVectorStore()`.

  **This is NOT semantic search.** Token overlap is still verbatim: "Seraphine" and
  "the witch" produce unrelated vectors. Semantic retrieval is Task 036.

  **Embedding dimension compatibility:**
  `FileBackedVectorStore` accepts an `expectedEmbeddingDimensions: Int?` parameter.
  When persisted dimension differs from expected (both non-null), the snapshot is
  discarded and the store initializes empty. This is the re-index boundary for
  embedding strategy upgrades. No auto-migration is performed.

  **`MINIMUM_SCORE` recalibration (completed in Task 036):**
  `DeterministicRetrievalEngine.MINIMUM_SCORE` was raised from `0.1f` to `0.25f`
  when hybrid scoring was introduced. The higher threshold reflects the change in
  score scale: the hybrid formula combines a `[0, 1]` semantic component (weight 0.7)
  with an importance-weighted keyword component (weight 0.3). Under pure keyword
  scoring, a threshold of `0.1f` was appropriate. Under hybrid scoring, `0.25f`
  ensures that single-token matches at typical importance require semantic support to
  surface, while multi-token matches remain reachable via keyword contribution alone.

- **Task 035A** — Embedding strategy review fixes. Closes all PARTIAL findings from
  the Task 035 independent review before Task 036 begins.

  **Changes:**
  - `MemoryTokenizer` extracted to `memory/engine/MemoryTokenizer.kt` as a single
    source of tokenization for `InMemoryVectorStore`, `FileBackedVectorStore`, and
    `DeterministicEmbeddingStrategy`. Eliminates STOPWORDS divergence risk across
    components. Task 036 must use `MemoryTokenizer.tokenize()` for query tokenization.
  - `DeterministicEmbeddingStrategy` KDoc updated to document bag-of-words semantics:
    `tokenize()` returns `Set<String>` — duplicates deduplicated, term frequency
    irrelevant, order irrelevant. Changing tokenization invalidates persisted snapshots
    even when dimension count is unchanged.
  - `FileBackedVectorStoreTest` Scenario N: after a dimension mismatch initializes an
    empty store, a subsequent `upsert()` overwrites the stale snapshot with the new
    dimension. Verified that a fresh store instance sees only the new item.
  - Duplicate `### Upsert semantics` heading in `persistence-and-memory-notes.md`
    renamed to `### Embedding strategy and upsert flow (Task 035)`.
  - Redundant `normalizationIsStableAcrossCalls` test removed (covered by
    `sameInputProducesSameVector`).
  - `allStopwordsInputProducesZeroVector` test added: asserts 64-dim zero vector for
    all-stopword input, no NaN, no Infinity.
  - `duplicateTokensProduceSameVectorAsSingleToken` test added: locks in Set semantics.
  - Unused `FakeEmbeddingStrategy` import removed from `KataribeNanoAppViewModel.kt`.

- **Task 036** — Hybrid semantic retrieval.

  `DeterministicRetrievalEngine` now computes a query embedding once per `retrieve()` call
  and passes it to the store via `MemoryQuery.queryEmbedding`. Both `InMemoryVectorStore`
  and `FileBackedVectorStore` apply a hybrid scoring formula when `queryEmbedding` is non-null.

  **Hybrid formula:**
  ```
  finalScore = (semanticScore × 0.7) + (keywordScore × 0.3)
  ```
  - `semanticScore` = `CosineSimilarity.compute(queryEmbedding, itemEmbedding).coerceAtLeast(0f)`
    (negative cosine treated as 0 — no penalty for low semantic alignment).
  - `keywordScore` = importance-weighted token overlap (unchanged from pre-036 formula).

  **What changed:**
  - `CosineSimilarity.kt` added as an `internal object` in `memory/engine/`. Handles zero
    vectors, dimension mismatches, NaN, and Infinity — returns `0f` for all unsafe inputs.
    Result is clamped to `[-1, 1]`.
  - `MemoryQuery` gains `queryEmbedding: EmbeddingVector? = null`. `null` means keyword-only
    (backward-compatible: stores without embedding fall back to the old formula).
  - `DeterministicRetrievalEngine` accepts an injectable `EmbeddingStrategy` (default:
    `DeterministicEmbeddingStrategy`). Computes `queryEmbedding` once, copies into query,
    delegates to store.
  - `DeterministicRetrievalEngine.MINIMUM_SCORE` raised from `0.1f` to `0.25f` (calibrated
    for hybrid scoring). Effective gate with dimension mismatch (16-dim stored vs 64-dim query):
    `0.3 × keywordScore ≥ 0.25` → `keywordScore ≥ 0.833` → ~2 token overlaps at importance ≥ 0.5.

  **Backward compatibility:**
  Items stored with 16-dim placeholder embeddings produce a dimension mismatch against 64-dim
  query embeddings → `CosineSimilarity` returns `0f` → `finalScore = 0.3 × keywordScore`.
  Single-token matches at typical importance no longer pass the threshold without semantic
  support. Tests that use `FakeEmbeddingStrategy` (16-dim stored) are analytically verified
  to pass.

  **This is still NOT true semantic search.** `DeterministicEmbeddingStrategy` uses token
  hashing, not language understanding. "Witch" and "Seraphine" remain unrelated vectors.
  Real on-device embeddings are deferred to a later task.
