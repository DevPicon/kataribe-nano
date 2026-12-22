#!/usr/bin/env python3
"""Compare Gemma's RAM use across LiteRT-LM context limits on one Android device.

Every sample runs in a fresh process. The first pass per limit only warms the
runtime cache and is discarded; the order of limits rotates between rounds.
The QA package must already be installed. See
internal-docs/testing/context-memory-benchmark.md.
"""

import argparse
import datetime
import json
import pathlib
import statistics
import subprocess
import sys

MODEL_SHA256 = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c"
TEST_CLASS = "dev.picon.mobile.ondevice.kataribenano.ContextMemoryBenchmarkTest"
REPORT = "files/context-memory.json"
MIB = 1024


def adb(serial, *command, check=True):
    result = subprocess.run(["adb", "-s", serial, *command], capture_output=True, text=True)
    if check and result.returncode:
        sys.exit(f"adb {' '.join(command)} failed: {result.stderr or result.stdout}")
    return result.stdout.strip()


def sample(args, limit):
    package = args.package
    adb(args.serial, "shell", "am", "force-stop", package)
    adb(args.serial, "shell", "run-as", package, "rm", "-f", REPORT)
    output = adb(
        args.serial, "shell", "am", "instrument", "-w",
        "-e", "class", TEST_CLASS,
        "-e", "contextMemoryBenchmark", "true",
        "-e", "maxNumTokens", str(limit),
        "-e", "modelPath", args.device_model,
        f"{package}.test/androidx.test.runner.AndroidJUnitRunner",
    )
    if "OK (1 test)" not in output:
        sys.exit(f"Limit {limit} failed; no result was recorded:\n{output}")
    report = json.loads(adb(args.serial, "exec-out", "run-as", package, "cat", REPORT))
    if report["max_num_tokens"] != limit:
        sys.exit(f"Expected limit {limit}, got {report['max_num_tokens']}")
    return report


METRICS = {
    "Loaded": lambda r: r["loaded"]["private_kib"],
    "Typical turn (~1,000 tokens)": lambda r: r["typical_turn"]["private_kib"],
    "Full context": lambda r: r["full_context"]["private_kib"],
    "Peak": lambda r: r["peak_private_kib"],
}


def summarize(samples, limits):
    header = "| Private memory, MiB | " + " | ".join(f"{limit:,}" for limit in limits) + " |"
    lines = [header, "| --- |" + " ---: |" * len(limits)]
    for name, metric in METRICS.items():
        cells = []
        reference = None
        for limit in limits:
            values = [metric(s) / MIB for s in samples if s["max_num_tokens"] == limit]
            median = statistics.median(values)
            reference = median if reference is None else reference
            delta = "" if limit == limits[0] else f", {median - reference:+.0f}"
            cells.append(f"{median:.0f} ({min(values):.0f}–{max(values):.0f}{delta})")
        lines.append(f"| {name} | " + " | ".join(cells) + " |")
    timings = []
    for limit in limits:
        values = [s["full_context"]["turn_ms"] / 1000 for s in samples if s["max_num_tokens"] == limit]
        timings.append(f"{statistics.median(values):.1f}")
    lines.append("| Full-context turn, seconds | " + " | ".join(timings) + " |")
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--serial", required=True, help="device from `adb devices`")
    parser.add_argument("--package", default="dev.picon.mobile.ondevice.kataribenano.qa")
    parser.add_argument("--device-model", default="/data/local/tmp/kataribe-bench/gemma-4-E2B-it.litertlm")
    parser.add_argument("--limits", default="4096,8192,12288")
    parser.add_argument("--runs", type=int, default=3)
    parser.add_argument("--out", type=pathlib.Path, required=True, help="new directory for the evidence")
    args = parser.parse_args()
    limits = [int(value) for value in args.limits.split(",")]
    if args.runs < 1:
        parser.error("--runs must be at least 1")
    args.out.mkdir(parents=True, exist_ok=False)

    digest = adb(args.serial, "shell", "sha256sum", args.device_model).split()[0]
    if digest != MODEL_SHA256:
        sys.exit(f"Unexpected model checksum: {digest}")

    samples = []
    for limit in limits:
        print(f"warm-up {limit}", flush=True)
        sample(args, limit)
    for index in range(args.runs):
        shift = index % len(limits)
        for limit in limits[shift:] + limits[:shift]:
            result = sample(args, limit)
            result["round"] = index + 1
            samples.append(result)
            print(f"round {index + 1} limit {limit}: peak {result['peak_private_kib'] / MIB:.0f} MiB", flush=True)

    memory = adb(args.serial, "shell", "cat", "/proc/meminfo").splitlines()[0].split()[1]
    evidence = {
        "date": datetime.date.today().isoformat(),
        "device": samples[0]["device"],
        "android_api": samples[0]["android_api"],
        "device_ram_mib": int(memory) // MIB,
        "emulator": adb(args.serial, "shell", "getprop", "ro.kernel.qemu") == "1",
        "model_sha256": digest,
        "samples": samples,
    }
    table = summarize(samples, limits)
    (args.out / "results.json").write_text(json.dumps(evidence, indent=2) + "\n")
    (args.out / "summary.md").write_text(
        f"{evidence['device']}, API {evidence['android_api']}, {evidence['device_ram_mib']} MiB RAM, "
        f"{args.runs} runs. Median (min–max, change from {limits[0]:,}).\n\n{table}\n"
    )
    print(table)


if __name__ == "__main__":
    main()
