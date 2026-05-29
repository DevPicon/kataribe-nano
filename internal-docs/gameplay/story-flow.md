# Story Flow

## Interaction Model

The story interface should behave like a conversation or chat log.

The player reads narrative output, enters an action, then receives the next
story response as a continuation of that log.

This structure supports:

- Mobile readability
- Strong alignment with text-first MVP goals
- Natural integration with local LLM narration

## Player Input

Player actions should be accepted through free text.

Quick actions may be offered as optional assistance, but they should not
replace free-form input.

Examples of quick action use:

- Suggesting common verbs such as inspect, talk, attack, or rest
- Offering contextual follow-up actions after narration
- Speeding up repeated interactions on mobile

## Story Loop

The main story loop should behave as follows:

1. Show the current scene and relevant recent context.
2. Allow the player to enter a free-text action.
3. Determine whether the action requires deterministic resolution.
4. Run dice or rule checks in the engine when needed.
5. Provide structured resolution results to the model.
6. Ask the model to narrate the resolved outcome.
7. Append the narrative result to the chat log.
8. Update current story state and recap.

## Engine and Model Responsibilities

The model narrates.

The deterministic game engine resolves:

- Dice rolls
- Success and failure
- Stat checks
- Progression
- Other mechanical outcomes

The model must never be the authority for game rules.

## UI Notes

The MVP should present the story in a mostly text-based layout with a modern
mobile frame and terminal-inspired fantasy styling.

The interface should make it easy to distinguish:

- Story narration
- Player input
- System or engine output
- Dice results
