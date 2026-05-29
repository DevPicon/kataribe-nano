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

## Relationship to the Story UI

The story log should remain conversational, but dice output should be visually
separated from the main narration stream enough that players can understand:

- What was rolled
- Why it was rolled
- What the outcome was

## Future Notes

The exact dice formulas, advantage rules, and modifier system can be refined
later, but the MVP must preserve deterministic, inspectable resolution from day
one.
