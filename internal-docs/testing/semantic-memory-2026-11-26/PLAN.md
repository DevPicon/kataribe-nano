# Semantic memory device evaluation

User stories: Memory 09. Native: Galaxy S25, LiteRT-LM 0.20.0 CPU, pinned text model.
v1 (scene-enriched query) was run first. Calibrated threshold 0.76280254: evaluation recall 7/12, false positives 1/12; legacy recall 9/12, false positives 9/12.
This does not meet the goal of preserving useful recall while improving precision. Keep the evidence.

v2 hypothesis: use the player's raw action for semantic embedding; preserve target/scene-expanded text for legacy retrieval.
The v2 36-case fixture is fixed before native inference. Calibration selects the threshold without evaluation inputs.
Only two authored facts exist. The query corpus is manually labeled and cannot establish product-wide quality.
No model-generated facts, invented richer documents or altered narrative rules are used.

## v2 observation

Galaxy S25 native test passed in 23.057 s. Calibration-only selected threshold: 0.6871511.
Evaluation (12 positive, 12 negative): semantic recall 12/12 and false positives 2/12; legacy recall 11/12 and false positives 9/12.
This is an improvement on the fixture, not proof of a population false-positive rate or universal multilingual recall.
No test query text or fact was edited after the v2 native run. The v1 failed hypothesis remains available.
The app policy will use the calibration-selected threshold; evaluation was not used to select it.
