# Kataribe Nano Design System

## Purpose

This document defines the internal MVP design system for Kataribe Nano.

It uses the Stitch-generated Arcane Console assets as the source of truth for
visual direction, color, type, reusable UI parts, and product-facing screen
rules.

The goal is to preserve a coherent interface while the team validates the
offline game loop.

## Design Direction

### Fantasy Command Line

Kataribe Nano should feel like a fantasy command line rather than a traditional
RPG HUD. The interface should read as a terminal for arcane systems, old
ritual machinery, and story logs rather than a polished fantasy game launcher.

### Hybrid Fantasy RPG + Terminal Interface

The visual identity should combine classic RPG language with command-line
structure:

- system prompts instead of ornate quest boxes
- story logs instead of cinematic panels
- visible dice resolution instead of hidden combat math
- action declarations instead of menu-heavy combat trees

### MVP-First and Text-First

The MVP should prioritize text readability, deterministic feedback, and
narrative clarity over spectacle. The interface exists to support character
creation, dice resolution, story output, and local model readiness.

### Dark CRT-Inspired Aesthetic

The baseline mood is dark, screen-based, and terminal-like. The current Stitch
asset uses a nearly black canvas, muted dark surfaces, green phosphor accents,
thin rule lines, and optional scanlines. The feeling should suggest a modern
CRT or embedded console rather than retro pixel art nostalgia.

### Minimalist Brutalism

The interface should stay blunt and structural. Surfaces are squared-off,
framing is visible, and decoration is restrained. Visual interest should come
from contrast, rhythm, typography, and system feedback rather than ornaments.

### No Decorative Fantasy Art for MVP

Do not add fantasy illustrations, parchment textures, character portraits, map
frames, or ornamental filigree during the MVP stage. The fantasy identity
should come from wording, atmosphere, and selective color use, not decorative
art assets.

## Visual Principles

- Readability first. Narrative text, prompts, dice output, and player input
  must remain easy to scan on mobile and desktop.
- Functional hierarchy. Important information should be distinguished by
  placement, contrast, scale, and color role rather than by decorative effects.
- Square corners and sharp geometry. The overall shape language should favor
  squared edges and low-radius containers.
- Thin line-work. Borders and separators should feel precise and restrained.
- Tonal layering instead of shadows. Use stacked dark surfaces and border
  contrast to show structure. Avoid soft card shadows as a primary depth tool.
- Scanline texture as an optional decorative layer. It may reinforce the CRT
  feel, but it must never reduce readability or become mandatory for meaning.
- Avoid overusing technical jargon when fantasy wording would read better.
  System language can stay mechanical, but product copy should still feel like
  an RPG interface rather than a developer console.

## Color Tokens

The following colors come from the current Stitch-generated Arcane Console
output.

### Core Surfaces

- `background`: `#131313`
  Primary page background. Use for the main canvas and deep terminal backdrop.
- `surface`: `#131313`
  Equivalent to the background in the current asset. Use when a block should
  visually merge with the root canvas.
- `surface-container-lowest`: `#0e0e0e`
  Deepest panel layer for highly recessed areas such as low-emphasis chrome.
- `surface-container-low`: `#1c1b1b`
  Side panels and lower-emphasis containers.
- `surface-container`: `#201f1f`
  Standard panel background for grouped system information.
- `surface-container-high`: `#2a2a2a`
  Elevated surface for prompts or stronger separation.
- `surface-container-highest`: `#353534`
  Highest dark layer for emphasized blocks and divider-backed sections.
- `surface-variant`: `#353534`
  Hover and alternate-surface tone.
- `surface-bright`: `#3a3939`
  Brightest neutral surface accent in the current palette.

### Accent and Status Colors

- `primary-container`: `#00ff41`
  Main terminal green. Use for active state, highlighted outcomes, and strong
  positive system emphasis.
- `primary-fixed-dim`: `#00e639`
  Slightly dimmer terminal green. Use for bright accents that should feel less
  aggressive than the pure highlight color.
- `primary`: `#ebffe2`
  Pale phosphor green-white. Use for high-contrast headers and major title
  text such as `[SYSTEM READY]`.
- `secondary`: `#ffd393`
  Warm amber accent. Use for system prompts, warnings, and ritualized prompt
  language.
- `secondary-container`: `#fdaf00`
  Stronger amber emphasis for concentrated system signaling if needed.
- `error`: `#ffb4ab`
  Error red for failed states or harmful outcomes when a softer contrast is
  preferred against the dark background.
- `error-container`: `#93000a`
  Dense failure-state surface for severe alerts.

### Borders and Text

- `outline`: `#84967e`
  Main border color. Use for visible framing, edge definition, and structural
  UI lines.
- `outline-variant`: `#3b4b37`
  Subtler border and divider color. Prefer this for separators and lower-contrast
  framing.
- `on-surface`: `#e5e2e1`
  Primary reading color for body text, labels, and general content.
- `on-surface-variant`: `#b9ccb2`
  Secondary text for helper copy, metadata, and lower-priority labels.
- `on-background`: `#e5e2e1`
  Equivalent light text for content placed directly on the base background.

## Typography

### Primary Type Direction

The MVP is monospace-first. JetBrains Mono is the main voice of the product and
should carry the narrative, logs, prompts, dice output, and system framing.

### Font Roles

- `JetBrains Mono`
  Use for narrative text, story logs, system prompts, dice resolution, status
  messaging, command-like buttons, and terminal framing.
- `Inter` or platform sans-serif
  Use only where ergonomic UI labeling benefits from a cleaner sans-serif
  reading pattern, such as compact labels, navigation, or utility buttons.

### Practical Usage

- Narrative and log text should remain grounded in JetBrains Mono.
- Large titles may use JetBrains Mono at higher weight and size for a bold
  command-header feel.
- Sans-serif usage should stay secondary and should never erase the terminal
  identity of the interface.

## Components

### TerminalButton

Primary action control for commands such as starting flow steps, resolving
actions, or confirming setup.

Guidelines:

- Sharp or near-sharp corners.
- Thin visible border.
- Transparent or dark surface by default.
- Strong green state for active or primary action.
- Use direct action verbs and command-style wording.

### TerminalCard

Base container for grouped information such as setup state, prompts, summaries,
or character blocks.

Guidelines:

- Use tonal layering with borders instead of shadows.
- Keep padding clean and structural.
- Prefer dark surfaces with green or muted border treatments.

### TerminalInput

Text entry field for free-form player actions and setup input.

Guidelines:

- Include a terminal-style prompt marker where appropriate.
- Keep borders visible and focus states clear.
- Placeholder text should be subdued but legible.
- Prioritize comfortable typing and reading on mobile.

### StatusBadge

Compact state marker for readiness, success, loading, disabled state, or
failure.

Guidelines:

- Use concise wording.
- Favor bracketed or command-like formatting when it fits the context.
- Green for ready or success, amber for pending, red for failure.
- `StatusBadge` is a reusable component available for any card or list item
  that needs an inline readiness or state indicator.
- It is not currently shown beside the main app title in the primary
  `AppShellHeader`. The header displays only the title and subtitle.

### DiceResultCard

Dedicated resolution component for visible mechanical outcomes.

Guidelines:

- Show the roll formula, raw roll, modifier, total, and outcome.
- Use strong green emphasis for successful totals.
- Maintain clear separation between system math and narrated result.

### ClassSelectionGrid

Grid component for RPG class choice during character creation.

Guidelines:

- Present classes as direct selectable blocks with equal visual weight.
- Prioritize legibility over illustration.
- Support the classic class list defined for the MVP.

### StoryLog

Primary reading surface for scene narration, player actions, system prompts,
and result history.

Guidelines:

- Behave like a readable conversation log.
- Distinguish narration, player action, system output, and dice result through
  formatting and color.
- Preserve long-form readability on narrow mobile widths.

### ActionChip

Small, fast-select command for common verbs or context-sensitive suggestions.

Guidelines:

- Treat as optional assistance, not the only input method.
- Keep wording short, explicit, and mechanical.
- Use low-emphasis borders with high-emphasis hover or selected states.

### ModelStatusCard

Setup and readiness container for local inference state.

Guidelines:

- Clearly communicate loading, missing, error, and ready states.
- Show whether the local model is available before gameplay begins.
- Support the product rule that the game cannot start until readiness is met.

## Bottom Sheet Conventions

### Corner Radius

All `ModalBottomSheet` instances use `RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)`.
This keeps corners slightly rounded and consistent with the squared-edge visual
language while still distinguishing the sheet from a flat surface.

Use 8.dp as the standard top-corner radius for all bottom sheets in the MVP.
Do not use the Material3 default of 28.dp, which rounds too aggressively for
the terminal aesthetic.

Current sheets: Model Setup, Character Creation (CANCEL/CREATE), Dossier
(CLOSE), Prompt Preview (CLOSE).

### Sheet Action Row

Place primary and dismiss actions in a `Row` at the **top** of the sheet
content column, before any other UI elements. This mirrors a compact
command-bar pattern and makes dismiss reachable without scrolling.

- Character Creation sheet: `[CANCEL]` (secondary, left) / `[CREATE]`
  (primary, right, disabled until valid)
- Model Setup sheet: `[CLOSE]` (secondary, trailing/right)

### Terminal Loading Spinner

When the model is busy (LOADING or VERIFYING state), display an animated
terminal spinner inline near the status message. The spinner cycles through
the characters `— \ | /` at approximately 150 ms per frame using
`LaunchedEffect` + `delay`. Show a short label next to the spinner frame
character, for example `\ LOADING MODEL...` or `| VERIFYING INTEGRITY...`.

Use `MaterialTheme.colorScheme.primary` (phosphor green) for the spinner text
to make the active state visually distinct from the static status message.

## Screen Guidelines

### Main Menu

Purpose:

- Establish the Arcane Console identity immediately.
- Provide a clear path into model setup and game start.

Guidelines:

- Keep options few and explicit.
- Show model status or a direct route to it.
- Avoid decorative splash screens that delay action.

### Model Setup

Purpose:

- Confirm that the local model is installed, loaded, and ready.

Guidelines:

- Use a ModelStatusCard as the screen anchor.
- Explain readiness in player-friendly language.
- Keep the next action obvious.
- This screen is operational, not cinematic.

### Character Creation

Purpose:

- Let the player generate a character quickly and understand the system state.

Guidelines:

- Keep attribute generation and class selection clear and deterministic.
- Show dice events directly when they happen.
- Avoid deep configuration trees for MVP.

### Story / Gameplay

Purpose:

- Support the core loop of reading narrative, entering an action, resolving the
  engine result, and reading the narrated outcome.

Guidelines:

- StoryLog is the primary visual priority. It fills the available vertical
  space between the scene header and the declare action panel.
- Free-text input remains central.
- Quick actions support speed but do not replace typed input.
- DiceResultCard must appear inline near the log after each action. It is
  **collapsible** — default collapsed after each action resolve, expanded on tap.
  Collapse state resets each time `state.storyLog.size` changes (one state per
  action, not persistent).
- The story screen uses a compact sticky top bar (`< BACK` + title) instead
  of the full `AppShellHeader`. The full header is only shown on Main Menu.
- Declare Action is sticky at the bottom of the story screen (outside the
  scrollable log area). It includes:
  - `[DOSSIER]` button — opens a bottom sheet with the character's stats, class,
    and loadout.
  - `[PROMPT]` button — opens a bottom sheet showing the current LLM prompt
    text. If no prompt is available, an empty-state message is shown.
  - `[RESOLVE ACTION]` button — primary action, right-aligned.
- SceneHeaderCard is **collapsible** — default collapsed, tap to expand/collapse.
  Scene title is always visible in the collapsed state.
- Active Dossier is not permanently visible in the story screen. It is
  accessible via the DOSSIER sheet.
- Prompt preview is not shown inline in the story screen. It is accessible via
  the `[PROMPT]` sheet.
- Return To Menu button is not present. Navigation back uses the `< BACK`
  compact top bar button.
- StoryLog auto-scrolls to the newest entry when entries are added, using
  `LaunchedEffect(storyLog.size)` + `ScrollState.animateScrollTo(maxValue)`.
  This uses a `Column` with `verticalScroll` in a `weight(1f)` region so the
  log fills all available vertical space between the scene card and the input.
- The outermost story screen `Column` applies `Modifier.imePadding()` to push
  content above the software keyboard on Android and iOS.

### Collapsible Cards

A collapsible card uses local `remember { mutableStateOf(false) }` state.
Tapping anywhere on the card toggles expanded/collapsed. Default is collapsed.

- **Collapsed state**: shows headline and a secondary "Tap to expand" hint in
  `labelSmall` + `onSurfaceVariant` color.
- **Expanded state**: shows the full card body content.
- For cards that should reset on a model event (e.g., DiceResultCard after each
  action), use `remember(eventKey) { mutableStateOf(false) }` so the key change
  triggers a reset to collapsed.

### Prompt Preview Sheet

The LLM prompt text is exposed behind a `[PROMPT]` button in the Declare Action
row. Tapping opens a `ModalBottomSheet` (8.dp top corners) with:

- A `CLOSE` button at the top.
- The prompt text in `bodySmall` + `onSurfaceVariant` if a prompt exists.
- An empty-state message if `latestPrompt` is blank.

This sheet is informational only — no actions are taken from it.

## Platform Typography

Android text sizes are reduced by 2sp relative to iOS to compensate for Android
display density and default text scaling. This is implemented with an
`expect/actual` pattern:

- `expect val platformTypographyOffsetSp: Float` in `commonMain`.
- Android actual: `-2f`.
- iOS actual: `0f`.

`ArcaneTypography` is initialized `by lazy { }` and converts each font size
using `(baseSize + offset).sp` float arithmetic before calling `.sp`, because
`TextUnit.plus(TextUnit)` is not available in the Compose Multiplatform common
source set.

## Character Name

Character names are limited to a maximum of 40 characters. This is enforced in
`CharacterCreationUiState.withName()` via `.take(MAX_NAME_LENGTH)`. The name
input field uses `singleLine = true` to prevent multi-line entry.

## Product Rules

- Model Setup must happen before Start Game is enabled.
- Start Game is disabled until the local model is ready.
- Dice results must be visible.
- The engine resolves; the model narrates.
- The UI should support the MVP game loop before advanced visuals.

These rules are not styling suggestions. They are product constraints that the
design system must reinforce.

## Future Notes

- The design can evolve after the MVP loop works.
- Avoid committing too early to complex animations.
- Avoid maps, inventory-heavy UI, companions, multiplayer, or campaign-management
  UI for now.
- If scanline, glow, or motion effects are added later, they should remain
  secondary to text clarity and mechanical transparency.
- Additional fantasy flavor can be introduced later through selective language,
  pacing, and structural detail rather than through ornamental overload.

## Source Basis

This document was derived from:

- [AGENT.md](/Users/devpicon/Dev/own-projects/kataribe-nano/AGENT.md)
- [internal-docs/development/mvp-development-plan.md](/Users/devpicon/Dev/own-projects/kataribe-nano/internal-docs/development/mvp-development-plan.md)
- [internal-docs/gameplay/story-flow.md](/Users/devpicon/Dev/own-projects/kataribe-nano/internal-docs/gameplay/story-flow.md)
- The original Stitch story-game-log mockup is local-only and intentionally ignored by Git; the
  current implementation is in `shared/src/commonMain/kotlin/dev/picon/mobile/ondevice/kataribenano/ui/screens/KataribeNanoAppRoot.kt`.
