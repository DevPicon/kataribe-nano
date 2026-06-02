# Kotlin Multiplatform

Kotlin Multiplatform (KMP) lets you write shared Kotlin code that compiles
to JVM bytecode (Android) and native machine code (iOS via Kotlin/Native).
Platform-specific code is written only where the platforms genuinely differ.

---

## The problem KMP solves

Without KMP, an Android + iOS app duplicates:
- Business logic (written twice: Kotlin + Swift)
- Data models (written twice)
- Tests (written twice)
- Bugs (fixed twice, sometimes inconsistently)

With KMP, shared logic is written once in Kotlin. Platform code handles only
what is truly platform-specific.

---

## Source set structure

```mermaid
graph TB
    subgraph shared [shared module]
        direction TB
        CM["commonMain\nPure Kotlin — no platform APIs\nGame Engine · UI · RAG · Memory\nPrompt Builder · State Management\nData Models · Interfaces"]

        AM["androidMain\nKotlin/JVM — Android APIs allowed\nLiteRT-LM Android integration\nModel download via HttpURLConnection\nSHA-256 via java.security.MessageDigest"]

        IM["iosMain\nKotlin/Native — Darwin APIs allowed\nLiteRT-LM iOS integration\nSwift bridge via Obj-C interop\nSHA-256 via pure Kotlin impl\nFile I/O via POSIX"]

        CT["commonTest\nPure Kotlin tests\nGame logic · RAG · Memory · UI state"]
        AHT["androidHostTest\nJVM tests with real file I/O\nModel download · Manager tests"]
        IT["iosTest\nKotlin/Native tests\nModel download · iOS runtime tests"]

        CM --> AM
        CM --> IM
        CM --> CT
        AM --> AHT
        IM --> IT
    end

    AA["androidApp\nAndroid entry point\nMainActivity · DI wiring"]
    IA["iosApp\niOS entry point\nXcode project\nSwift bridge implementation"]

    AA --> AM
    IA --> IM
```

---

## What is shared vs platform-specific

```mermaid
flowchart LR
    subgraph Shared ["✅ Shared (commonMain)"]
        direction TB
        S1[Compose Multiplatform UI]
        S2[Game Engine + Dice System]
        S3[Action Resolver]
        S4[Character System]
        S5[RAG Pipeline]
        S6[Vector Store]
        S7[Memory Extraction]
        S8[Prompt Builder]
        S9[Context Management]
        S10[Session Recap]
        S11[State Models]
        S12[LocalNarrator interface]
    end

    subgraph Platform ["⚙️ Platform-specific"]
        direction TB
        P1[LiteRT-LM Android SDK calls]
        P2[LiteRT-LM iOS Swift bridge]
        P3[Model file download]
        P4[SHA-256 verification]
        P5[File system paths]
        P6[Native session lifecycle]
    end
```

The rule: **if it doesn't touch a platform API, it belongs in commonMain.**

---

## How the iOS Swift bridge works

iOS is the interesting case. LiteRT-LM ships a Swift SDK, but Kotlin/Native
cannot call Swift directly. The bridge uses Objective-C interop:

```mermaid
sequenceDiagram
    participant KN as Kotlin/Native (iosMain)
    participant OC as Obj-C Protocol
    participant SW as Swift Implementation
    participant LM as LiteRT-LM SDK

    KN->>OC: IosLiteRtBridgeSession.generate(prompt)
    OC->>SW: LiteRtSwiftBridgeSession.generate(prompt:)
    SW->>LM: eng.createConversation()
    LM-->>SW: Conversation
    SW->>LM: conv.sendMessage(Message(prompt))
    LM-->>SW: Response
    SW-->>OC: String result
    OC-->>KN: String result
```

Swift declares a class conforming to an `@objc` protocol.
Kotlin sees the protocol as an interface. The Swift class does the actual
LiteRT-LM API calls. Neither side knows about the other's language.

---

## Why shared-first matters for this project

1. **One game engine** — dice logic, action resolution, and stat calculations
   are identical on both platforms. No divergence risk.
2. **One RAG pipeline** — retrieval, scoring, and memory extraction are tested
   once and run everywhere.
3. **One prompt builder** — the prompt sent to the model is identical on Android
   and iOS. Cross-platform narration consistency is guaranteed.
4. **Testable without a device** — most logic runs on the JVM via `commonTest`
   and `androidHostTest`. No emulator or simulator needed for unit tests.
