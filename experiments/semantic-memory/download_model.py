#!/usr/bin/env python3
"""Download data weights only; verify pinned bytes before atomic activation."""

import argparse
import hashlib
from pathlib import Path
import urllib.request
from experiment import MODEL

p = argparse.ArgumentParser()
p.add_argument("destination", type=Path)
a = p.parse_args()
a.destination.parent.mkdir(parents=True, exist_ok=True)
url = f"https://huggingface.co/{MODEL['repository']}/resolve/{MODEL['revision']}/{MODEL['file']}"
partial = a.destination.with_suffix(".partial")
try:
    with (
        urllib.request.urlopen(url, timeout=60) as remote,
        partial.open("wb") as target,
    ):
        total = 0
        digest = hashlib.sha256()
        while block := remote.read(1024 * 1024):
            total += len(block)
            if total > MODEL["size"]:
                raise ValueError("Download exceeds pinned size")
            digest.update(block)
            target.write(block)
    if total != MODEL["size"] or digest.hexdigest() != MODEL["sha256"]:
        raise ValueError("Checksum or size mismatch")
    partial.replace(a.destination)
    print(f"Verified {total} bytes SHA-256 {digest.hexdigest()}")
finally:
    partial.unlink(missing_ok=True)
