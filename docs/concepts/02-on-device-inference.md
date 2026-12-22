# On-Device Inference

On-device inference means the language model runs entirely on the user's
hardware — no API call, no server, no internet connection after the model
is downloaded.

---

## Cloud inference vs on-device

```mermaid
flowchart LR
    subgraph Cloud ["☁️ Cloud inference (typical AI apps)"]
        direction LR
        UA[App] -->|prompt over network| API[Cloud API\nGPT / Gemini / Claude]
        API -->|response over network| UA
    end

    subgraph OnDevice ["📱 On-device inference (Kataribe Nano)"]
        direction LR
        UB[App] -->|prompt in memory| LLM[Local Model\nGemma 4 E2B]
        LLM -->|response in memory| UB
    end
```

| Property | Cloud | On-device |
|---|---|---|
| Internet required | Yes | Only for model download |
| User data leaves device | Yes | Never |
| Latency | ~100–500ms (network) | 4–6s (CPU inference) |
| Cost per call | API pricing | Free after download |
| Model size | Server-side, unlimited | Fits on device (~2.59 GB / 2.41 GiB) |
| Offline play | No | Yes |

---

## LiteRT-LM

LiteRT-LM (Early Preview) is Google's framework for running language models
on Android and iOS using the LiteRT (formerly TensorFlow Lite) runtime.

It provides:
- A **session-based inference API** — load a model once, generate repeatedly
- **GPU / NPU acceleration** where available
- A `.litertlm` model format optimized for mobile hardware
- Kotlin (Android) and Swift (iOS) SDKs

In Kataribe Nano, LiteRT-LM is the inference layer. All other logic — game
engine, RAG, prompt building — is platform-agnostic Kotlin.

---

## Model lifecycle

```mermaid
stateDiagram-v2
    [*] --> UNKNOWN: app launch

    UNKNOWN --> MISSING: file not found
    UNKNOWN --> DOWNLOADED: file exists

    MISSING --> DOWNLOADING: user taps Download
    DOWNLOADING --> DOWNLOADED: download complete
    DOWNLOADING --> ERROR: network failure

    DOWNLOADED --> VERIFYING: integrity check starts
    VERIFYING --> VERIFIED: SHA-256 matches
    VERIFYING --> ERROR: checksum mismatch

    VERIFIED --> LOADING: session.initialize()
    LOADING --> READY: model loaded into memory
    LOADING --> ERROR: load failure

    READY --> MISSING: user deletes model
    ERROR --> MISSING: user deletes model
    ERROR --> DOWNLOADING: user retries download
```

The `READY` state means the model's weights are loaded into memory and a
session is live. Generation calls are fast (~4–6s on current hardware).

Transitions `VERIFIED → LOADING → READY` happen on "LOAD MODEL" tap.
The first SHA-256 step (`DOWNLOADED → VERIFYING`) can take about two minutes
for the ~2.59 GB model on iOS. Task 042 now uses a metadata-checked `.verify`
sidecar to skip the digest on warm loads and invalidate it when the descriptor,
file size, or modification time changes.

---

## Platform integration

LiteRT-LM has separate SDKs for Android (Kotlin/Java) and iOS (Swift).
Kataribe Nano bridges both into the shared Kotlin layer via an interface:

```mermaid
flowchart TD
    subgraph commonMain [commonMain — shared]
        NI[LocalNarrator interface]
        NI --> NE[NarrationEngine]
    end

    subgraph androidMain [androidMain]
        ART[AndroidLiteRtRuntime]
        ART --> ASF[LiteRtLmSession\nAndroid SDK]
    end

    subgraph iosMain [iosMain]
        IRT[IosLiteRtRuntime]
        IRT --> ISF[LiteRtLmSession\niOS Swift bridge]
        ISF --> SB[LiteRtSwiftBridgeSession\nSwift / Objective-C]
        SB --> SWSDK[LiteRT-LM\nSwift SDK]
    end

    NE --> ART
    NE --> IRT
```

The shared code only knows about `LocalNarrator`. It never calls LiteRT-LM
directly. Platform code implements the interface and handles all native APIs.

---

## Why on-device for this project

1. **Privacy by design** — player actions, character data, and story content
   never leave the device. No privacy policy required for inference.
2. **Offline play after setup** — once the model is downloaded and verified, the
   game works in airplane mode, in a subway, anywhere.
3. **Educational value** — the constraints of on-device inference (token budget,
   latency, memory pressure) are the interesting engineering problems.
   Cloud inference hides all of them.
4. **Explainability** — you can instrument, log, and reason about every aspect
   of the inference call because you own the whole stack.
