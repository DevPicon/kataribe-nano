#!/usr/bin/env python3
"""Build one namespaced SQLite+sqlite-vec core. Download only checksum-pinned sources."""
import argparse
import hashlib
import platform
from pathlib import Path
import re
import subprocess
import urllib.request
import zipfile

SOURCES = [
    ("sqlite.zip", "https://sqlite.org/2026/sqlite-amalgamation-3540100.zip", "sha3_256",
     "92281c86e2957f9b9305890f9ac04204caa7b677cc868dc326d942689df28e30",
     {"sqlite3.c", "sqlite3.h", "sqlite3ext.h"}),
    ("vec.zip", "https://github.com/asg017/sqlite-vec/releases/download/v0.1.9/sqlite-vec-0.1.9-amalgamation.zip", "sha256",
     "b87cdda12112657ba5ab8842f0088a4090982eaf41f22b2bd6d495b81765a8c9",
     {"sqlite-vec.c", "sqlite-vec.h"}),
]

def run(*args):
    subprocess.run([str(a) for a in args], check=True)

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--target", choices=["android", "host", "iosArm64", "iosSimulatorArm64"], required=True)
    parser.add_argument("--ndk", type=Path)
    args = parser.parse_args()
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=True)
    source = output / "source"
    source.mkdir(exist_ok=True)
    for name, url, algorithm, expected, wanted in SOURCES:
        archive = output / name
        if not archive.exists():
            partial = archive.with_suffix(".partial")
            urllib.request.urlretrieve(url, partial)
            partial.replace(archive)
        if hashlib.new(algorithm, archive.read_bytes()).hexdigest() != expected:
            raise ValueError("Checksum mismatch: " + name)
        with zipfile.ZipFile(archive) as content:
            for member in content.namelist():
                filename = Path(member).name
                if filename in wanted:
                    (source / filename).write_bytes(content.read(member))
    # Avoid interposition/collision with the platform SQLite or any other framework's core.
    symbols = set(re.findall(r"\bsqlite3\w*\b", (source / "sqlite3.h").read_text()))
    symbols.add("sqlite3_vec_init")
    prefix = source / "namespace.h"
    prefix.write_text("".join(f"#define {s} km_{s}\n" for s in sorted(symbols)))
    native = Path(__file__).parent
    flags = ["-O2", "-fPIC", "-fvisibility=hidden", "-DSQLITE_CORE",
             "-DSQLITE_ENABLE_FTS5", "-DSQLITE_ENABLE_COLUMN_METADATA", "-DSQLITE_THREADSAFE=1", "-DSQLITE_DQS=0",
             "-include", prefix, "-I", source, "-I", native]
    inputs = [source / "sqlite3.c", source / "sqlite-vec.c", native / "memory_sqlite.c"]
    if args.target == "android":
        if not args.ndk:
            raise ValueError("--ndk is required for Android")
        host_tag = {"Darwin": "darwin-x86_64", "Linux": "linux-x86_64"}.get(platform.system())
        if host_tag is None:
            raise ValueError("Native builds currently support macOS and Linux hosts")
        toolchain = args.ndk / "toolchains/llvm/prebuilt" / host_tag / "bin"
        for abi, triple in [("arm64-v8a", "aarch64-linux-android24"), ("x86_64", "x86_64-linux-android24")]:
            dest = output / "jniLibs" / abi / "libkataribe_memory.so"
            dest.parent.mkdir(parents=True, exist_ok=True)
            run(toolchain / (triple + "-clang"), *flags, "-DKM_JNI", *inputs,
                "-shared", "-Wl,-z,max-page-size=16384", "-lm", "-o", dest)
    elif args.target == "host":
        settings = subprocess.run(["java", "-XshowSettings:properties", "-version"], capture_output=True, text=True, check=True)
        java = Path(re.search(r"java.home = (.+)", settings.stderr).group(1).strip())
        system = platform.system()
        if system == "Darwin":
            compiler, platform_include, linker, library = ["xcrun", "clang"], "darwin", "-dynamiclib", "libkataribe_memory.dylib"
        elif system == "Linux":
            compiler, platform_include, linker, library = ["cc"], "linux", "-shared", "libkataribe_memory.so"
        else:
            raise ValueError("Native host tests currently support macOS and Linux")
        run(*compiler, *flags, "-DKM_JNI", "-I", java / "include",
            "-I", java / "include" / platform_include, *inputs, linker, "-pthread", "-lm", "-o", output / library)
    else:
        sdk = "iphoneos" if args.target == "iosArm64" else "iphonesimulator"
        triple = "arm64-apple-ios15.0" + ("" if sdk == "iphoneos" else "-simulator")
        sdk_path = subprocess.check_output(["xcrun", "--sdk", sdk, "--show-sdk-path"], text=True).strip()
        objects = []
        for index, src in enumerate(inputs):
            obj = output / f"{index}.o"
            run("xcrun", "clang", "-isysroot", sdk_path, "-target", triple, *flags, "-c", src, "-o", obj)
            objects.append(obj)
        run("xcrun", "ar", "rcs", output / "libkataribe_memory.a", *objects)
    print("Built", args.target, "SQLite 3.54.1 + sqlite-vec 0.1.9")

if __name__ == "__main__":
    main()
