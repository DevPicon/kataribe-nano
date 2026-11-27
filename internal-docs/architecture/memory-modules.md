# Memory module boundaries

Date: 2026-11-26. First extraction preserves package names and persisted data formats.

- `:memory:api`: memory value types and embedding/retrieval/store interfaces. No Compose, platform runtime, app domain or test-double dependency.
- `:memory:impl`: deterministic retrieval, similarity and the legacy JSON/in-memory stores. Depends only on api and serialization.
- `:memory:mocks`: fake embedding strategy. Referenced only from test configurations.
- `:shared`: game-specific extraction, app composition and platform file storage. It depends on api/impl; the app domain is not moved into generic memory.

Tests move with the code they own, in commonTest. Integration/game tests remain in shared.
A separate `test` module is deferred until multiple concrete backends consume common conformance fixtures.
This avoids putting all tests in one module or introducing empty modules to satisfy a naming pattern.
The semantic backend will depend on the same api boundary; native libraries must stay outside api and mocks.

## First extraction verification

468 host tests pass across shared (380), impl (84) and mocks (4).
Android debug and shared iOS Simulator arm64 compilation pass.
ktlint/Detekt pass; existing ktlint entries moved with file paths without adding new suppressions.
The quality wrapper includes memory sources and all module test tasks.
This is a behavior-preserving extraction, not activation of semantic inference or SQLite.
