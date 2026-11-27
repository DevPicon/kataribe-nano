# Narration fidelity — active work

Stories: [Narration 10](../../development/increments/narration-10-fidelity.md).
The corpus was frozen in 8b97d51 before native inference. The prompt correction is 6079386. Six calibration outputs are retained verbatim, including failures. Held-out evaluation has not been run or used to tune these changes.

The native capture passed in 35.171 s; the manual semantic audit does not pass the goal. A prompt alone still permits activated runes, use of an unheld key and omission of a granted key. Known-answer usefulness also regressed in one recall.

Separate source-memory fixes now record attack-check outcomes rather than inventing defeat. An application-owned versioned migration corrects only the exact historical producer shape in SQLite, preserving IDs/scope, backing up original payloads and invalidating vectors atomically. Backups do not enter retrieval; delete/clear remove them. Generic native tests contrast old/new vector directions, verify rollback/receipt/retry and forbid campaign changes. Raw custom requests without engine events no longer enter recap, and actual custom travel summarizes its authorized destination.

Verification of the memory correction: 497 host tests (shared 389, impl 84, mocks 4, runtime 20), Android assembly, shared iOS device/simulator compilation and Kotlin quality passed. These checks do not establish delivered narrative fidelity; the output boundary remains to implement and validate.

## Still required for the full goal

- Implement the common output-plan validator/renderer and observable repair/rejection. Do not display arbitrary model effect prose or silently bypass validation on native paths. Keep useful variation and all legitimate engine effects.
- Test every current effect combination, malformed/unknown/foreign plan references, required-event omissions, language realization and retry without reroll/history duplication. Audit delivered output separately from raw model output.
- Re-run the six calibration cases against the new boundary, then run the 21 still-held-out cases without changing their corpus. Keep failure evidence and report both validity and usefulness.
- Validate the application-owned combat correction with real embeddings on mobile in addition to the native SQLite host tests; verify original backup, campaign preservation and corrected recall. Recheck iOS integration and delivered UI, keeping simulator and physical evidence distinct.
- Keep the goal active until these delivered-behavior requirements are met; current prompt-only calibration explicitly fails them.
