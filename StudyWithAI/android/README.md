# Study with AI — Android app

Import the PDF of any chapter, and learn it: an AI-built **overview**, **mock tests**
with auto-grading and weak-topic analysis, a pan-and-zoom **mind map**, native
**diagrams**, and a **tutor** that only ever answers from your chapter.

The intelligence layer is **NVIDIA NIM** (OpenAI-compatible `chat/completions` and
`embeddings`). The PDF never leaves the device — only short, relevant excerpts go
into prompts.

> Product definition and the paired web app live in [`../PROJECT.md`](../PROJECT.md).

## Build & run

Requires the **Android SDK** (this is a native app; it can't be built without it).

```bash
# 1. Point Gradle at your SDK (or set the ANDROID_HOME env var)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# 2. Build the debug APK
./gradlew assembleDebug
#    → app/build/outputs/apk/debug/app-debug.apk

# 3. Or install straight onto a connected device/emulator
./gradlew installDebug
```

Open the project in **Android Studio** (Ladybug or newer) and hit Run for the normal
workflow. First Gradle sync downloads the AndroidX / Compose / PDFBox dependencies.

| Setting | Value |
|---|---|
| minSdk | 26 (Android 8.0) |
| targetSdk / compileSdk | 35 |
| Language | Kotlin 2.0, Jetpack Compose (Material 3) |
| JDK | 17 |

## First launch

1. Open **Settings** (gear, top-right) and paste your NVIDIA NIM API key — get a free
   one at [build.nvidia.com](https://build.nvidia.com). Tap **Test connection**.
2. Back on the library, tap **Import chapter PDF** and pick a chapter.
3. Open the chapter and work the tabs left to right:
   **Overview → Mind map → Diagrams → Tutor → Tests**.

Importing a PDF and taking already-generated tests work **offline**; generating new
material and chatting with the tutor need the network and a key.

You can also **“Open with Study with AI”** or **share** a PDF from any other app —
it drops straight into the import flow.

## How it works

```
PDF ─► PdfImporter ─► chunks ─►(NIM embeddings)─► Chapter (on-device JSON)
                                                     │
              Retriever  (cosine over embeddings, keyword fallback)
                                                     │
   Prompts ─► NimClient ─► StudyAiService ─► Overview │ Quiz │ MindMap │ Diagrams │ Tutor
                                                     │
                                            StudyPack (on-device JSON)
```

- **Grounded.** Every prompt carries chapter excerpts and forbids outside knowledge
  (`domain/Prompts.kt` — the whole tutor "personality" in one auditable file).
- **Structured.** The model returns strict JSON schemas that the app renders as real,
  themed, interactive UI — the mind map and diagrams are drawn on a `Canvas`, never
  shipped as images. Malformed or truncated JSON is repaired in `domain/JsonExtract.kt`.
- **Marking split.** MCQ / true-false are graded on-device (instant, free, exact);
  short answers go to NIM. If the AI marker is unreachable, your objective score still
  stands.

## Module map

```
com.studywithai.app
├─ AppContainer.kt              hand-wired DI graph (lazy)
├─ data/
│  ├─ model/Models.kt           Chapter, StudyPack, Quiz, MindMapNode, DiagramSpec…
│  ├─ nim/NimClient.kt          chat · chat-stream (SSE) · embeddings · models
│  ├─ pdf/PdfImporter.kt        SAF uri → cleaned page text → overlapping chunks
│  ├─ repo/ChapterRepository.kt JSON persistence + StateFlow library
│  └─ settings/                 DataStore-backed NIM config
├─ domain/
│  ├─ Prompts.kt · JsonExtract.kt · Retriever.kt · StudyAiService.kt
└─ ui/
   ├─ theme · common · nav
   ├─ library · chapter (+ 5 tabs) · quiz (take + result) · settings
   ├─ mindmap/MindMapView.kt    radial layout, pan + zoom
   └─ diagram/DiagramView.kt    flow · cycle · hierarchy · comparison · timeline
```

## Security note

The key is stored in app-private storage and sent straight to NVIDIA. That's fine for
a personal build. Before distributing to other people, route NIM through a thin proxy
and ship the app pointed at your proxy URL (Settings → Advanced → Base URL) instead of
embedding a key — a key inside a distributed APK is extractable. See `../PROJECT.md §5`.
