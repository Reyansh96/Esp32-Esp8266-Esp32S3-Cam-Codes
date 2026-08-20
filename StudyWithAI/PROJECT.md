# Study with AI — Project File

A learning platform that turns **any chapter PDF** into an active study session:
mock tests, mind maps, diagrams and a tutor that only talks about *your* chapter.

* **Phone** — native Android app (Kotlin + Jetpack Compose). ← built first
* **Laptop** — web application (planned, spec'd below)
* **Brain** — NVIDIA NIM (`https://integrate.api.nvidia.com/v1`, OpenAI-compatible)

---

## 1. Product definition

### The three core elements

| # | Element | What it means concretely |
|---|---------|--------------------------|
| 1 | **NVIDIA NIM as the intelligence layer** | Every generative feature (summaries, questions, grading, mind maps, diagrams, tutor chat) is one call to a NIM chat-completions model. Retrieval uses a NIM embeddings model. The model is user-selectable — the app never hard-codes a single vendor model beyond a sensible default. |
| 2 | **Upload slot for a chapter PDF** | The user picks a PDF of the chapter they must study. The app extracts text page-by-page, chunks it, embeds the chunks and stores the chapter locally. This chapter text is the *only* source of truth for everything the AI produces. |
| 3 | **The AI teaches that chapter** | Mock tests (MCQ / true-false / short answer) with auto-grading and weak-topic analysis, plus mind maps, diagrams and visual aids rendered natively — not as images, as data the app draws and the user can pan, zoom and re-generate. |

### Design principles

1. **Grounded, not hallucinated.** Every prompt carries chapter excerpts and forbids
   outside knowledge. Questions must be answerable from the chapter alone.
2. **Structured output, not prose.** The model returns strict JSON schemas
   (`Overview`, `Quiz`, `MindMapNode`, `DiagramSpec`) that the app renders as real UI.
   No markdown blobs dumped into a `Text()`.
3. **Offline after import.** Extraction, storage, quiz-taking and MCQ grading work
   with no network. Only generation needs NIM.
4. **Private by default.** The PDF never leaves the device except as short excerpts
   inside prompts. Nothing is uploaded to any backend of ours — there is no backend.
5. **One study loop.** Import → understand → test → find weak spots → re-study.
   Every screen feeds the next step of that loop.

---

## 2. The study loop

```
   ┌──────────────┐
   │  Upload PDF  │  SAF picker → PDFBox text extraction → chunks (+ embeddings)
   └──────┬───────┘
          v
   ┌──────────────┐
   │   Overview   │  summary, objectives, key terms, difficulty, time estimate
   └──────┬───────┘
          v
   ┌──────────────┬──────────────┬──────────────┐
   │  Mind map    │   Diagrams   │  Tutor chat  │   visual + conversational grasp
   └──────┬───────┴──────────────┴──────────────┘
          v
   ┌──────────────┐
   │  Mock test   │  generate → take → auto-grade (MCQ local, short answer by AI)
   └──────┬───────┘
          v
   ┌──────────────┐
   │  Weak topics │  score per topic → "re-study these sections" → back to top
   └──────────────┘
```

---

## 3. Android app (this repo — `StudyWithAI/android`)

### Stack

| Concern | Choice | Why |
|---|---|---|
| Language / UI | Kotlin 2.0, Jetpack Compose + Material 3 | Native, single-source UI, dynamic color |
| Architecture | MVVM, unidirectional state, manual DI (`AppContainer`) | No annotation processors → fast, reproducible builds |
| Networking | OkHttp + kotlinx.serialization | Full control over NIM's SSE stream |
| PDF text | `com.tom-roush:pdfbox-android` | Real text extraction with page numbers (`PdfRenderer` only gives pixels) |
| Storage | JSON documents in app-private files + Preferences DataStore | Chapters are documents, not relational rows |
| Retrieval | NIM embeddings + cosine, BM25-ish keyword fallback | Keeps prompts small and on-topic for long chapters |

### Screen map

| Route | Screen | Contents |
|---|---|---|
| `library` | Library | Chapter cards (progress, last score), **+ Import chapter PDF**, link to Settings |
| `chapter/{id}` | Chapter workspace | Tabs: **Overview · Mind map · Diagrams · Tutor · Tests** |
| `quiz/{chapterId}/{quizId}` | Mock test | One question per page, timer, flag/skip, submit |
| `result/{chapterId}/{quizId}` | Result | Score, per-question review, weak topics, "study again" |
| `settings` | Settings | NIM API key, chat model, embedding model, temperature, connection test |

### Module layout

```
com.studywithai.app
├─ StudyApp.kt / AppContainer.kt      app + manual DI graph
├─ MainActivity.kt
├─ data
│  ├─ model/Models.kt                 Chapter, Chunk, StudyPack, Quiz, MindMapNode, DiagramSpec…
│  ├─ nim/NimClient.kt                chat, chat-stream (SSE), embeddings, list-models
│  ├─ pdf/PdfImporter.kt              SAF uri → pages → chunks
│  ├─ repo/ChapterRepository.kt       JSON persistence, StateFlow of the library
│  └─ settings/SettingsRepository.kt  DataStore-backed config
├─ domain
│  ├─ Prompts.kt                      every system/user prompt, in one auditable file
│  ├─ Json.kt                         tolerant JSON extraction from model output
│  ├─ Retriever.kt                    embeddings + keyword hybrid retrieval
│  └─ StudyAiService.kt               generateOverview / Quiz / MindMap / Diagrams / grade / ask
└─ ui
   ├─ theme, nav, common
   ├─ library, chapter, quiz, settings
   ├─ mindmap/MindMapView.kt          radial layout, pan + zoom, Canvas + TextMeasurer
   └─ diagram/DiagramView.kt          FLOW · CYCLE · HIERARCHY · COMPARISON · TIMELINE
```

### AI contracts (all JSON, all grounded in chapter excerpts)

| Feature | Output schema |
|---|---|
| Overview | `{summary, objectives[], keyPoints[], keyTerms[{term,definition}], difficulty, estimatedMinutes}` |
| Mock test | `{title, questions[{type,stem,options[],correctIndex,modelAnswer,explanation,topic,difficulty,marks}]}` |
| Grading (short answer) | `{score, maxScore, verdict, feedback, missedPoints[]}` |
| Mind map | `{label, note, children[…recursive]}` |
| Diagrams | `{diagrams[{type,title,caption,nodes[{id,label,detail}],edges[{from,to,label}]}]}` |
| Tutor chat | free text, grounded in retrieved chunks, cites page numbers |

### Non-goals for v1

Accounts, cloud sync, social features, scanned-PDF OCR, handwriting input.

---

## 4. Web application (laptop) — next phase

Same product, same NIM contracts, larger canvas.

* **Stack**: Next.js (App Router) + TypeScript + Tailwind, `pdfjs-dist` for extraction,
  IndexedDB (Dexie) for chapter storage — still local-first, still no backend required.
* **Shared core**: `packages/study-core` — the JSON schemas, prompt builders and
  grading logic ported verbatim from `domain/` so phone and laptop produce identical
  study packs from the same PDF.
* **Laptop-specific value**: split view (PDF page beside the generated content),
  keyboard-driven test taking, printable/exportable mock tests and mind maps,
  multi-chapter "unit revision" across several PDFs at once.
* **Optional sync**: a thin, user-hosted sync endpoint that exchanges the same
  chapter JSON documents. Explicitly opt-in; the default stays device-local.
* **Key handling**: on web the NIM key lives in a server route handler
  (`/api/nim/*`), never in the browser bundle.

---

## 5. Security note on the API key

The Android app stores the NIM key in app-private storage and sends it straight to
`integrate.api.nvidia.com`. That is fine for a personal build. For anything
distributed to other people, put a thin proxy in front of NIM and ship the app with
your proxy URL instead of a key — a key inside a distributed APK is extractable.
The web app's server-side route handler is the reference shape for that proxy.

---

## 6. Status

| Piece | State |
|---|---|
| Project definition (this file) | done |
| Android app | built — see `StudyWithAI/android/README.md` |
| Web app | specified, not started |
