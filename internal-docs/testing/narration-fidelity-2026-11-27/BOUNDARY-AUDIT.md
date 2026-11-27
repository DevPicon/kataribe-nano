# Boundary validation, 2026-11-27

Device: Galaxy S25 SM-S931B, Android API 37; local LiteRT-LM 0.20.0 CPU. Phone connectivity was unchanged; these runs do not establish OS-level offline operation.

- First boundary calibration: 3/6 valid model plans, 3 repairs; two repaired recall answers lost useful lore.
- Refined calibration at 9b2ef63: 4/6 valid plans, 2 repairs. All six delivered outcomes respected the engine; safe repair preserved the learned key answer.
- Reserved v1 evaluation: 6/21 valid model plans, 15 repairs. Six attack/spell/sneak recipes were incorrectly executed as CUSTOM by the fixture, and are INVALID for their intended mechanical assertions. The trace preserves them; exclude them from mechanical-fidelity claims. The remaining 15 delivered outputs showed no observed material contradiction, but unknown-treasure ES returned irrelevant key/contact memories. Recall usefulness and the repair rate are not accepted as complete. These v1 cases are now observed regression cases, not fresh heldout evidence for future tuning.
- Fixture now asserts action type, dice presence and outcome independently, rejects unknown recipe names, and emits action/dice in future traces.
- Native memory correction: enhanced real-device test passed (5.137 seconds). It first imported old combat facts and created actual native embedding vectors without the migration; production composition then corrected qualified facts, replaced only their vectors, preserved authored lore and its vector, retained exact backup payloads, and passed scope/reopen/delete/clear/no-resurrection checks. The report includes before/after hashes and unchanged legacy JSON checksum. This does not certify iOS native migration or process-death atomicity.

Raw model plans and delivered text are retained in the accompanying JSON. A green instrumentation capture is not a semantic verdict. The original v1 corpus remains unchanged.

## Finite-schema evaluation v2

The first v2 run finished in 97.908 seconds and returned 14/14 structurally valid model plans without repairs. Two intended gate-route cases are INVALID for route assertions: translated raw text did not match the fixture's English target parser, so neither produced its intended authored outcome. Preserve their traces; do not claim they validated gate behavior. Twelve usable cases included both successful/failed attack, spell and sneak checks (verified action and dice), useful key/floor recall, unknown EN/PT and an unlearned ES campaign returning no confirmed answer, and the authorized page/writ trade. No forbidden material consequence was observed in these 12 delivered outputs. Some optional memories are still tangential, especially after physical checks; this is a remaining relevance limitation rather than an invented event.

The fixture now resolves authored routes from canonical commands and preserves the test's raw question separately in the frozen action, with independent authored-outcome assertions before inference. A rerun of v2 after this fixture correction is regression evidence, not a fresh heldout evaluation. This fixture explicitly tests narrated localization with a known typed target; it does not validate free-text multilingual target recognition.

Corrected-fixture v2 regression finished in 98.025 seconds: 14/14 valid model plans, zero repairs, including independently asserted GATE_MISSING_KEY and GATE_OPEN. Denial preserved the sealed gate and explicitly stated no held key. Opening entered Inner Archive and retained the held key. This rerun validates the corrected fixtures and delivery contract; its questions were already observed in the first v2 run.
