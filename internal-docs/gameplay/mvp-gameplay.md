# MVP Gameplay

## Overview

Kataribe Nano is an MVP-first offline RPG experiment.

The primary goal of the MVP is to validate on-device inference using a
local LiteRT-LM compatible model inside a playable deterministic game loop.

The MVP should optimize for:

- Offline execution
- Fast iteration on the internal game loop
- Clear separation between engine decisions and model narration
- Minimal persistence requirements
- Low implementation complexity

The MVP should not be blocked by advanced memory systems, large content
pipelines, or broad world simulation.

## MVP Product Focus

The MVP exists to prove that the following loop works well on-device:

1. The player reads the current scene.
2. The player enters an action.
3. The engine resolves any required dice or rule checks.
4. The model narrates the outcome using engine-provided facts.
5. The game updates recap and current story state.

If this loop feels coherent, readable, and stable on-device, the MVP is
successful even if the world, content, and UI remain intentionally simple.

## MVP World Assumptions

- The player controls one character.
- The setting is generic fantasy.
- The game uses a D&D-like mental model for stats, classes, equipment, and spells.
- Class setup should rely on preset packages rather than open-ended build complexity.

## UI Direction

The visual direction is hybrid:

- Modern mobile UI structure
- Terminal-inspired fantasy aesthetics

For the MVP, the UI can remain mostly text-based because the priority is
validating inference quality and the internal game loop rather than visual polish.

## Scope Boundaries

In scope for the MVP:

- Character creation
- Narrative scene progression
- Visible dice-based resolution
- Out-of-game preparation
- Session recap
- Inventory and stat tracking
- Basic downtime or level-up progression

Out of scope unless needed to validate the core loop:

- Rich world simulation
- Complex party management
- Persistent world memory systems
- Full vector database integration
- Large lore authoring pipelines
