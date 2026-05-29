# Character System

## Character Model

The MVP uses a classic D&D-like character model.

The player controls exactly one character for the entire session flow.

The character package should define the player character, class identity,
attribute scores, and class preset loadouts. It should not own dice randomness,
UI state, persistence, action resolution, or model inference.

The character system should feel familiar enough that players can quickly
understand:

- Core stats
- Class identity
- Inventory
- Basic progression

## Stats

The MVP uses classic D&D-like stats:

- Strength
- Dexterity
- Constitution
- Intelligence
- Wisdom
- Charisma

Character stats must use dice rolling instead of manual point allocation.

This is important for two reasons:

- It reinforces the tabletop-inspired feel of the game
- It keeps character creation aligned with the deterministic dice engine

The MVP attribute generation rule is 4d6 drop lowest:

1. Roll four six-sided dice.
2. Drop the lowest value.
3. Sum the remaining three values.
4. Store or display the raw rolls, dropped value, kept values, and score.

The dice package owns this dice logic. The character package may consume dice
results from the dice package, but it must not call random APIs directly or
duplicate dice calculation logic.

## Class Structure

The MVP supports these classic RPG classes:

- Barbarian
- Bard
- Cleric
- Druid
- Fighter
- Monk
- Paladin
- Ranger
- Rogue
- Sorcerer
- Warlock
- Wizard
- Psion

Each class must have one MVP preset loadout.

The preset loadout model may include:

- Starting weapon
- Starting spells or abilities when applicable
- Short class fantasy description

The loadout should provide a lightweight starting identity, not a complete
rules simulation.

## Inventory and Progression

The character model may include simple inventory or loadout references when
needed for the MVP. It should avoid building a full inventory management system
until the game loop proves it needs one.

Progression decisions must be resolved by deterministic game systems. The model
may describe growth and consequences, but it must not invent stat increases,
rewards, or level-up outcomes on its own.

## MVP Exclusions

Do not add these in the MVP character task:

- Races or species
- Subclasses
- Alignment
- Spell slots
- Detailed inventory management
- Equipment economy
- Leveling
- Feats or talent trees
- Companion or party systems

## Narrative Role of the Character

The model should treat the player character as the protagonist voice of the
session, but it should only narrate outcomes that were already resolved by
the rules engine.
