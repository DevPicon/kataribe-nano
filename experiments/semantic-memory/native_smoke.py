#!/usr/bin/env python3
"""Build own SQLite+vec C core for host, iOS device/simulator; Android when NDK supplied."""

import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import urllib.request
import zipfile

SOURCES = [
    (
        "sqlite.zip",
        "https://sqlite.org/2026/sqlite-amalgamation-3540100.zip",
        "sha3_256",
        "92281c86e2957f9b9305890f9ac04204caa7b677cc868dc326d942689df28e30",
        {"sqlite3.c", "sqlite3.h", "sqlite3ext.h"},
    ),
    (
        "vec.zip",
        "https://github.com/asg017/sqlite-vec/releases/download/v0.1.9/sqlite-vec-0.1.9-amalgamation.zip",
        "sha256",
        "b87cdda12112657ba5ab8842f0088a4090982eaf41f22b2bd6d495b81765a8c9",
        {"sqlite-vec.c", "sqlite-vec.h"},
    ),
]


def run(command):
    result = subprocess.run([str(x) for x in command], capture_output=True, text=True)
    if result.returncode:
        raise RuntimeError(result.stderr)


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--output", type=Path, required=True)
    p.add_argument("--ndk", type=Path)
    a = p.parse_args()
    a.output.mkdir(parents=True, exist_ok=True)
    source = a.output / "source"
    source.mkdir(exist_ok=True)
    for name, url, algorithm, expected, wanted in SOURCES:
        archive = a.output / name
        if not archive.exists():
            urllib.request.urlretrieve(url, archive)
        with archive.open("rb") as stream:
            actual = hashlib.file_digest(stream, algorithm).hexdigest()
        if actual != expected:
            raise ValueError(f"Source integrity mismatch: {name}")
        found = set()
        with zipfile.ZipFile(archive) as z:
            for member in z.namelist():
                basename = Path(member).name
                if basename in wanted:
                    (source / basename).write_bytes(z.read(member))
                    found.add(basename)
        if found != wanted:
            raise ValueError("Missing amalgamation files")
    flags = [
        "-O2",
        "-DSQLITE_CORE",
        "-DSQLITE_ENABLE_FTS5",
        "-DSQLITE_THREADSAFE=1",
        "-I",
        source,
    ]
    smoke = Path(__file__).with_name("native_smoke.c")
    host = a.output / "host-smoke"
    run(
        [
            "xcrun",
            "clang",
            *flags,
            source / "sqlite3.c",
            source / "sqlite-vec.c",
            smoke,
            "-o",
            host,
        ]
    )
    host_result = json.loads(subprocess.check_output([str(host)], text=True))
    report = {
        "host_execution": host_result,
        "targets": {},
        "sources": [
            {k: v for k, v in zip(["archive", "url", "algorithm", "digest"], s[:4])}
            for s in SOURCES
        ],
        "limitations": [
            "C core build/link only; no KMP driver, app distribution, code signing or physical-device execution",
            "Android 16 KB alignment does not validate every app library",
        ],
    }
    for sdk, target in [
        ("iphoneos", "arm64-apple-ios18.5"),
        ("iphonesimulator", "arm64-apple-ios18.5-simulator"),
    ]:
        sdk_path = subprocess.check_output(
            ["xcrun", "--sdk", sdk, "--show-sdk-path"], text=True
        ).strip()
        objects = []
        for filename in ["sqlite3.c", "sqlite-vec.c"]:
            obj = a.output / f"{sdk}-{filename}.o"
            objects.append(obj)
            run(
                [
                    "xcrun",
                    "clang",
                    "-isysroot",
                    sdk_path,
                    "-target",
                    target,
                    *flags,
                    "-c",
                    source / filename,
                    "-o",
                    obj,
                ]
            )
        archive = a.output / f"{sdk}-sqlite-vec.a"
        run(["xcrun", "ar", "rcs", archive, *objects])
        run(
            [
                "xcrun",
                "clang",
                "-isysroot",
                sdk_path,
                "-target",
                target,
                *flags,
                smoke,
                archive,
                "-o",
                a.output / f"{sdk}-link-smoke",
            ]
        )
        report["targets"][sdk] = {
            "compiled": True,
            "linked": True,
            "executed": False,
            "sdk": sdk_path,
            "target": target,
            "archive_bytes": archive.stat().st_size,
        }
    if a.ndk:
        toolchain = a.ndk / "toolchains/llvm/prebuilt/darwin-x86_64/bin"
        cc = toolchain / "aarch64-linux-android24-clang"
        output = a.output / "libkataribe_sqlite_vec.so"
        run(
            [
                cc,
                *flags,
                "-fPIC",
                "-shared",
                "-Wl,-z,max-page-size=16384",
                source / "sqlite3.c",
                source / "sqlite-vec.c",
                "-lm",
                "-o",
                output,
            ]
        )
        headers = subprocess.check_output(
            [str(toolchain / "llvm-readelf"), "-lW", str(output)], text=True
        )
        loads = [
            line.split()[-1]
            for line in headers.splitlines()
            if line.strip().startswith("LOAD")
        ]
        if not loads or any(int(v, 16) < 16384 for v in loads):
            raise ValueError("ELF alignment below 16KB")
        report["targets"]["android-arm64"] = {
            "compiled": True,
            "executed": False,
            "ndk": str(a.ndk),
            "load_alignments": loads,
            "bytes": output.stat().st_size,
        }
    else:
        report["targets"]["android-arm64"] = {
            "compiled": False,
            "reason": "NDK not supplied",
        }
    (a.output / "native-report.json").write_text(json.dumps(report, indent=2))
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
