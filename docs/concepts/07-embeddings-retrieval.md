# Embeddings and Retrieval

To find relevant memories, the MVP measures lexical overlap between pieces of
text. It stores deterministic token vectors so cosine similarity can be used
alongside keyword scoring. These vectors are useful for a transparent offline
baseline, but they do not understand meaning or synonyms; a neural embedder is
future work.

---

## What is an embedding?

An embedding is a list of numbers (a vector). A neural embedding can represent
meaning, but Kataribe Nano's current deterministic vector represents hashed
normalized tokens. Texts with shared tokens tend to be close in mathematical
space; similar meaning alone does not guarantee a match.

```mermaid
flowchart LR
    T1["the innkeeper is a spy"] --> E1["[0.82, 0.14, 0.67, ...]"]
    T2["the tavernkeeper works for the guild"] --> E2["[0.79, 0.18, 0.71, ...]"]
    T3["the dragon hoards gold"] --> E3["[0.11, 0.93, 0.02, ...]"]

    E1 -->|similar vectors| Close([close in space])
    E2 --> Close
    E3 -->|distant vector| Far([far from E1, E2])
```

Texts that share normalized tokens tend to produce similar vectors. Texts that
use synonyms or paraphrases can still score low, which is an explicit MVP
limitation rather than semantic understanding.

---

## How similarity is measured: cosine similarity

The standard way to compare two vectors is **cosine similarity** — it measures
the angle between them, not the distance.

```mermaid
flowchart LR
    VA[Vector A\nquery embedding] --> CS[Cosine similarity\nA·B / |A||B|]
    VB[Vector B\nentry embedding] --> CS
    CS --> Score["Score: -1.0 to 1.0\n1.0 = identical direction\n0.0 = unrelated\n-1.0 = opposite"]
```

**Why cosine instead of Euclidean distance?**
Cosine similarity is scale-independent. It measures direction, not magnitude,
so it handles texts of different lengths without bias.

---

## Deterministic embeddings

Production RAG systems typically use a neural embedding model (a separate
transformer that converts text to vectors). Calling a neural embedder requires
either an API call or a second on-device model — both expensive.

Kataribe Nano uses **deterministic bag-of-words embeddings**:

```mermaid
flowchart TD
    Text["the innkeeper is a spy"] --> Tokenize[Tokenize\nsplit on whitespace + punctuation]
    Tokenize --> Filter[Remove stopwords\n'the', 'is', 'a' → removed]
    Filter --> Tokens["innkeeper · spy"]
    Tokens --> Hash[Hash each token\nto a vector index]
    Hash --> Vector[Sparse float vector\nindex 0–N\n1.0 where token present\n0.0 elsewhere]
    Vector --> L2[L2 normalize\n÷ vector magnitude]
    L2 --> Embedding[Final embedding]
```

Compared to neural embeddings:

| Property | Bag-of-words (ours) | Neural embedder |
|---|---|---|
| External API | None | Optional |
| Second on-device model | None | Required |
| Inference time | Microseconds | 100ms–1s |
| Semantic understanding | None; token overlap only | Deep semantic similarity |
| Reproducibility | Fully deterministic | Model-version dependent |

**Trade-off:** The deterministic vector is a lexical signal, not a semantic
embedding. It misses synonyms and paraphrases; the keyword signal adds exact
tag/word behavior but does not solve that limitation.

---

## Hybrid scoring

Kataribe Nano combines two signals into a single relevance score:

```mermaid
flowchart TD
    Query[Query text] --> QE[Embed query\nbag-of-words vector]
    Query --> QT[Tokenize query\nremove stopwords]

    Entry[Memory entry] --> EE[Stored embedding\n precomputed at write time]
    Entry --> ET[Entry tokens\ncontent + tags]
    Entry --> EI[Entry importance\nHIGH / MEDIUM / LOW]

    QE --> CS[Cosine similarity]
    EE --> CS
    CS --> SS[Semantic score]

    QT --> WO[Word overlap\nshared tokens ÷ query tokens]
    ET --> WO
    ET --> TO[Tag overlap × 0.5\nboosted by tags]
    WO --> KR[Raw keyword score]
    TO --> KR
    EI --> IW[Importance weight\nHIGH=1.0 MEDIUM=0.7 LOW=0.4]
    KR --> KS[Keyword score\n= raw × importance weight]
    IW --> KS

    SS --> FS["Final score\n= vector × 0.7 + keyword × 0.3"]
    KS --> FS

    FS --> Rank[Rank all entries]
    Rank --> Top5[Top 5 injected into prompt]
```

**The weights:**

```
finalScore = vectorScore × 0.7 + keywordScore × 0.3
```

The deterministic vector score currently dominates (0.7) because normalized
token overlap is stable and cheap. Keyword scoring (0.3) preserves explicit
tag and word matches. Neither signal should be described as semantic meaning.

---

## Why these weights?

The 70/30 split is an empirical starting point, not a derived constant. It is
an intentionally tunable lexical baseline until a real embedding model is
introduced and evaluated.

Task 041 Sub-task C will evaluate whether these weights produce good
narration quality across a real session. They are documented as tunable
parameters, not fixed values.

---

## End-to-end retrieval example

```mermaid
sequenceDiagram
    participant PB as Prompt Builder
    participant RE as Retrieval Engine
    participant VS as Vector Store

    PB->>RE: retrieve(query = "entering the tavern to find Aldric")
    RE->>RE: embed query → vector
    RE->>VS: load all entries
    VS-->>RE: [entry-001, entry-042, entry-099, ...]

    loop for each entry
        RE->>RE: cosine(query_vec, entry_vec) → vector score
        RE->>RE: word+tag overlap → keyword score
        RE->>RE: finalScore = sem×0.7 + kw×0.3
    end

    RE->>RE: sort by finalScore descending
    RE->>RE: take top 5
    RE-->>PB: [entry-042 "Aldric is a spy" score=0.91,\n entry-007 "tavern has a hidden room" score=0.74, ...]
```

The prompt builder receives the top-5 entries and injects them into the
`RETRIEVED LORE` section of the prompt. The model then has access to the
most relevant long-term facts for this specific turn.
