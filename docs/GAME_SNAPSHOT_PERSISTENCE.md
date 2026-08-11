# Durable GameSnapshot persistence

Task 044 introduces a versioned, platform-neutral snapshot envelope for the production
`GameSnapshotStore`. The store persists only the state of the last fully completed turn; a
failed or cancelled narration never replaces the previous durable value.

## Format and compatibility

The current envelope is JSON with `schemaVersion: 1` and a DTO graph under `snapshot`. The
domain model is deliberately not annotated with serialization concerns. This keeps the gameplay
model stable while making migrations explicit in `GameSnapshotSerialization.kt`.

Loading is fail-safe:

- no file: return `null` and report `MISSING`;
- malformed JSON or invalid domain data: return `null` and report `CORRUPT`;
- a future schema version: return `null` and report `UNSUPPORTED_VERSION`;
- storage failures: return `null` and report `IO_ERROR`.

The existing valid file is never deleted as part of these recovery paths. A future migration can
read an older envelope and write the next version atomically; unsupported future versions remain
untouched so a newer app can recover them.

## Platform adapters

- Android uses the app-private `filesDir/kataribe_game_snapshot.json` path.
- iOS uses the app's Application Support directory and the same filename.

Both adapters write a temporary file in the same directory, flush it, and atomically replace the
target. Clearing a campaign deletes the snapshot and its temporary file; recap state is part of
the snapshot and is therefore cleared together with the campaign.

The model binary, vector database, and cloud backup data are not embedded in this file.

## Verification

`FileBackedGameSnapshotStoreTest` covers complete round-trips, corrupt input, unsupported versions,
and clear/delete behavior using an in-memory persistence fake. The Kotlin quality contract and
Android host tests pass locally with `./quality-kotlin verify` and `./quality-kotlin test`.

Physical kill/relaunch evidence remains a release-validation step for each identified device; the
adapter and common mapping are covered here, while the iOS build may still depend on local
SwiftPM/CoreSimulator availability.
