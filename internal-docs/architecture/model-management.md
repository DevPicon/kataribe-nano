# Model Management

## Default MVP Model

Name:
Gemma 4 E2B (LiteRT-LM CPU)

Source:
Hugging Face LiteRT community model

URL:
https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/0cf3bf1bda4b23e529296ca85ea8ba97807e027c/gemma-4-E2B-it.litertlm

Local filename:
gemma-4-E2B-it.litertlm

Format:
.litertlm

Engine:
LiteRT-LM

Backend preference:
CPU

Expected size bytes (authoritative descriptor):
2,588,147,712 (about 2.59 GB / 2.41 GiB)

SHA-256:
181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c

Default context length:
4096

Supports streaming:
true in model metadata; the current Android adapter is non-streaming and the
iOS bridge has no MVP first-token measurement.

Supports speculative decoding:
true

Requires prompt template formatting:
false

## MVP Rules

- Default model URLs must name a full commit hash, never a branch such as
  `main`. Changing the revision, size or SHA-256 is a model change and needs its
  own validation.
- The default model should be treated as metadata, not hardcoded across the
  codebase.
- Model setup should eventually read from a single source of truth.
- Start Game must remain disabled until a compatible model is downloaded,
  verified, and loaded.
- SHA-256 validation should be used when possible.
- The model file must not be committed to Git.
- Downloaded model files must remain ignored by `.gitignore`.
- Custom model URLs are future scope, not MVP phase 1.
- Android and iOS integrations must consume the same shared model metadata
  where possible, while keeping platform-specific loading code isolated.

## Related Tasks

This documentation supports:

- Task 013 — Model Setup Mock Flow
- Task 018 — Android LiteRT-LM Integration
- Task 019 — iOS LiteRT-LM Integration
- Task 021A — Android Model Download Flow
- Task 022A — iOS Model Download Flow
