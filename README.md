# ColabEz

Simple Android GUI for **Google Colab CLI**, backed by an embedded **Linux PRoot Alpine** runtime, with built-in **Colab Image Studio** and dual-language UI (**Bahasa Indonesia** & **English**).

## Features
- **3-step automatic onboarding**: Alpine Linux PRoot → Python 3 + `google-colab-cli` → Google OAuth login (using an app-private file-backed keyring).
- **Home**: Environment status card, GPU selector (`T4`, `L4`, `A100`, `V100`, `CPU`), quick actions (`Check Status`, `List Sessions`, `Stop Session`, `Image Studio`), command runner with presets & recent history.
- **Image Studio**: Popular model catalog (`SDXL Turbo`, `DreamShaper 8`, `SD 1.5`, `Animagine XL 3.1`, `SDXL Base 1.0`, `FLUX.1-schnell`), custom model path, resumable 4 MiB SHA-256 chunked upload for local `.safetensors`/`.ckpt`/`.gguf` models, remote GPU cache inspector, and image gallery with preview & share.
- **Files**: Local Alpine `/workspace/` manager with SAF picker & direct upload to Google Colab.
- **Console**: Manual PRoot Alpine shell terminal for debugging or advanced commands.
- **Settings**: Instant **Bahasa Indonesia / English** toggle, Dark/Light/System theme, Colab session/GPU/timeout config, and Alpine runtime maintenance.

## Build
Requirements: JDK 17+ (JDK 21 verified), Android SDK Platform 35, Build Tools 35.0.0.

```bash
sha256sum -c scripts/proot-binaries.sha256
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`
