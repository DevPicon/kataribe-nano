# MVP Development Plan

## Goal

The MVP goal is to validate the full offline game loop before optimizing
visuals or adding advanced memory and RAG features.

Core validation:

- Character creation
- Dice-based deterministic resolution
- Story screen
- Fake narrator first
- Local narrator abstraction
- Minimal persistence
- Later LiteRT-LM integration
- Later RAG/vector memory

The project should prove that a player can create a character, take actions,
see deterministic dice outcomes, receive narrated results, and resume a minimal
session without requiring cloud inference.

## Development Principles

- MVP-first.
- Small commitable tasks.
- Deterministic engine before LLM integration.
- Fake narrator before real model integration.
- Shared KMP logic first.
- Platform-specific inference isolated behind interfaces.
- Documentation updated when decisions change.

## Phases

### Phase 0 — Repository Baseline

Tasks:

- Ensure current generated KMP project is committed.
- Ensure .gitignore is correct.
- Ensure AGENT.md, GEMINI.md, CLAUDE.md are committed.
- Ensure internal documentation structure exists.
- Preserve the design system generated from Stitch.

Suggested commits:

- chore: initialize Kotlin Multiplatform project
- chore: update gitignore for local AI artifacts
- docs: add AI assistant guidance files
- docs: add development commit conventions
- docs(design): add arcane console design system

### Phase 1 — Game Core

Tasks:

- Add player character model.
- Add classic RPG class list:
  Barbarian, Bard, Cleric, Druid, Fighter, Monk, Paladin, Ranger, Rogue,
  Sorcerer, Warlock, Wizard, Psion.
- Add classic stats:
  Strength, Dexterity, Constitution, Intelligence, Wisdom, Charisma.
- Add dice engine.
- Implement 4d6 drop lowest for attribute generation.
- Add class preset loadouts.
- Add basic tests for dice behavior.

Suggested commits:

- feat(character): add basic character model
- feat(game): add dice rolling engine
- feat(character): add class preset loadouts
- test(game): add dice engine tests

### Phase 2 — UI MVP Without Real Model

Tasks:

- Add Arcane Console theme.
- Add base terminal-inspired components:
  TerminalButton, TerminalCard, TerminalInput, StatusBadge, DiceResultCard.
- Add navigation flow:
  Main Menu -> Model Setup -> Character Creation -> Story Screen.
- Add mock model readiness state.
- Keep Start Game disabled until model is ready.
- Add character creation screen with dice rolling.
- Add story screen with mock actions and fake resolution.

Suggested commits:

- feat(ui): add arcane console theme
- feat(ui): add terminal components
- feat(navigation): add main game flow
- feat(character): add character creation screen
- feat(game): add story screen mock

### Phase 3 — Deterministic Game Loop

Tasks:

- Add PlayerAction model.
- Add Scene model.
- Add SceneResolutionRequest.
- Add SceneResolutionResult.
- Implement action resolver.
- Use d20 + relevant modifier.
- Track success/failure using difficulty class.
- Show visible dice resolution.
- Append player action, dice result, and narrative result to the story log.

Suggested commits:

- feat(game): add scene resolution model
- feat(game): implement deterministic action resolver
- feat(game): connect action resolver to story screen

### Phase 4 — Narrator Abstraction

Tasks:

- Add LocalNarrator contract in common code.
- Add FakeNarrator implementation.
- Add NarrationInput and NarrationOutput.
- Add PromptBuilder.
- Build prompts using:
  current scene, player action, dice result, character state, short recap.
- Ensure the model never decides dice, stats, success, failure, or progression.

Suggested commits:

- feat(narration): add local narrator contract
- feat(narration): add fake narrator implementation
- feat(context): add narration prompt builder

### Phase 5 — Minimal Persistence

Tasks:

- Define minimal GameSnapshot.
- Persist:
  character state, current scene, story log, recap, inventory/loadout, model
  readiness state.
- Prefer simple KMP-friendly persistence for MVP.
- Document that SQLDelight, vector storage, and full RAG memory are future
  concerns unless needed earlier.

Suggested commits:

- feat(persistence): add minimal game snapshot storage
- feat(persistence): restore model readiness state

### Phase 6 — Android LiteRT-LM Integration

Tasks:

- Add Android-specific LocalNarrator implementation.
- Add model download/load/verify flow.
- Connect Android LiteRT-LM narrator to the common game loop.
- Show loading/error/ready states.
- Keep all platform-specific inference code outside common game logic.

Suggested commits:

- build(android): add LiteRT-LM dependency
- feat(inference): add Android model loading
- feat(inference): connect Android narrator to game loop

### Phase 7 — iOS LiteRT-LM Integration

Tasks:

- Add iOS-specific LocalNarrator implementation.
- Integrate Swift or native bridge when stable enough.
- Keep the same common LocalNarrator contract.
- Treat early-preview APIs as unstable.
- Avoid leaking platform details into common code.

Suggested commits:

- feat(inference): add iOS narrator adapter
- feat(inference): connect iOS model loading

### Phase 8 — RAG and Vector Memory

Tasks:

- Define MemoryEntry model.
- Define RetrievalEngine contract.
- Define VectorStore contract.
- Add retrieved lore to prompt assembly.
- Keep context small.
- Store relevant facts, not full transcripts.
- Add memory summarization strategy.

Suggested commits:

- feat(memory): add memory entry model
- feat(rag): add retrieval contract
- feat(context): include retrieved lore in prompt

## Initial Recommended Sprint

1. Finish and commit repository baseline.
2. Add design system documentation.
3. Implement game core models.
4. Implement dice engine.
5. Add dice tests.
6. Start character creation UI only after core logic is stable.

## Definition of Done

A task is done when:

- implementation is complete,
- project builds,
- relevant tests pass,
- docs are updated if decisions changed,
- changes are committed using Conventional Commits.
