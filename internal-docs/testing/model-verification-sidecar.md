# LiteRT-LM model verification sidecar

Task 042 adds a small sidecar next to each downloaded model:
`<modelFilename>.verify`. After a successful SHA-256 check, the app stores the expected digest,
file size, modification time in seconds, and verification timestamp. A warm `prepare()` skips
the expensive digest only when the sidecar is parseable and all three identity fields still match.

An absent, malformed, stale, or descriptor-mismatched sidecar silently falls back to the existing
full SHA-256 verification. A successful re-verification rewrites the sidecar atomically. Sidecar
write failures are diagnostic-only and never turn a valid model into an error. Deleting a model
also deletes its sidecar.

Android and iOS use the same plain-properties format and validation rules. Android tests cover
valid skip, missing/corrupt fallback, descriptor digest changes, file-size changes, mtime changes,
sidecar rewrite, and deletion. iOS has the mirrored test suite; native execution remains subject
to the local Kotlin/Native and SwiftPM toolchain availability.

The cache is an optimization, not integrity authority: any uncertain metadata causes a fresh
SHA-256 verification.
