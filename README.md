# Orbit — Orbital Mechanics, Acoustic Resonance & AI Mission Studio

**Orbit** is a Kotlin Multiplatform & Compose Multiplatform application built with **Kotlin `2.4.21`** for **Android** and **WebAssembly (`wasmJs`)**. It combines a 60fps symplectic N-body astrodynamics simulator, procedural harmonic orbit sonification, and an observable **JetBrains Koog** tool-calling AI Mission Director from a single shared codebase.

> **Zero-Setup Guarantee:** Orbit runs completely **out of the box on both Android and Web with zero API keys, zero external backend servers, and zero extra setup required.** The built-in on-device Astrophysics AI engine executes the full multi-tool pipeline locally by default (with optional Bring-Your-Own-Key support for OpenAI, Google Gemini, Anthropic Claude, or local Ollama in **Setup**).

---

## Quick Overview

| Attribute | Details |
| :--- | :--- |
| **Targets** | **Android** (`minSdk 26`, `compileSdk 37`) & **WebAssembly (`wasmJs`)** |
| **Kotlin Version** | `2.4.21` (Official Kotlin Coding Conventions) |
| **UI Framework** | Compose Multiplatform `1.12.2` (`material3:1.9.0`) + Skia Canvas |
| **AI Framework** | JetBrains **Koog** (`ai.koog:koog-agents:1.3.0`) + `Ktor 3.6.2` |
| **Shared Code** | **>91%** shared Kotlin in `:composeApp/src/commonMain` (`6,532` of `7,150` source lines) |
| **License** | Apache License 2.0 ([LICENSE](LICENSE)) |

---

## Why Orbit?

Orbit turns abstract Keplerian mechanics into a tactile, musical, and AI-assisted observatory:

- **Symplectic Velocity-Verlet N-Body Engine (`commonMain`)**: Sub-stepped gravitational integration conserving mechanical energy across binary stars, Lagrange Trojan equilibria, and 3-body figure-8 choreographies.
- **Live 170-Step Slingshot Predictor**: Drag anywhere in empty space on the Skia canvas to aim a probe and watch the predicted trajectory curve around moving gravitational wells in real time before release.
- **Harmonic Orbit Sonification ("Music of the Spheres")**: Periapsis passages and orbital resonances (e.g., Jupiter's 4:2:1 Laplace resonance) synthesize procedural polyphonic chimes with zero external audio assets:
  - **Android**: Real-time 16-bit PCM synthesis via `android.media.AudioTrack`.
  - **Web (`wasmJs`)**: Browser **Web Audio API** (`AudioContext`, oscillators, stereo envelopes) via Kotlin/Wasm JS interop.
- **Observable JetBrains Koog AI Mission Director**: Diagnoses live orbits, computes vis-viva Hohmann transfers, runs collision lookaheads, and synthesizes new star systems from natural-language prompts with one-tap **Execute Burn** and **Load Generated World** cards.
- **Adaptive Multiplatform UI/UX**:
  - **Android Phone**: Full-bleed edge-to-edge canvas, floating telemetry HUD, tactile burn controls, native haptic feedback (`Vibrator`), **Accelerometer Solar-Sail Tilt Mode** (`SensorManager`), and native Share Sheet export.
  - **Web Browser (`wasmJs`)**: Three-zone Mission Control layout with navigation rail, live energy conservation & phase-space (`v(r)`) charts, keyboard flight deck (`Space`, `B`, `N`, `C`, `R`, `M`, `V`, `G`), `localStorage` persistence, `.orbit.json` file download, and `#orbit=` URL hash sharing.

---

## How AI Works in Orbit

Instead of a detached chat window, AI in **Orbit** acts as an **active Mission Director & World Architect** coupled directly to the live physics simulation via **JetBrains Koog** (`ai.koog:koog-agents:1.3.0`) in shared `commonMain` code:

1. **Diagnoses Live Orbits**: Inspects real-time position, speed, eccentricity, escape velocity, and forward collision/escape risk (`predict_collision_horizon`) on the active simulation.
2. **Computes & Executes Flight Maneuvers**: Solves vis-viva two-impulse **Hohmann transfers** and circularization burns, surfacing one-tap **Execute Burn** cards that fire thrusters directly in the running simulation.
3. **Generates New Star Systems from Prompts**: Converts natural-language requests (e.g., *"Create a binary star with an eccentric comet"*) into balanced Keplerian multi-body worlds surfaced as one-tap **Load Generated World** cards.
4. **Observable Tool-Calling Pipeline**: Registers five multiplatform `SimpleTool` implementations (`inspect_orbital_telemetry`, `compute_hohmann_transfer`, `predict_collision_horizon`, `synthesize_circularize_burn`, `generate_orbital_world`) inside a Koog `ToolRegistry` and streams `EventHandler` tool-call steps into the UI.
5. **Zero-Key Default + Optional Live LLM Upgrade**:
   - **Built-in Astrophysics AI (`OfflineAstrophysicsAgent`)**: Runs automatically out of the box with **zero API keys required**, sharing the exact same five physics tools so every AI maneuver, trace, and world generator works immediately after cloning.
   - **Optional Live LLM Mode (`OrbitMissionAgent`)**: In **Setup**, you may optionally plug in your own OpenAI, Google Gemini (OpenAI-compatible endpoint), Anthropic Claude, or local Ollama model via `MultiLLMPromptExecutor` + `KtorKoogHttpClient.Factory` (`OkHttp` on Android, `Js` on `wasmJs`), with automatic graceful fallback to the built-in solver.

---

## Platform Architecture & Code Sharing

Orbit targets **Android** and **Web (`wasmJs`)** exclusively, sharing **>91% of Kotlin source code** inside `:composeApp/src/commonMain`:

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

## Installation & Launch Instructions

### Prerequisites
- **JDK 17+** (JDK 17, 21, or 25; Android Studio's bundled JBR also works)
- **Web (`wasmJs`) Target**: Any modern browser supporting WasmGC (Chrome 119+, Firefox 120+, Edge 119+, Safari 18.2+). **No Android SDK required** to launch the Web target.
- **Android Target**: Android Studio (or Android SDK with `compileSdk 37` / `ANDROID_HOME` set) and either a physical Android 8.0+ (`minSdk 26`) device or an Android emulator.

### Step 1: Clone the Repository

```bash
git clone https://github.com/YowaiMo-Koustav/fantastic-doodle.git
cd fantastic-doodle
```

### Step 2: Launch Platform 1 — WebAssembly (`wasmJs`)

Run the interactive WebAssembly app directly in your default browser:

```bash
# macOS / Linux
./gradlew :composeApp:wasmJsBrowserDevelopmentRun

# Windows
gradlew.bat :composeApp:wasmJsBrowserDevelopmentRun
```

Gradle compiles the WasmGC app and opens the local dev server automatically (typically `http://localhost:8080`).

To build a standalone static production bundle (`composeApp/build/dist/wasmJs/productionExecutable/`) and serve it manually:

```bash
./gradlew :composeApp:wasmJsBrowserDistribution
python3 -m http.server 8080 --directory composeApp/build/dist/wasmJs/productionExecutable
```

### Step 3: Launch Platform 2 — Android (`:androidApp`)

**Option A — Android Studio (Recommended):**
1. Open the cloned `fantastic-doodle` folder in Android Studio.
2. Wait for Gradle sync to complete (Android Studio creates `local.properties` automatically).
3. Select the **`androidApp`** run configuration and click **Run** on an Android emulator or USB-connected Android device.

**Option B — Command Line:**
Ensure `ANDROID_HOME` points to your Android SDK (or create `local.properties` containing `sdk.dir=/path/to/Android/sdk`):

```bash
# Build the debug APK (outputs to androidApp/build/outputs/apk/debug/androidApp-debug.apk)
./gradlew :androidApp:assembleDebug

# Or install directly onto a connected Android device or running emulator
./gradlew :androidApp:installDebug
```

### Step 4: Run Shared Multiplatform Unit Tests

```bash
./gradlew :composeApp:testAndroidHostTest
```

Tests verify symplectic mechanical energy conservation (`< 0.5%` drift), Keplerian escape/circular velocity ratios (`√2`), Hohmann transfer calculations, `ORBIT1:` / JSON round-trip serialization, and AI tool-calling world synthesis & maneuver cards.

---

## How to Try Key Features

1. **Interactive Slingshot Launch (Both Platforms)**:
   - Make sure **Sling Mode** is active in the bottom flight bar.
   - Touch/click-drag in empty space and pull back—watch the dashed **170-step forward Verlet trajectory curve** bend dynamically around stars and planets as you aim, then release to launch.
2. **Play All 6 Curated Missions (`Missions`)**:
   - **Kraków Starlight Halo**: Stabilize *Kopernik Probe* inside the emerald Habitable Zone (`185–270 u`).
   - **Hohmann Express**: Transfer from `140 u` inner orbit to *Crimson Station* at `290 u`.
   - **Voyager Slingshot**: Graze behind *Jove Titan*'s moving gravity well to reach hyperbolic escape velocity without running out of fuel.
   - **Laplace 4:2:1 Resonance**: Three Galilean moons locked in harmonic period lock.
   - **Lagrange L4 Sanctuary**: Hold 60° Trojan equilibrium ahead of *Gaia*.
   - **Figure-8 Choreography**: Chenciner–Montgomery equal-mass 3-body periodic solution.
3. **Try the AI Mission Director (`AI`)**:
   - Tap **"Create binary star with comet"** (or type your own system prompt) → inspect the live Koog tool trace → tap **Load Generated World**.
   - Load **Hohmann Express** → tap **"Compute Hohmann transfer"** → tap **Execute Burn** to fire $\Delta v_1$ directly on *Transfer Craft*.
   - Tap **"Circularize orbit"** or **"Check collision horizon"** on any active system.
4. **Hear Orbital Harmonics (`Audio` Icon in Top Bar)**:
   - Unmute audio in the top HUD bar and open **Laplace 4:2:1 Resonance**. Each periapsis crossing triggers procedural chimes; switch scales (`Lydian Cosmos`, `Pentatonic Zen`, `Dorian Synth`) in **Setup**.
5. **Inspect Real-Time Physics Telemetry (`Charts` & `Inspect`)**:
   - Open **Charts** to view live `Kinetic (Ek)`, `Potential (Ep)`, and `Total (E)` conservation plots alongside the `Speed vs Radius` phase portrait.
   - Open **Inspect** to adjust planet masses in real time, pin anchors, follow a body with the camera, or fire `+Prograde`, `-Retrograde`, and `Auto-Circularize` burns.
6. **Android Hardware & Web Flight Deck**:
   - **On Android**: Enable **Tilt Sail** in the bottom bar (or **Setup**) and tilt your phone to apply solar-sail micro-thrust, with haptic feedback on launches, burns, and periapsis passages.
   - **On Web**: Use keyboard flight controls (`Space` Play/Pause, `R` Reset, `B` +Prograde, `N` -Retrograde, `C` Circularize, `M` Audio, `V` Vectors, `G` Grid) and mouse scroll wheel to zoom.
7. **Cross-Platform Blueprint Sync (`Android ↔ Web`)**:
   - In **Missions**, tap **Share ORBIT1** to copy an `ORBIT1:...` snapshot code (and update the Web URL `#orbit=` hash) or tap **Export .orbit.json Blueprint**, then paste the code on the other platform and tap **Import Blueprint**.

---

## License

Licensed under the **Apache License, Version 2.0**. See [LICENSE](LICENSE).
