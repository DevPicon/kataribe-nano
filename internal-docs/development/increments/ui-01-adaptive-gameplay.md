# UI increment 1 — Adaptive reading and action composition

Date: 2026-11-17. Branch: `codex/adaptive-gameplay-increment-1`, base `ae196ab`.
Status: implemented and verified within the boundaries below. Stories were defined before application code.
Results and evidence: [UI-01 validation](ui-01-validation.md).

## Scope and user stories

| ID | Definition | Scope | Test cases / acceptance |
| --- | --- | --- | --- |
| UI1-1 | As an offline player I want to read the story while entering an action. | Compact composer, secondary tools, scrolling narrative, Android IME resize. Action selector changes only the mode and never inserts an English verb into the draft. | Portrait + IME, 200% text, landscape; readable narrative viewport and reachable send; no fixed stack of scene/dice/tools consuming the reading area; selecting a type preserves both empty and existing drafts. |
| UI1-2 | As a player with a wide window I want character/dice context next to the story. | Shared size/height/font-aware layout policy; existing character/dice/scene content only. | Phone single pane, wide/tall two panes, wide/short side composer; support content remains reachable as a sheet in compact mode; identical game state. |
| UI1-3 | As a player I want resizing to preserve my current draft and reading context. | Hoisted reading state and movable composer; callback Actions contract; one existing game/runtime owner. | Resize with draft and cursor; open/close IME; rotate without duplicate turn, model load or generation; localized new labels EN/ES/PT-BR. |
| UI1-4 | As a player I must not be allowed to enter a draft that is silently discarded while narration runs. | Temporary explicit read-only composer during generation; retain existing sent action and status. | Input, action selection and send disabled during generation, enabled afterward; UI does not claim queued drafts or native cancellation. |

## Boundaries

No minimap, new world graph, model/runtime upgrade, memory/database migration, game rule, target resolver, download/readiness redesign, or Settings navigation change. Existing debug tools stay available in a secondary menu. Existing detailed sheets can retain older untranslated copy; new gameplay controls are localized.

This increment implements a window-size responsive foundation. It does not certify posture/hinge-aware layout on Android/iOS. Separating or off-centre hinges and tabletop-specific placement require native posture integration in the next increment; testing an open flat foldable size is not proof of hinge avoidance. Do not present generic resizing as full foldable support.

## Design

- Primary area: compact scene title/back toolbar, story entries, and compact action composer.
- Supporting area: existing character summary/stats, last available dice result and scene details. No placeholder map.
- Choose layout from actual constrained width/height after IME and font scaling, not device names. Wide/short windows place the scrollable composer beside the story rather than below it.
- Presentation transitions move the same composer and retain list state; no native/model work in layout effects.
- Current ViewModel overwrites edits made during generation. Disabling that edit path is an explicit bounded compromise until independent queued draft ownership is implemented.

## Verification

Meaningful common policy tests at boundaries and font/IME cases; Android Compose instrumentation tests for display, input/callbacks, support access and disabled generation state with controlled screen data; actual debug app smoke in the existing offline emulator; phone/IME/200%/landscape/wide-window screenshots. Compile Android and iOS simulator common UI. Run tracked Kotlin format/static checks and host tests. Record actual passes, failures and physical-device limitations. A Conventional Commit is required by project policy.
