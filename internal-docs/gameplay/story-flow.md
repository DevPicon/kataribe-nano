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

## Player Action Model

Kataribe Nano uses a hybrid player action model:

- Structured action type for deterministic gameplay.
- Raw player input for narrative flexibility.

This lets the UI support quick action chips and custom text at the same time.

The MVP action type list should include:

- Attack
- Inspect
- Talk
- Use Item
- Cast Spell
- Sneak
- Custom

The `PlayerAction` model should include:

- `type`: one of the structured action types.
- `rawInput`: the exact text written by the player.
- `target`: optional target such as creature, object, place, NPC, or unknown.
- `metadata`: optional extension point only if needed later.

Why this model:

- The deterministic engine needs a structured action type.
- The narrator needs the raw text to preserve player intent.
- The UI supports both quick action chips and custom text.
- Fully raw text is too ambiguous for the resolver.
- Fully structured actions are too rigid for an AI-assisted RPG.

The resolver should use the structured type as the first gameplay signal and
may use raw input as supporting context. The narrator should receive the raw
input so player phrasing can survive into the narrated outcome.

For the MVP deterministic resolver, the structured type maps to mechanics as
follows:

- Attack -> Strength check, DC 12
- Inspect -> Wisdom check, DC 11
- Talk -> Charisma check, DC 10
- Cast Spell -> class-based spellcasting check, DC 13
- Sneak -> Dexterity check, DC 14
- Use Item -> no dice check
- Custom -> no dice check

Spellcasting checks use class-based modifiers:

- Charisma for Bard, Paladin, Sorcerer, and Warlock
- Wisdom for Cleric, Druid, and Ranger
- Intelligence for Wizard and Psion
- Intelligence fallback for other classes or missing class data

When `Use Item` or `Custom` does not require a check, the resolver returns an
explicit deterministic mechanical summary without consulting narration or model
logic.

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

Between step 5 and step 6, prompt assembly should remain a deterministic shared
boundary. The prompt builder should assemble only the small-context inputs
needed for narration and must not require the full transcript or any future RAG
source.

For Task 009, prompt assembly must include:

- System rules
- Character state
- Current scene
- Player action
- Resolved dice/result data
- Short recap
- Output rules

Task 009 should support multiple prompt formats for experimentation with local
on-device narration:

- `MARKDOWN_SECTIONS`
- `XML_TAGS`
- `JSON_BLOCK`

`MARKDOWN_SECTIONS` is the default because it is readable, easy to debug, and
likely the safest baseline for small on-device models. `XML_TAGS` is an
experimental option for stronger section boundaries. `JSON_BLOCK` is an
experimental option for more explicit structure, but it may bias the model
toward JSON-shaped outputs or be more brittle.

Prompt assembly must preserve the player's raw input exactly as written so the
narrator can keep the user's phrasing intact while still relying on resolved
mechanical facts from the engine.

## Engine and Model Responsibilities

The model narrates.

The deterministic game engine resolves:

- Dice rolls
- Success and failure
- Stat checks
- Progression
- Other mechanical outcomes

The model must never be the authority for game rules.

For Task 006, this means the resolver may return mechanical summaries and dice
entries, but it must not generate prose narration, prompts, persistence data,
or model-facing decisions beyond resolved facts.

## UI Notes

The MVP should present the story in a mostly text-based layout with a modern
mobile frame and terminal-inspired fantasy styling.

The interface should make it easy to distinguish:

- Story narration
- Player input
- System or engine output
- Dice results
