# Context memory benchmark

Measures how much RAM Gemma 4 E2B needs when `maxNumTokens` grows from the current 4,096 tokens to
8,192 (x2) and 12,288 (x3). The app does not set `maxNumTokens`, so it runs with LiteRT-LM's default
of 4,096. The limit covers input and output together. This model file supports up to 32,000.

## What is measured

| Figure | Meaning |
| --- | --- |
| Private memory | `RssAnon + RssShmem + VmSwap` from `/proc/self/status`: memory the kernel cannot simply drop |
| File memory | `RssFile`: mapped model and cache pages, which the kernel can drop and read again |
| Peak | Highest private memory, sampled every 50 ms during the whole run |

Compare **private memory**. Total PSS or RSS also counts mapped model pages, which vary with memory
pressure and hide the effect of the context limit.

Each sample records memory after loading, after a turn of about 1,000 tokens (the size of a real
Kataribe turn), and with the context almost full. The last one is the worst case.

## Why the figures can be trusted

- Every sample runs in a new process. A discarded warm-up pass prepares the runtime cache per limit.
- The order of limits rotates between rounds, so heat or background load does not always hit the same one.
- The test sends an oversized input first and requires the runtime error to name the expected limit.
- It then requires `getTokenCount()` to show that the context really was filled.
- The script checks the model SHA-256 and stops if any sample fails.
- The result can be compared with theory. The key/value cache in this model file stores 9,216 bytes per
  token (8-bit), so one copy takes 36 MiB at 4,096 tokens, 72 MiB at 8,192 and 108 MiB at 12,288.

## Run it

Use a separate QA package, so the installed game and its saves are not touched. The model goes to a
shared test folder and needs about 2.6 GB of free space, plus about 0.8 GB of runtime cache per limit.

```sh
QA=dev.picon.mobile.ondevice.kataribenano.qa
./gradlew -PqaApplicationId=$QA :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest
adb -s SERIAL install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
adb -s SERIAL install -r androidApp/build/outputs/apk/androidTest/debug/androidApp-debug-androidTest.apk
adb -s SERIAL shell mkdir -p /data/local/tmp/kataribe-bench
adb -s SERIAL push gemma-4-E2B-it.litertlm /data/local/tmp/kataribe-bench/

python3 scripts/benchmark-context-memory.py --serial SERIAL --out OUTPUT_DIRECTORY
```

`--limits` and `--runs` change the limits (default `4096,8192,12288`) and the repetitions (default 3).
To test another turn size, run the instrumentation directly with `-e typicalTokens N`.
The script writes `results.json` with every sample and `summary.md` with medians and ranges.

On a phone, close other apps, keep it unlocked and charging, and let it cool down before starting.

To clean up:

```sh
adb -s SERIAL uninstall dev.picon.mobile.ondevice.kataribenano.qa.test
adb -s SERIAL uninstall dev.picon.mobile.ondevice.kataribenano.qa
adb -s SERIAL shell rm -r /data/local/tmp/kataribe-bench
```

## Results: Android emulator, 2026-12-21

API 36 arm64 emulator, 4 GB RAM, CPU, three runs per limit. Private memory in MiB, median. Repeated
runs differed by less than 3 MiB.

| Moment | 4,096 | 8,192 | 12,288 |
| --- | ---: | ---: | ---: |
| Loaded | 406 | 447 (+42) | 487 (+81) |
| Turn of about 1,000 tokens | 466 | 563 (+97) | 661 (+195) |
| Full context (also the peak) | 985 | 1,520 (+535) | 2,058 (+1,073) |

- After loading, each extra 4,096 tokens adds about 41 MiB. The key/value cache accounts for 36 MiB.
- The large cost appears once one input exceeds the model's 1,024-token processing block. With a turn of
  only 1,521 tokens, private memory already reached 984 MiB at 4,096 and 2,057 MiB at 12,288
  (one run each). It depends on the configured limit, not on how full the context is.
- The benchmark process itself uses about 148 MiB before loading the model; it is included above.
- At 12,288 the 4 GB emulator moved up to 454 MiB to swap.

Evidence: [summary](context-memory-2026-12-21/summary.md), [samples](context-memory-2026-12-21/results.json)
and [1,500-token check](context-memory-2026-12-21/turn-1500-tokens.json). A physical phone has not been
measured yet.

## Limits of the method

- Only the narrator is loaded. The interface, EmbeddingGemma and SQLite add memory in the real app.
- It calls LiteRT-LM directly with the production settings plus `maxNumTokens`. If the production engine
  settings change, update the test too.
- Emulator runs compare limits against each other. They do not predict phone timings or whether Android
  will close the app under memory pressure.
- iOS is not covered.
