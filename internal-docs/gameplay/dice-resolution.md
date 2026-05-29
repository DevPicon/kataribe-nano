# Dice Resolution

## Core Rule

Dice and mechanical outcomes must be resolved by the deterministic game engine.

The model may narrate consequences, tension, and flavor, but it must not
decide:

- Dice outcomes
- Success or failure
- Stat values
- Progression results

## Visibility

Dice results must always be visible to the player.

The UI should include a dedicated visual area for dice display so that
mechanical outcomes remain clear and auditable.

This area can remain visually simple in the MVP, but it should be treated as a
first-class part of the play experience rather than hidden in narration.

## MVP Resolution Flow

When an action requires a check:

1. The engine determines the required roll.
2. The engine performs the dice roll.
3. The engine resolves success, failure, and any direct mechanical effects.
4. The engine exposes the result to the UI.
5. The model receives the resolved facts and narrates the outcome.

## Task 006 Resolver Rules

The MVP deterministic action resolver uses an explicit action-to-stat mapping.

Check-based actions:

- Attack -> Strength modifier, DC 12
- Inspect -> Wisdom modifier, DC 11
- Talk -> Charisma modifier, DC 10
- Cast Spell -> class-based spellcasting modifier, DC 13
- Sneak -> Dexterity modifier, DC 14

Actions that do not trigger a dice check in the MVP:

- Use Item
- Custom

For non-check actions, the resolver returns an explicit deterministic mechanical
summary and success state without calling the dice engine.

## Stat Modifier Rule

The resolver derives ability modifiers from character stats using the standard
formula:

- modifier = floor((stat - 10) / 2)

If the character or required stat is missing, the resolver falls back to a
modifier of 0.

## Spellcasting Modifier Rule

Spellcasting checks use a documented class-based mapping:

- Charisma: Bard, Paladin, Sorcerer, Warlock
- Wisdom: Cleric, Druid, Ranger
- Intelligence: Wizard, Psion

If spellcasting is requested for a class outside those groups, or if no class is
available, the resolver falls back to Intelligence so the rule remains explicit
and deterministic.

## Relationship to the Story UI

The story log should remain conversational, but dice output should be visually
separated from the main narration stream enough that players can understand:

- What was rolled
- Why it was rolled
- What the outcome was

The resolver should emit a structured dice-result story entry whenever a check
occurs so the UI and narrator can consume the same engine-owned resolution data.

## Future Notes

The exact dice formulas, advantage rules, and modifier system can be refined
later, but the MVP must preserve deterministic, inspectable resolution from day
one.
