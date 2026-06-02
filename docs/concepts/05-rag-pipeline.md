# RAG — Retrieval-Augmented Generation

RAG solves a fundamental problem: language models have a fixed context window.
You cannot send them everything. You need to send them the right things.

---

## What is RAG?

RAG is a pattern where, instead of stuffing a prompt with everything that
might be relevant, you:

1. **Store** important information in a searchable memory.
2. **Query** that memory with the current context.
3. **Retrieve** only the most relevant entries.
4. **Inject** those entries into the prompt.

```mermaid
flowchart LR
    Input[New information] -->|extract & store| Memory[(Memory Store)]
    Query[Current context] -->|search| Memory
    Memory -->|top-K results| Prompt[Prompt Builder]
    Prompt -->|enriched prompt| LLM[Language Model]
    LLM --> Output[Narration]
```

The model gets a short, relevant, curated view of the world — not the entire
history.

---

## Why Kataribe Nano needs RAG

A typical play session generates many turns of narrative, each producing new
facts:
- The player discovered a hidden door
- The innkeeper is secretly a spy
- The magic sword is cursed

If we sent all of this on every turn, the context window would overflow within
minutes. And small on-device models (2B parameters) degrade significantly under
long, noisy input.

RAG lets us keep the prompt small (~500–600 tokens of assembled input) while
still giving the model access to the facts it needs for the current scene.

---

## The pipeline in Kataribe Nano

```mermaid
flowchart TD
    subgraph Write ["Write path (after each turn)"]
        NO[Narration output] --> ME[Memory Extractor\nidentifies facts worth storing]
        ME --> Entry[MemoryEntry\nid · content · tags · importance · timestamp]
        Entry --> Embed[Deterministic Embedder\nbag-of-words vector]
        Embed --> VS[(File-backed\nVector Store\npersisted to disk)]
    end

    subgraph Read ["Read path (before each turn)"]
        Query[Turn query\nscene + action + character] --> RE[Retrieval Engine]
        VS --> RE
        RE --> Scored[Score all entries\nhybrid: semantic + keyword]
        Scored --> TopK[Top-K results\nmax 5 entries]
        TopK --> PB[Prompt Builder]
    end
```

---

## Memory entries

Each entry stored in the vector store looks like this:

```
MemoryEntry(
    id          = "entry-0042",
    content     = "The innkeeper, Aldric, is secretly passing messages to the thieves guild.",
    tags        = ["aldric", "innkeeper", "thieves-guild", "secret"],
    importance  = HIGH,
    timestamp   = 1717200000000,
    embedding   = FloatArray(...)  // deterministic vector
)
```

- **content** — the fact itself, in plain prose
- **tags** — keywords for keyword-matching during retrieval
- **importance** — HIGH / MEDIUM / LOW, used as a weight in keyword scoring
- **embedding** — a numeric vector representation of the content (see
  [07-embeddings-retrieval.md](07-embeddings-retrieval.md))

---

## Memory extraction

After each narration, the extractor scans the output for facts worth
remembering: discoveries, NPC introductions, revealed lore, plot developments,
and character progression events. Low-signal events (generic combat, moving
between rooms) are filtered out.

```mermaid
flowchart LR
    NO[Narration output] --> Filter{High-signal\nevent?}
    Filter -->|Yes| Extract[Extract fact\nas MemoryEntry]
    Filter -->|No| Discard[Discard\nno storage cost]
    Extract --> Store[(Vector Store)]
```

---

## Retrieval

On each turn, the retrieval engine queries all stored entries and scores them
against the current context. The top-5 entries by score are injected into
the prompt.

```mermaid
flowchart TD
    Q[Query: scene + action text] --> SE[Semantic scorer\ncosine similarity vs stored vectors]
    Q --> KE[Keyword scorer\nword + tag overlap]

    SE --> SS[Semantic score × 0.7]
    KE --> KS[Keyword score × 0.3]

    SS --> FS[Final score per entry]
    KS --> FS

    FS --> Rank[Rank all entries by score]
    Rank --> Top5[Return top 5]
```

The full scoring formula:

```
finalScore = semanticScore × 0.7 + keywordScore × 0.3
```

Semantic score is computed via cosine similarity between the query embedding
and the entry embedding. Keyword score measures word and tag overlap, weighted
by the entry's importance level.

See [07-embeddings-retrieval.md](07-embeddings-retrieval.md) for how embeddings
and scoring work in detail.

---

## Why no vector database yet

The current implementation uses a linear scan: every query scores every entry.
This is intentional:

- **Dataset size is small** — a typical play session produces tens to low
  hundreds of entries. Linear scan on 200 entries takes microseconds.
- **Educational value** — understanding how retrieval actually works (dot
  products, cosine similarity, scoring functions) matters more at this stage
  than query throughput.
- **Mechanics stay visible** — with a vector DB, retrieval becomes a black box.
  Here, every step of the scoring pipeline is inspectable.

When the dataset grows beyond a few thousand entries, SQLite-Vec or a similar
embedded vector index would become the right tool. That migration is documented
as a future consideration — not yet needed.

---

## Observability

The project includes a built-in lore inspector and prompt inspector for
debugging retrieval quality:

- **Lore inspector** — view all stored memory entries, their scores, and
  which ones were retrieved for the last turn
- **Prompt inspector** — view the full assembled prompt before it is sent
  to the model, including which lore entries were injected
- **Clipboard export** — copy the full prompt or lore list for external analysis
