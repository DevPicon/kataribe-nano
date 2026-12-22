#!/usr/bin/env python3
"""Abrupt process exit tests of SQLite commit boundaries; not hardware power-loss testing."""

import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
from experiment import Store

p = argparse.ArgumentParser()
p.add_argument("--output", type=Path)
p.add_argument("--child", type=Path)
p.add_argument("--phase", choices=["before-commit", "after-commit", "after-delete"])
a = p.parse_args()
if a.child:
    s = Store(a.child, 2, "crash-v1")
    with s.db:
        s.put(dict(id=2, campaign="main", text="Vael guards the gate"), [0, 1])
        if a.phase == "before-commit":
            os._exit(17)
    if a.phase == "after-delete":
        with s.db:
            s.delete(2)
    os._exit(17)
if not a.output:
    p.error("--output required")
results = []
with tempfile.TemporaryDirectory() as tmp:
    for i in range(100):
        phase = ["before-commit", "after-commit", "after-delete"][i % 3]
        path = Path(tmp) / f"{i}.sqlite"
        s = Store(path, 2, "crash-v1")
        with s.db:
            s.put(dict(id=1, campaign="main", text="Seraphine heals poison"), [1, 0])
        s.close()
        completed = subprocess.run(
            [sys.executable, __file__, "--child", str(path), "--phase", phase],
            capture_output=True,
            text=True,
        )
        if completed.returncode != 17:
            raise RuntimeError(completed.stderr)
        s = Store(path, 2, "crash-v1")
        expected = [1, 2] if phase == "after-commit" else [1]
        for table in ["facts", "lexical", "vectors"]:
            actual = [
                r[0] for r in s.db.execute(f"SELECT rowid FROM {table} ORDER BY rowid")
            ]
            if actual != expected:
                raise AssertionError((phase, table, actual, expected))
        if s.db.execute("PRAGMA integrity_check").fetchone() != ("ok",):
            raise AssertionError("Integrity failed")
        # A live SQLite backup must reopen with the same vector profile and source records.
        import sqlite3

        backup = Path(tmp) / f"{i}-backup.sqlite"
        with sqlite3.connect(backup) as dest:
            s.db.backup(dest)
        s.close()
        restored = Store(backup, 2, "crash-v1")
        if [
            r[0] for r in restored.db.execute("SELECT id FROM facts ORDER BY id")
        ] != expected:
            raise AssertionError("Restore mismatch")
        if not restored.vector([1, 0], "main") or not restored.lexical(
            "poison", "main"
        ):
            raise AssertionError("Restored index missing")
        restored.close()
        results.append({"iteration": i, "phase": phase, "passed": True})
a.output.parent.mkdir(parents=True, exist_ok=True)
a.output.write_text(
    json.dumps(
        {
            "scope": "host process-exit and backup tests; not mobile lifecycle or flash durability",
            "runs": results,
        },
        indent=2,
    )
)
print("PASS: 100 abrupt exits and 100 backup restores")
