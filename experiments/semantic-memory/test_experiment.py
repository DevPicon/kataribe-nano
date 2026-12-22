import hashlib
import json
from pathlib import Path
import tempfile
import unittest

import numpy as np
from corpus import build, fingerprint
from experiment import (
    Store,
    baseline_embedding,
    cosine,
    metrics,
    normalized,
    recipe,
    threshold,
    tokens,
)


class ExperimentTest(unittest.TestCase):
    def test_corpus_counts_split_and_reproducibility(self):
        facts, queries = build()
        self.assertEqual(len(facts), 1025)
        self.assertEqual(len(queries), 180)
        self.assertEqual(sum(q["split"] == "calibration" for q in queries), 60)
        self.assertEqual(sum(q["split"] == "evaluation" for q in queries), 120)
        self.assertEqual(sum(not q["relevant"] for q in queries), 30)
        cal = {r for q in queries if q["split"] == "calibration" for r in q["relevant"]}
        ev = {r for q in queries if q["split"] == "evaluation" for r in q["relevant"]}
        self.assertFalse(cal & ev)
        self.assertEqual(fingerprint(facts, queries), fingerprint(*build()))
        self.assertNotEqual(
            fingerprint(facts, queries), fingerprint(*build(content_mode="minimal"))
        )

    def test_baseline_tokenization_and_golden(self):
        self.assertEqual(
            tokens("The Seraphine Seraphine y acción"), ["seraphine", "acci"]
        )
        self.assertEqual(list(baseline_embedding("the and was")), list(np.zeros(64)))
        np.testing.assert_array_equal(
            baseline_embedding("Seraphine Seraphine"), baseline_embedding("Seraphine")
        )
        self.assertAlmostEqual(
            cosine(baseline_embedding("Seraphine"), baseline_embedding("Seraphine")),
            1.0,
            places=6,
        )
        self.assertEqual(cosine(np.zeros(64), np.ones(64)), 0.0)
        golden = json.loads(
            (Path(__file__).parent / "baseline-golden.json").read_text()
        )
        for text, expected in golden.items():
            np.testing.assert_allclose(
                baseline_embedding(text), expected, rtol=0, atol=1e-7
            )

    def test_metrics_and_abstention(self):
        m = metrics(
            [dict(relevant=[7], returned=[1, 7]), dict(relevant=[], returned=[3])]
        )
        self.assertEqual(m["recall_at_5"], 1)
        self.assertEqual(m["mrr_at_5"], 0.5)
        self.assertAlmostEqual(m["ndcg_at_5"], 1 / np.log2(3))
        self.assertEqual(m["false_positive_rate"], 1)
        cut = threshold(
            [
                dict(relevant=[1], ids=[1], confidence=0.9),
                dict(relevant=[], ids=[2], confidence=0.8),
            ]
        )
        self.assertEqual(cut, 0.9)

    def test_recipe_and_dimension_normalization(self):
        self.assertEqual(
            recipe(" hi ", True, "model-card"), "task: search result | query: hi"
        )
        self.assertNotEqual(
            recipe("hi", True, "model-card"), recipe("hi", True, "litert-guide")
        )
        self.assertAlmostEqual(
            float(np.linalg.norm(normalized(np.ones(768), 256))), 1.0
        )

    def test_sqlite_transactions_isolation_delete_and_stale_index(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "index.sqlite"
            store = Store(path, 2, "profile-v1")
            fact = dict(id=1, campaign="main", text="Seraphine heals poison")
            with store.db:
                store.put(fact, [1, 0])
                for fid in range(2, 72):
                    store.put(dict(fact, id=fid, campaign="foreign"), [1, 0])
            self.assertEqual(store.vector([1, 0], "main"), [(1, 1.0)])
            self.assertEqual([r[0] for r in store.lexical("Seraphine", "main")], [1])
            with self.assertRaises(RuntimeError):
                with store.db:
                    store.delete(1)
                    raise RuntimeError("interrupt transaction")
            store.close()
            store = Store(path, 2, "profile-v1")
            self.assertEqual(
                store.db.execute("SELECT count(*) FROM facts").fetchone()[0], 71
            )
            with self.assertRaises(ValueError):
                Store(path, 2, "profile-v2-same-dimensions")
            with store.db:
                changed = dict(fact, text="Seraphine now guards the archive")
                store.put(changed, [0, 1])
                old_hash = hashlib.sha256(fact["text"].encode()).hexdigest()
                self.assertFalse(store.publish_if_current(fact, old_hash, [1, 0]))
                store.delete(1)
                self.assertFalse(
                    store.publish_if_current(
                        changed,
                        hashlib.sha256(changed["text"].encode()).hexdigest(),
                        [0, 1],
                    )
                )
            self.assertEqual(store.vector([1, 0], "main"), [])
            self.assertEqual(store.lexical("Seraphine", "main"), [])
            store.close()


if __name__ == "__main__":
    unittest.main()
