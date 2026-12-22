# Localization and language settings

> Since 2026-12-22 the game is released in English only. The stories below describe the localization
> that remains in the code but is not offered. See
> [Inventory 11](../development/increments/inventory-11-use-item.md).

## User stories

### US-050A — Localized product vocabulary

As a player, I want the visible app vocabulary to be available in English, Spanish,
and Brazilian Portuguese so that the command shell is understandable in my preferred
language.

**Definition of done:** the shared UI reads labels and guidance through one locale
catalog; missing keys fall back to English; model and gameplay state remain unchanged.

**Scope:** app shell, main menu, Settings, character creation, model lifecycle, and
gameplay controls. Narration output is handled separately by the prompt language rule.

**Tests:** catalog coverage for all supported languages, English fallback for unknown
keys, and a UI state test proving localization does not change readiness or gameplay
eligibility.

### US-050B — Per-app language selection

As a player, I want Settings to follow the system language by default or override it
for this app with EN, ES, or PT-BR, so that changing the device language is not
required.

**Definition of done:** the selection survives process recreation, exposes the
effective language to shared UI and narration prompts, and labels the active choice.

**Scope:** `System default`, `English`, `Español`, and `Português (Brasil)` only. The
choice is app-local; it does not change the device language or persisted story data.

**Tests:** system-locale resolution, durable store round-trip, prompt language rule,
and state-driven Settings selection behavior.

## Out of scope

- Translating model-generated story history that has already been persisted.
- Adding a remote translation service or network dependency.
- Store metadata, legal text, or screenshots (tracked by Task 049C and release work).
