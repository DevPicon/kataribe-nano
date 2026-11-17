#!/usr/bin/env python3
"""Synthetic vector load test only; not semantic retrieval quality or mobile latency."""

import argparse
import json
from pathlib import Path
import sqlite3
import time
import numpy as np
from experiment import Store, percentiles

p = argparse.ArgumentParser()
p.add_argument("--output", type=Path, required=True)
p.add_argument("--sizes", type=int, nargs="+", default=[1000, 10000, 50000])
a = p.parse_args()
a.output.mkdir(parents=True, exist_ok=True)
report = {
    "scope": "host-only seeded random vectors; no embedding inference or relevance evaluation",
    "sqlite": sqlite3.sqlite_version,
    "runs": [],
}
for n in a.sizes:
    for dimensions in [256, 768]:
        path = a.output / f"{n}-{dimensions}.sqlite"
        if path.exists():
            raise ValueError("Choose fresh output directory")
        rng = np.random.default_rng(20261117)
        vectors = rng.normal(size=(n, dimensions)).astype(np.float32)
        vectors /= np.linalg.norm(vectors, axis=1)[:, None]
        store = Store(path, dimensions, f"scale-seed20261117-{dimensions}")
        start = time.perf_counter()
        with store.db:
            for i, v in enumerate(vectors):
                store.put(
                    dict(
                        id=i + 1,
                        campaign="main",
                        text=f"Citizen {i} records clay catalogue tile {i}.",
                    ),
                    v,
                )
        insert_ms = (time.perf_counter() - start) * 1000
        times = []
        for v in vectors[:100]:
            start = time.perf_counter()
            store.vector(v, "main")
            times.append((time.perf_counter() - start) * 1000)
        store.close()
        report["runs"].append(
            dict(
                main_facts=n,
                dimensions=dimensions,
                insert_ms=insert_ms,
                vector_query=percentiles(times),
                database_bytes=path.stat().st_size,
            )
        )
        print(n, dimensions, percentiles(times), flush=True)
(a.output / "scale-report.json").write_text(json.dumps(report, indent=2))
