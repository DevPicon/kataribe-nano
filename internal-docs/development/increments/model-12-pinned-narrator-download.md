# Model 12 — Pinned narrator download

Date: 2026-12-27. Base: `e781b75`.
User objective: new installs can prepare the narrator model again.
Status: implemented; not checked with a full download on a device.

## Problem

- The narrator URL pointed to `resolve/main`. On 2026-12-14 the file on `main` was replaced (2,481,831,936 bytes, SHA-256 `3bbd6af6…`). The app expects 2,588,147,712 bytes and SHA-256 `18193810…`, so it downloads the whole file and then rejects it.
- On iOS, a rejected file stays on disk and DOWNLOAD MODEL skips the network whenever a file exists. The button is enabled but cannot recover; only DELETE MODEL does.

## User stories and acceptance

| Story | Acceptance |
| --- | --- |
| M12-1 As a new player, I can download a narrator model the app accepts. | The URL names a fixed revision whose published size and SHA-256 equal the descriptor. Size, SHA-256 and model version do not change. |
| M12-2 As a maintainer, I cannot ship a default model URL that can change under the app. | A shared test fails when a default model URL does not name a full commit hash, `resolve/main` included. |
| M12-3 As a player with the wrong file on disk, retrying the download recovers. | On Android and iOS, DOWNLOAD MODEL replaces a file whose size is not the expected one. A file with the expected size, or of a model without a known size, is not downloaded again on iOS. |

## Decisions and limits

- Same pattern as `EmbeddingGemma2.URL`, which already names a revision.
- Moving to the new file on `main` is a model change and needs its own validation.
- The iOS check compares size only. A file with the right size and wrong contents still needs DELETE MODEL; hashing 2.6 GB before every download request is not worth it.
- A pinned revision still depends on the publisher keeping it available.

## What a player with the wrong file sees

- LOAD MODEL fails with "A model setup error occurred. Tap SCAN DEVICE to retry verification, or DELETE MODEL to remove and re-download." The message does not say that the file is the wrong one.
- On Android the download verifies itself, so the same error appears right after it. DOWNLOAD MODEL then replaces the file. The old file stays until the new one is complete, so both need space (about 5.1 GB); DELETE MODEL first avoids that.
- On iOS the error appears on LOAD MODEL. Before this increment DOWNLOAD MODEL returned to "on device" without downloading, and loading failed again. Now it replaces the file, with the same space need.
- Recovery needs an app version with the pinned URL. Versions already installed keep downloading the file on `main`.

## Validation

Run on 2026-12-27:

- HEAD request to the pinned URL: 2,588,147,712 bytes, SHA-256 `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`. The file on `main` is still the 2,481,831,936-byte one.
- Before the fix, the URL test and both new iOS downloader tests failed. The Android replacement test already passed.
- `./quality-kotlin verify` and `./quality-kotlin test`: passed. Shared tests: 416 on the Android host and 372 on the iOS Simulator, zero failures.
- Not run: the real 2.6 GB download, and preparing the model on a phone or emulator.
