# Android authored-memory QA, 2026-11-22 (Santiago)

Scope: isolated QA package based on `cb13540`, Samsung Galaxy S25
(SM-S931B), Android 16, CPU, LiteRT-LM 0.15.0, Gemma 4 E2B.
The normal app and its save were not used. Wi-Fi stayed on; this was
not a second airplane-mode inference check. Vault Antechamber was
the only playable scene on this revision.

| Check | Observation |
| --- | --- |
| Acquisition | Both facts persisted after successful Talk; one failed roll preceded each acquisition. |
| Retrieval | 4/4 matched questions ranked the correct authored fact first, before and after restart. The other authored fact also appeared in all four result lists. |
| Controls | No authored hits before learning, for the lantern question, or on either question in the replacement campaign. The replacement started with empty recap; former records remained stored. |
| Player-facing narration | The warning was verbalized at acquisition. The model invented a key location in acquisition prose and did not state that the key opens the gate in either direct follow-up. The invention was not stored as an authored fact. |
| Inference | 14 completed turns (12 planned, two failed Talk rolls); no blanks. Full-response median 8.651 s, range 5.667–11.353 s; prompts 1,899–2,404 characters. |
| Setup | SHA-256 5.603 s, first model load 4.676 s; load after app restart with verification cache 1.089 s. |

Lore Debug showed retrieval order, not the full on-device prompt. Code
and the matching host regression support prompt inclusion, but prompt
body was not captured in this run. The earlier 6.364 s device median used
different inputs and revision, so it is not a controlled regression
comparison. Neither run measured time to first token.

Takeaway: retrieval rank is not a guarantee that a player receives the
clue. Deliver deterministic confirmed facts separately from narration;
evaluate precision and false positives against a broader labeled
multi-scene corpus before claiming product readiness.
