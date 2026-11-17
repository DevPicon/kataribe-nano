#!/usr/bin/env python3
"""Isolated host experiment. No imports from or writes to gameplay state."""

import argparse
import hashlib
import importlib.metadata
import json
import math
import os
from pathlib import Path
import platform
import re
import resource
import sqlite3
import struct
import time

import numpy as np
import sqlite_vec
from corpus import build, fingerprint

MODEL = {
    "repository": "litert-community/embeddinggemma-2-text-270m-litert-lm",
    "revision": "9be6e8b90982095dc05c2bd162e4b954ee4dbac7",
    "file": "embeddinggemma-2-text-270m.litertlm",
    "sha256": "2d079ee2f6f066b1f368e8d7c819f55214eaef1d0513b312321901f30ab286fb",
    "size": 164626432,
}
STOP = set(
    "the and was are for has had its but not this with from have that into will been were did can said also than then them they their she him his her our who one out all there when about".split()
)


def tokens(text):
    # Ordered distinct tokens: Kotlin Set preserves insertion order.
    return list(
        dict.fromkeys(
            t
            for t in re.split("[^a-z0-9]+", text.lower())
            if len(t) >= 3 and t not in STOP
        )
    )


def int32(value):
    return (value + 2**31) % 2**32 - 2**31


def kotlin_hash(text):
    value = 0
    for unit in struct.unpack(
        "<" + "H" * (len(text.encode("utf-16-le")) // 2), text.encode("utf-16-le")
    ):
        value = int32(31 * value + unit)
    return value


def baseline_embedding(text):
    result = np.zeros(64, dtype=np.float32)
    for token in tokens(text):
        hashed = kotlin_hash(token)
        for d in range(64):
            mixed = int32(hashed ^ int32(d * 1664525 + 1013904223))
            result[d] = np.float32(
                result[d] + np.clip(np.float32(mixed) / np.float32(2**31 - 1), -1, 1)
            )
    magnitude = np.float32(0)
    for v in result:
        magnitude = np.float32(magnitude + np.float32(v * v))
    magnitude = np.sqrt(magnitude)
    return result if magnitude < 1e-10 else result / magnitude


def cosine(a, b):
    dot = ma = mb = np.float32(0)
    for x, y in zip(a, b):
        dot = np.float32(dot + np.float32(x * y))
        ma = np.float32(ma + np.float32(x * x))
        mb = np.float32(mb + np.float32(y * y))
    denominator = np.float32(np.sqrt(ma) * np.sqrt(mb))
    return 0.0 if denominator < 1e-10 else float(np.clip(dot / denominator, -1, 1))


def baseline(facts, query, vectors):
    text = " ".join(x for x in [query["text"], query["entity"], query["scene"]] if x)
    ts = set(tokens(text))
    vector = baseline_embedding(text)
    rows = []
    for f in facts:
        if f["campaign"] != query["campaign"]:
            continue
        overlap = len(ts.intersection(tokens(f["text"]))) + 0.5 * len(
            ts.intersection(t for tag in f["tags"] for t in tokens(tag))
        )
        score = (
            0.7 * max(0.0, cosine(vector, vectors[f["id"]]))
            + 0.3 * overlap * f["importance"]
        )
        if score > 0:
            rows.append((f["id"], score))
    # Insertion ordering matches the baseline map for exact ties.
    return sorted(rows, key=lambda row: -row[1])[:50]


def fts_query(text):
    parts = re.findall(r"[^\W_]+", text, flags=re.UNICODE)
    return " OR ".join('"' + p.replace('"', '""') + '"' for p in parts)


class Store:
    def __init__(self, path, dimensions, profile):
        self.db = sqlite3.connect(path)
        self.db.enable_load_extension(True)
        sqlite_vec.load(self.db)
        self.db.enable_load_extension(False)
        self.dimensions = dimensions
        self.db.execute("PRAGMA journal_mode=WAL")
        self.db.execute(
            "CREATE TABLE IF NOT EXISTS profile(id TEXT PRIMARY KEY, dimensions INTEGER)"
        )
        existing = self.db.execute("SELECT id,dimensions FROM profile").fetchall()
        if existing and existing != [(profile, dimensions)]:
            self.db.close()
            raise ValueError(
                "Incompatible profile: rebuild separately, never overwrite facts"
            )
        self.db.execute(
            "INSERT OR IGNORE INTO profile VALUES (?,?)", (profile, dimensions)
        )
        self.db.execute(
            "CREATE TABLE IF NOT EXISTS facts(id INTEGER PRIMARY KEY,campaign TEXT,text TEXT,content_hash TEXT)"
        )
        self.db.execute(
            'CREATE VIRTUAL TABLE IF NOT EXISTS lexical USING fts5(text, tokenize="unicode61 remove_diacritics 2")'
        )
        self.db.execute(
            f"CREATE VIRTUAL TABLE IF NOT EXISTS vectors USING vec0(embedding float[{dimensions}] distance_metric=cosine, campaign text partition key)"
        )
        self.db.commit()

    def put(self, fact, vector):
        vector = np.asarray(vector, dtype=np.float32)
        if (
            vector.shape != (self.dimensions,)
            or not np.isfinite(vector).all()
            or np.linalg.norm(vector) < 1e-10
        ):
            raise ValueError("Invalid vector")
        fid = fact["id"]
        self.db.execute("DELETE FROM lexical WHERE rowid=?", (fid,))
        self.db.execute("DELETE FROM vectors WHERE rowid=?", (fid,))
        self.db.execute(
            "INSERT OR REPLACE INTO facts VALUES (?,?,?,?)",
            (
                fid,
                fact["campaign"],
                fact["text"],
                hashlib.sha256(fact["text"].encode()).hexdigest(),
            ),
        )
        self.db.execute(
            "INSERT INTO lexical(rowid,text) VALUES (?,?)", (fid, fact["text"])
        )
        self.db.execute(
            "INSERT INTO vectors(rowid,embedding,campaign) VALUES (?,?,?)",
            (fid, vector.tobytes(), fact["campaign"]),
        )

    def delete(self, fid):
        for table in ["vectors", "lexical", "facts"]:
            self.db.execute(f"DELETE FROM {table} WHERE rowid=?", (fid,))

    def publish_if_current(self, fact, expected_hash, vector):
        row = self.db.execute(
            "SELECT content_hash FROM facts WHERE id=?", (fact["id"],)
        ).fetchone()
        if row != (expected_hash,):
            return False
        self.put(fact, vector)
        return True

    def lexical(self, text, campaign):
        match = fts_query(text)
        if not match:
            return []
        return [
            (r[0], -r[1])
            for r in self.db.execute(
                "SELECT lexical.rowid,bm25(lexical) AS rank FROM lexical JOIN facts ON facts.id=lexical.rowid WHERE lexical MATCH ? AND facts.campaign=? ORDER BY rank,lexical.rowid LIMIT 50",
                (match, campaign),
            )
        ]

    def vector(self, embedding, campaign):
        return [
            (r[0], 1 - r[1])
            for r in self.db.execute(
                "SELECT rowid,distance FROM vectors WHERE embedding MATCH ? AND k=50 AND campaign=? ORDER BY distance",
                (np.asarray(embedding, dtype=np.float32).tobytes(), campaign),
            )
        ]

    def close(self):
        self.db.execute("PRAGMA wal_checkpoint(TRUNCATE)")
        self.db.close()


def rrf(lexical, vector):
    scores = {}
    for ranking in [lexical, vector]:
        for rank, (fid, _) in enumerate(ranking, 1):
            scores[fid] = scores.get(fid, 0) + 1 / (60 + rank)
    return sorted(scores.items(), key=lambda row: (-row[1], row[0]))


def metrics(records):
    answerable = [r for r in records if r["relevant"]]
    negative = [r for r in records if not r["relevant"]]

    def rank(r):
        return next(
            (i for i, fid in enumerate(r["returned"], 1) if fid in r["relevant"]), None
        )

    return {
        "queries": len(records),
        "answerable": len(answerable),
        "unanswerable": len(negative),
        "recall_at_5": sum(
            bool(set(r["returned"]) & set(r["relevant"])) for r in answerable
        )
        / len(answerable)
        if answerable
        else None,
        "mrr_at_5": sum(1 / rank(r) if rank(r) else 0 for r in answerable)
        / len(answerable)
        if answerable
        else None,
        "ndcg_at_5": sum(
            1 / math.log2(rank(r) + 1) if rank(r) else 0 for r in answerable
        )
        / len(answerable)
        if answerable
        else None,
        "false_positive_rate": sum(bool(r["returned"]) for r in negative)
        / len(negative)
        if negative
        else None,
    }


def threshold(calibration):
    # Maximize positive Recall@5 subject to calibration unanswerable FPR <= .05.
    # This small sample permits no false positive; evaluation remains untouched.
    best = (float("inf"), -1.0)
    for value in sorted({r["confidence"] for r in calibration} | {float("inf")}):
        scored = [
            dict(r, returned=r["ids"][:5] if r["confidence"] >= value else [])
            for r in calibration
        ]
        m = metrics(scored)
        if m["false_positive_rate"] <= 0.05 and m["recall_at_5"] > best[1]:
            best = (value, m["recall_at_5"])
    return best[0]


def recipe(text, query, mode):
    if mode == "model-card":
        return (
            "task: search result | query: " if query else "title: none | text: "
        ) + text.strip()
    return (
        "task: search query | text: " if query else "task: search result | text: "
    ) + text.strip()


def encode(engine, texts, cache_path, profile):
    cached = {}
    if cache_path.exists():
        loaded = json.loads(cache_path.read_text())
        if loaded["profile"] != profile:
            raise ValueError("Cache profile mismatch")
        cached = loaded["vectors"]
    timings = []
    import litert_lm

    for index, text in enumerate(dict.fromkeys(texts)):
        if text in cached:
            continue
        start = time.perf_counter()
        v = np.asarray(
            engine.compute_embedding(
                text, litert_lm.EmbeddingOptions(normalize=True, output_size=768)
            ).embedding,
            dtype=np.float32,
        )
        timings.append((time.perf_counter() - start) * 1000)
        if (
            v.shape != (768,)
            or not np.isfinite(v).all()
            or abs(float(np.linalg.norm(v)) - 1) > 0.001
        ):
            raise ValueError("Model output invalid")
        cached[text] = v.tolist()
        if index % 100 == 0:
            cache_path.write_text(json.dumps({"profile": profile, "vectors": cached}))
            print(f"embedded {index + 1}/{len(set(texts))}", flush=True)
    cache_path.write_text(json.dumps({"profile": profile, "vectors": cached}))
    return {s: np.asarray(cached[s], dtype=np.float32) for s in texts}, timings


def normalized(v, dimensions):
    result = np.asarray(v[:dimensions], dtype=np.float32)
    return result / np.linalg.norm(result)


def percentiles(values):
    return (
        {
            "n": len(values),
            "p50_ms": float(np.percentile(values, 50)),
            "p95_ms": float(np.percentile(values, 95)),
        }
        if values
        else {"n": 0, "cached": True}
    )


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--model", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--size", type=int, default=1000)
    parser.add_argument("--content", choices=["minimal", "rich"], default="minimal")
    parser.add_argument(
        "--recipe", choices=["model-card", "litert-guide"], default="model-card"
    )
    parser.add_argument("--dimensions", type=int, nargs="+", default=[256, 768])
    args = parser.parse_args()
    if any(d not in [128, 256, 512, 768] for d in args.dimensions):
        parser.error("Unsupported dimensions")
    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / "runtime-cache").mkdir(exist_ok=True)
    digest = hashlib.file_digest(args.model.open("rb"), "sha256").hexdigest()
    if digest != MODEL["sha256"] or args.model.stat().st_size != MODEL["size"]:
        raise ValueError("Untrusted model bytes")
    facts, queries = build(args.size, args.content)
    (args.output / "corpus.json").write_text(
        json.dumps({"facts": facts, "queries": queries}, ensure_ascii=False, indent=2)
    )
    # Real model calls; no placeholder semantic results.
    import litert_lm

    start = time.perf_counter()
    engine = litert_lm.EmbeddingEngine(
        str(args.model),
        backend=litert_lm.Backend.CPU(),
        cache_dir=str(args.output / "runtime-cache"),
    )
    load_ms = (time.perf_counter() - start) * 1000
    profile = dict(
        MODEL,
        recipe=args.recipe,
        output=768,
        runtime=importlib.metadata.version("litert-lm"),
        backend="CPU",
        normalization="L2",
    )
    doc_texts = [recipe(f["text"], False, args.recipe) for f in facts]
    query_texts = [recipe(q["text"], True, args.recipe) for q in queries]
    embeddings, embed_ms = encode(
        engine, doc_texts + query_texts, args.output / "embeddings.json", profile
    )
    # Explicit uncached inference for honest warm timing even on a repeated cache-backed run.
    query_times = []
    for text in query_texts[:30]:
        start = time.perf_counter()
        engine.compute_embedding(
            text, litert_lm.EmbeddingOptions(normalize=True, output_size=768)
        )
        query_times.append((time.perf_counter() - start) * 1000)
    engine.close()
    baseline_vectors = {f["id"]: baseline_embedding(f["text"]) for f in facts}
    methods = {"hash-current": [], "hash-calibrated": [], "fts5": []}
    latencies = {"hash-current": [], "fts5": []}
    sizes = {}
    distance_error = {}
    stores = {}
    vectors = {}
    for d in args.dimensions:
        path = args.output / f"index-{d}.sqlite"
        if path.exists():
            raise ValueError(
                "Output index already exists: choose a new output directory"
            )
        stores[d] = Store(
            path, d, json.dumps(dict(profile, dimensions=d), sort_keys=True)
        )
        vectors[d] = [normalized(embeddings[t], d) for t in doc_texts]
        with stores[d].db:
            for f, v in zip(facts, vectors[d]):
                stores[d].put(f, v)
        methods[f"vec-{d}"] = []
        methods[f"hybrid-{d}"] = []
        latencies[f"vec-{d}"] = []
        latencies[f"hybrid-{d}"] = []
    for q, qt in zip(queries, query_texts):
        start = time.perf_counter()
        b = baseline(facts, q, baseline_vectors)
        latencies["hash-current"].append((time.perf_counter() - start) * 1000)
        for name in ["hash-current", "hash-calibrated"]:
            methods[name].append(
                dict(
                    q,
                    ids=[x[0] for x in b if name != "hash-current" or x[1] >= 0.25],
                    confidence=b[0][1] if b else -1e30,
                )
            )
        start = time.perf_counter()
        lex = stores[args.dimensions[0]].lexical(q["text"], q["campaign"])
        latencies["fts5"].append((time.perf_counter() - start) * 1000)
        methods["fts5"].append(
            dict(q, ids=[x[0] for x in lex], confidence=lex[0][1] if lex else -1e30)
        )
        for d, store in stores.items():
            qv = normalized(embeddings[qt], d)
            start = time.perf_counter()
            v = store.vector(qv, q["campaign"])
            vector_ms = (time.perf_counter() - start) * 1000
            start = time.perf_counter()
            h = rrf(lex, v)
            fusion_ms = (time.perf_counter() - start) * 1000
            latencies[f"vec-{d}"].append(vector_ms)
            latencies[f"hybrid-{d}"].append(
                vector_ms + fusion_ms + latencies["fts5"][-1]
            )
            for name, rows in [(f"vec-{d}", v), (f"hybrid-{d}", h)]:
                # Hybrid uses vector confidence for abstention; RRF only sets order.
                methods[name].append(
                    dict(
                        q, ids=[r[0] for r in rows], confidence=v[0][1] if v else -1e30
                    )
                )
            if q == queries[0]:
                lookup = {f["id"]: vec for f, vec in zip(facts, vectors[d])}
                distance_error[d] = max(
                    abs(score - float(np.dot(qv, lookup[fid]))) for fid, score in v
                )
                if distance_error[d] > 0.0001:
                    raise ValueError(
                        "SQLite cosine disagrees with normalized dot product"
                    )
    report = {
        "scope": "host-only synthetic experiment; no mobile or gameplay quality claim",
        "model": profile,
        "source_commit": "cc4ee81",
        "runner_sha256": hashlib.sha256(Path(__file__).read_bytes()).hexdigest(),
        "corpus": {
            "sha256": fingerprint(facts, queries),
            "content": args.content,
            "main_facts": args.size,
            "foreign_facts": 25,
            "queries": len(queries),
            "synthetic": True,
        },
        "environment": {
            "platform": platform.platform(),
            "machine": platform.machine(),
            "logical_cpus": os.cpu_count(),
            "python": platform.python_version(),
            "sqlite": sqlite3.sqlite_version,
            "sqlite_vec": importlib.metadata.version("sqlite-vec"),
            "numpy": np.__version__,
        },
        "load_ms": load_ms,
        "embedding_calls": percentiles(embed_ms),
        "warm_embedding": percentiles(query_times),
        "sqlite_cosine_max_error": distance_error,
        "methods": {},
        "database_bytes": sizes,
        "limitations": [
            "No physical mobile validation or packaging",
            "No player-labelled corpus",
            "Minimal corpus Recall labels entity linkage only: paraphrased details are absent from source facts",
            "Hybrid abstention uses vector confidence",
            "Hash Float32 port verified separately against Kotlin; campaign wrapper added for all methods",
            "Memory is process peak RSS, not isolated runtime allocation",
            "Entity target is supplied only for exact queries; paraphrases use raw input + scene in current baseline",
            "Retrieval timing excludes model inference unless explicitly added; no end-to-end mobile latency",
        ],
    }
    traces = []
    for name, records in methods.items():
        cutoff = (
            0.25
            if name == "hash-current"
            else threshold([r for r in records if r["split"] == "calibration"])
        )
        scored = [
            dict(r, returned=r["ids"][:5] if r["confidence"] >= cutoff else [])
            for r in records
        ]
        for r in scored:
            if any(
                next(f for f in facts if f["id"] == fid)["campaign"] != r["campaign"]
                for fid in r["returned"]
            ):
                raise AssertionError("Campaign leakage")
        evaluation = [r for r in scored if r["split"] == "evaluation"]
        raw = [
            dict(r, returned=r["ids"][:5])
            for r in records
            if r["split"] == "evaluation"
        ]
        report["methods"][name] = {
            "threshold": cutoff if math.isfinite(cutoff) else "reject-all",
            "calibration": metrics([r for r in scored if r["split"] == "calibration"]),
            "evaluation": metrics(evaluation),
            "evaluation_without_abstention": metrics(raw),
            "by_language": {
                lang: metrics([r for r in evaluation if r["language"] == lang])
                for lang in ["en", "es", "pt-BR"]
            },
            "by_kind": {
                kind: metrics([r for r in evaluation if r["kind"] == kind])
                for kind in ["exact", "paraphrase", "unanswerable"]
            },
            "retrieval_timing": percentiles(
                latencies.get(name, latencies["hash-current"])
            ),
        }
        traces.extend(
            {
                "method": name,
                "query_id": r["id"],
                "split": r["split"],
                "confidence": r["confidence"],
                "relevant": r["relevant"],
                "returned": r["returned"],
            }
            for r in scored
        )
    (args.output / "query-trace.jsonl").write_text(
        "".join(json.dumps(r, ensure_ascii=False) + "\n" for r in traces)
    )
    for d, store in stores.items():
        if store.db.execute("PRAGMA integrity_check").fetchone() != ("ok",):
            raise AssertionError("Integrity check failed")
        store.close()
        sizes[d] = (args.output / f"index-{d}.sqlite").stat().st_size
    rss = resource.getrusage(resource.RUSAGE_SELF).ru_maxrss
    report["process_peak_rss_bytes"] = (
        rss if platform.system() == "Darwin" else rss * 1024
    )
    (args.output / "report.json").write_text(
        json.dumps(report, indent=2, allow_nan=False)
    )
    print(
        json.dumps(
            {name: value["evaluation"] for name, value in report["methods"].items()},
            indent=2,
        ),
        flush=True,
    )


if __name__ == "__main__":
    main()
