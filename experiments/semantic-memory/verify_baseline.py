#!/usr/bin/env python3
"""Regenerate golden vectors from actual application Kotlin, without Gradle changes."""

import argparse
import json
from pathlib import Path
import subprocess
import tempfile

p = argparse.ArgumentParser()
p.add_argument("--repository", type=Path, required=True)
a = p.parse_args()
base = (
    a.repository
    / "shared/src/commonMain/kotlin/dev/picon/mobile/ondevice/kataribenano/memory/engine"
)
parts = [
    "import kotlin.math.sqrt",
    "data class EmbeddingVector(val values: List<Float>)",
    "interface EmbeddingStrategy { fun computeFor(text: String): EmbeddingVector }",
]
for name in ["MemoryTokenizer.kt", "DeterministicEmbeddingStrategy.kt"]:
    parts.append(
        "\n".join(
            line
            for line in (base / name).read_text().splitlines()
            if not line.startswith(("package ", "import "))
        )
    )
parts.append("""fun main() {
val inputs = listOf("Seraphine", "Spoke with Commander Vael in Iron Keep.", "acción y corazón", "the and was", "Seraphine Seraphine")
println(inputs.joinToString(prefix="{",postfix="}") { text -> "\\\"$text\\\":" + DeterministicEmbeddingStrategy().computeFor(text).values.joinToString(prefix="[",postfix="]") })
}""")
with tempfile.TemporaryDirectory() as tmp:
    source = Path(tmp) / "Golden.kt"
    source.write_text("\n".join(parts))
    jar = Path(tmp) / "golden.jar"
    subprocess.run(
        ["kotlinc", str(source), "-include-runtime", "-d", str(jar)], check=True
    )
    actual = json.loads(subprocess.check_output(["java", "-jar", str(jar)], text=True))
    expected = json.loads(Path(__file__).with_name("baseline-golden.json").read_text())
    if actual != expected:
        raise AssertionError(
            "Kotlin baseline changed; review fixture and benchmark port"
        )
    print("PASS: golden vectors match current Kotlin sources")
