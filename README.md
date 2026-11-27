# Orbit — Orbital Mechanics, Acoustic Resonance & AI Mission Studio

**Orbit** is a Kotlin Multiplatform & Compose Multiplatform application built for **Android** and **WebAssembly (`wasmJs`)**, featuring a 60fps symplectic N-body astrodynamics simulator, procedural harmonic orbit sonification, and an observable **JetBrains Koog** tool-calling AI Mission Director.

---

## Why Orbit?

Orbit transforms abstract Keplerian physics into a tactile, musical, and AI-assisted observatory:

- **Symplectic Velocity-Verlet N-Body Engine (`commonMain`)**: Sub-stepped gravitational integration conserving mechanical energy across binary stars, Lagrange Trojan equilibria, and 3-body figure-8 choreographies.
- **Live 170-Step Slingshot Predictor**: Drag anywhere on the deep-space Skia canvas to aim a spacecraft slingshot and watch the predicted trajectory bend around moving gravitational wells in real time before release.
- **Harmonic Orbit Sonification ("Music of the Spheres")**: Periapsis passages and orbital resonances (e.g., Jupiter's 4:2:1 Laplace resonance) trigger procedural polyphonic chimes using zero audio asset files:
  - **Android**: Real-time 16-bit PCM synthesis via `android.media.AudioTrack`.
  - **Web (`wasmJs`)**: Browser **Web Audio API** (`AudioContext`, oscillators, stereo envelopes) via Kotlin/Wasm JS interop.
- **Observable JetBrains Koog AI Mission Director**:
  - **Zero-Key Offline Astrophysics AI**: Works out of the box with no API key—runs real astrodynamics tools (`inspect_orbital_telemetry`, `compute_hohmann_transfer`, `predict_collision_horizon`, `synthesize_circularize_burn`, `generate_orbital_world`) to analyze live telemetry, synthesize custom star systems from prompts, and generate one-tap executable burn cards.
  - **Optional BYOK Live LLM Mode**: Plug in OpenAI, Google Gemini (OpenAI-compatible endpoint), Anthropic Claude, or Local Ollama powered by `ai.koog:koog-agents` + Ktor across both Android and WebAssembly.
- **Adaptive Observatory UI/UX**:
  - **Android Phone**: Edge-to-edge canvas with floating telemetry HUD, tactile burn controls, native haptic pulses, and optional **Accelerometer Solar-Sail Tilt Perturbation**.
  - **Web Browser (`wasmJs`)**: Three-zone Mission Control layout with navigation rail, live phase-space (`v(r)`) & energy conservation plots, keyboard flight deck (`Space`, `B`, `N`, `C`, `R`, `M`, `V`, `G`), `.orbit.json` file export, and `#orbit=...` URL hash sharing.

---

## How AI Works in Orbit

Instead of a detached chat window, AI in **Orbit** acts as an **active Mission Director & World Architect** coupled directly to the live physics simulation via **JetBrains Koog** (`ai.koog:koog-agents:1.3.0`) in shared `commonMain` code:

1. **Diagnoses Live Orbits**: Inspects real-time position, speed, eccentricity, escape velocity, and forward collision/escape risk (`predict_collision_horizon`) on the active simulation.
2. **Computes & Executes Flight Maneuvers**: Solves vis-viva two-impulse **Hohmann transfers** and circularization burns, surfacing one-tap **Execute Burn** cards that fire thrusters directly in the running simulation.
3. **Generates New Star Systems from Prompts**: Converts natural-language requests (e.g., *"Create a binary star with an eccentric comet"*) into balanced Keplerian multi-body worlds surfaced as one-tap **Load Generated World** cards.
4. **Observable Tool-Calling Pipeline**: Registers five multiplatform `SimpleTool` implementations (`inspect_orbital_telemetry`, `compute_hohmann_transfer`, `predict_collision_horizon`, `synthesize_circularize_burn`, `generate_orbital_world`) inside a Koog `ToolRegistry` and streams `EventHandler` tool-call steps into the UI.
5. **Dual-Mode Execution (Zero-Key + Live BYOK)**:
   - **Built-in Offline Astrophysics AI (`OfflineAstrophysicsAgent`)**: Runs by default with **zero API keys required**, sharing the exact same five physics tools so judges and users can test every AI feature immediately.
   - **Live Cloud / Local LLM Mode (`OrbitMissionAgent`)**: Supports OpenAI, Google Gemini (OpenAI-compatible endpoint), Anthropic Claude, and local Ollama via `MultiLLMPromptExecutor` + `KtorKoogHttpClient.Factory` (`OkHttp` on Android, `Js` on `wasmJs`), with automatic graceful fallback to the built-in solver.

---

## Platform Architecture & Code Sharing

Orbit targets **Android** and **Web (`wasmJs`)** exclusively, sharing **>91% of Kotlin source code** (`6,532` shared lines out of `7,150` total source lines) inside `:composeApp/src/commonMain`:

```text
Orbit/
├── composeApp/                     # Shared KMP + Compose Multiplatform library & WasmJs app
│   └── src/
│       ├── commonMain/kotlin/dev/orbit/app/
│       │   ├── domain/model/       # Immutable @Serializable simulation, telemetry & AI models
│       │   ├── domain/physics/     # VerletIntegrator, AstrodynamicsSolver (Hohmann/Kepler), MissionPresets
│       │   ├── domain/ai/          # Koog SimpleTools, OfflineAstrophysicsAgent, OrbitMissionAgent
│       │   ├── platform/           # expect/actual contracts (Audio, Haptics, Sensors, Storage, Share, HTTP)
│       │   ├── presentation/       # OrbitViewModel (60fps loop + StateFlow), BlueprintCodec (ORBIT1:)
│       │   └── ui/                 # Skia OrbitalCanvas, TelemetryLabPanel, AiDirectorPanel, OrbitRootScreen
│       ├── androidMain/kotlin/     # AudioTrack synth, Vibrator haptics, SensorManager tilt, SharedPreferences, Share Sheet
│       ├── wasmJsMain/kotlin/      # Web Audio API, localStorage, Blob .orbit.json download, URL hash deep-linking
│       └── commonTest/kotlin/      # Symplectic conservation, Hohmann solver, BlueprintCodec & AI tool tests
└── androidApp/                     # AGP 9 Android application entry shell
```

---

## Tech Stack

- **Kotlin**: `2.4.21` (Official Kotlin Coding Conventions)
- **Compose Multiplatform**: `1.12.2` (`org.jetbrains.compose.material3:material3:1.9.0`)
- **Android Gradle Plugin**: `9.5.3` (`com.android.kotlin.multiplatform.library` + `com.android.application`)
- **AI Agent Framework**: JetBrains **Koog** (`ai.koog:koog-agents:1.3.0`)
- **Networking & Serialization**: `Ktor 3.6.2` (`ktor-client-okhttp` / `ktor-client-js`) & `kotlinx.serialization 1.11.0`
- **Concurrency & Lifecycle**: `kotlinx.coroutines 1.11.0` & JetBrains Multiplatform `lifecycle-viewmodel-compose 2.11.0`

---

## Installation & Running on All Targets

### Prerequisites
- **JDK 17+** (tested with JDK 25 / Android Studio JBR)
- **Android SDK** (`compileSdk 37`, `minSdk 26`) with an Android emulator or physical device for the Android target
- A modern browser supporting **WasmGC** (Chrome 119+, Firefox 120+, Edge 119+, Safari 18.2+) for the Web target

### 1. Run on Web (`wasmJs`)

Launch the live WasmGC development server in your browser:

```bash
./gradlew :composeApp:wasmJsBrowserDevelopmentRun
```

Or build the optimized production static web bundle (`composeApp/build/dist/wasmJs/productionExecutable`):

```bash
./gradlew :composeApp:wasmJsBrowserDistribution
```

### 2. Run on Android

Build the debug APK:

```bash
./gradlew :androidApp:assembleDebug
```

Or install and launch directly onto a connected Android device or emulator:

```bash
./gradlew :androidApp:installDebug
```

*(You can also open the root `Orbit/` directory directly in Android Studio and select the `androidApp` run configuration.)*

### 3. Run Shared Unit Tests

```bash
./gradlew :composeApp:testAndroidHostTest
```

---

## How to Try Key Features

1. **Slingshot Launch**: Ensure **Sling Mode** is active in the bottom transport bar, then click/touch-drag anywhere in empty space and pull back to preview the 170-step curved trajectory around stars and planets. Release to launch!
2. **Play the 6 Curated Missions**: Open **Missions** to try *Kraków Starlight Halo*, *Hohmann Express*, *Voyager Slingshot*, *Laplace 4:2:1 Resonance*, *Lagrange L4 Sanctuary*, and *Figure-8 Choreography*.
3. **Ask the AI Mission Director**:
   - Tap **"Create binary star with comet"** or type your own prompt, then tap **Load Generated World**.
   - Switch to *Hohmann Express*, tap **"Compute Hohmann transfer"**, inspect the Koog tool-call trace, and tap **Execute Burn** to fire Δv₁.
4. **Hear Orbital Harmonics**: Ensure Audio is unmuted in the top bar and load **Laplace 4:2:1 Resonance** to hear Io, Europa, and Ganymede trigger polyphonic chimes in `Lydian Cosmos` or `Pentatonic Zen`.
5. **Inspect Conservation Telemetry**: Open **Charts** to verify live Kinetic/Potential/Total mechanical energy conservation and the real-time `Speed vs Radius` phase portrait.
6. **Android <-> Web Sync**: In **Missions**, tap **Share ORBIT1** to copy a portable `ORBIT1:...` code (and update the Web URL `#orbit=` hash) or export a `.orbit.json` file.

---

## License

Licensed under the **Apache License, Version 2.0**. See [LICENSE](LICENSE).
