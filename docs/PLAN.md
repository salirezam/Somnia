# Bedtime Story App (your voice) – Plan v2

**What's decided:** Farsi first, English second · **free only** · family use · Surface Laptop 4 (no NVIDIA GPU) → **Google Colab** does the heavy voice work · you already have a Google account and Gemini.

---

## 1. App name ideas

| Name | Meaning | Why it fits |
|---|---|---|
| **Lalaei** (لالایی) | Lullaby | Short, warm, works in both languages ⭐ my pick |
| **GhesseGoo** (قصه‌گو) | Storyteller | Says exactly what the app does |
| **ShabGhesse** (شب‌قصه) | Night-story | Clearly a bedtime app |
| **Seda-ye Baba** (صدای بابا) | Dad's voice | Personal; less fitting if other family voices are added |
| **Ghessekhoon** (قصه‌خون) | Story-reader (casual) | Playful, everyday Farsi |
| **NightVoice** | n/a | English-only option |

The project folder will be `c:\Users\manda\OneDrive\Documents\Projects\<Name>\`.

---

## 2. Which free voice-cloning options work in Farsi

| Option | Farsi | Cost | Where it runs | Emotion | Verdict |
|---|---|---|---|---|---|
| **Fish Audio API** (`s2.1-pro-free`) | ✅ Built in (80+ languages) | Free, with fair-use limits, personal use only | Cloud, called directly from the phone | ✅ Style and emotion tags | **Engine #1: easiest, no Colab needed** |
| **OmniVoice** (open source, 600+ languages) | ✅ Built in, plus a Persian-tuned version (`C1Tech/OmniVoice_Persian_TTS`) | Free | Colab GPU | Copies the reference clip | **Engine #2 candidate** |
| **F5-TTS Persian** (`KiaBush/Persian-IPA-to-Speech-F5` + text-to-pronunciation converter) | ✅ Community fine-tune | Free | Colab GPU | Copies the reference clip (use mood clips) | **Engine #2 candidate** (handles Farsi pronunciation better because it works from phonetic spelling) |
| **Chatterbox Persian** (`Thomcles/Chatterbox-TTS-Persian-Farsi`) | ✅ Community fine-tune | Free | Colab GPU | ✅ Expressiveness setting | Engine #2 candidate |
| ElevenLabs | ✅ | Cloning needs \$6/mo | Cloud | ✅✅ | Keep as the "if free isn't good enough" upgrade |
| CosyVoice, Qwen3-TTS, XTTS-v2, standard Chatterbox | ❌ No Farsi | n/a | n/a | n/a | Ruled out (English only for us) |
| On-device (sherpa-onnx ZipVoice) | ❌ English and Chinese only | n/a | n/a | n/a | Ruled out for now |
| Gemini TTS / Android built-in voice | ✅ Farsi | Free | Cloud / phone | Gemini follows style prompts | **Backup preset voice** (not your voice) |

> [!IMPORTANT]
> Farsi narrowed the field a lot. The real contest is **Fish Audio vs. OmniVoice vs. F5-Persian**. Phase 0 is a listening test to pick the winner by ear before we build anything around it.

> [!NOTE]
> Your Gemini Pro *subscription* (the Gemini app) is separate from the **Gemini API**. The app uses a free API key from Google AI Studio. Its free tier is more than enough for tagging story moods.

---

## 3. How it fits together

```mermaid
flowchart LR
  subgraph Phone["Android app"]
    R["Record voice samples (calm, happy, scary, whisper)"]
    S["Story library (Farsi / English)"]
    PL["Playlists (voice per story)"]
    PLY["Offline player + sleep timer"]
  end
  S --> GM["Gemini API (free): add vowel marks, split lines, tag mood and speaker"]
  GM --> VE{"VoiceEngine"}
  R --> VE
  VE -->|"Engine 1"| FA["Fish Audio API (free)"]
  VE -->|"Engine 2"| CO["Colab notebook: OmniVoice / F5-Persian, temporary web link"]
  VE -->|"Backup"| GT["Android or Gemini built-in voice"]
  FA --> C["Saved audio on phone"]
  CO --> C
  GT --> C
  C --> PLY
  PL --> PLY
```

**Colab workflow (Engine 2):** you open our notebook, press *Run all*, and it starts a voice server with a temporary public web link (Gradio). Then you tap "Connect" in the app (the link is pasted or scanned by QR code). The app sends all pending stories, saves the returned audio, and you close Colab. After that, everything plays **offline**.

---

## 4. Farsi-specific work (important for quality)
- **Vowel marks:** written Farsi leaves out short vowels, which is the #1 cause of TTS mispronunciation. Gemini adds the vowel marks, the *ezafe* links, and the correct *nim-fasele* (half-space) before the text is spoken. You can check and edit them in the app.
- **Numbers, dates, and names** are written out as words before speaking.
- **Right-to-left layout** with the **Vazirmatn** font. Farsi and English menus are chosen per app; text direction is set per story.
- Stories that **mix English words into Farsi** are handled line by line (lines get a language tag).

---

## 5. Features

**MVP**
1. Story library: paste or import text, choose the language, title, and cover.
2. Voice profiles: a guided recording screen with Farsi and English practice scripts (about 30 s, plus optional mood clips).
3. Create audio for a story with a chosen voice, in the background, with progress shown, and save it.
4. Playlists that set a **voice for each story**, play in a row, and can be reordered.
5. Player: background or lock-screen controls, sleep timer with fade-out, fully offline.

**Extras (mood and characters)**
6. Gemini tags each line's emotion and speaker → the matching mood clip or emotion tag is used for that line.
7. A different voice for each character in one story.
8. Optional quiet background sounds (rain, music box).

---

## 6. Tech stack

| Layer | Choice |
|---|---|
| Android app | Kotlin + Jetpack Compose, Material 3, right-to-left support |
| Storage | Room (stories, lines, voices, playlists, audio files) |
| Playback | Media3 ExoPlayer + `MediaSessionService` |
| Background jobs | WorkManager |
| Network | Retrofit/OkHttp (Fish Audio, Gemini, Colab link) |
| Secrets | API keys entered in Settings and stored in EncryptedSharedPreferences (never saved in Git) |
| Colab | `colab/voice_server.ipynb`: model + Gradio/FastAPI server |
| Repo | GitHub `salirezam/<name>`: `android/`, `colab/`, `docs/` |

**Dev setup needed on the Surface:** Android Studio (latest), JDK 17, and an Android phone with USB debugging (or the emulator).

---

## 7. Phases

| # | Phase | Result |
|---|---|---|
| 0 | **Voice test** | A Colab notebook that clones your 30 s sample with Fish Audio, OmniVoice, and F5-Persian on the same Farsi and English paragraph. You pick the winner. |
| 1 | App skeleton | Library + playlists + player using the built-in voice, right-to-left Farsi interface |
| 2 | Voice cloning | Voice profiles, the `VoiceEngine` setup, the Fish Audio engine, saved audio |
| 3 | Colab engine | Notebook server + "Connect" in the app + send stories in batches |
| 4 | Mood tagging | Gemini mood and speaker tagging, vowel marks, mood clips, multiple characters |
| 5 | Polish | Sleep-timer fade, covers, backup/export, GitHub repo |

---

## 8. Verification
- Phase 0: compare the clones with your real recording and count Farsi mispronunciations per paragraph.
- Playlist plays in airplane mode with the screen off, and the sleep timer stops it.
- Audio that already exists is never re-created. Right-to-left layout is checked on a real phone.

> [!CAUTION]
> Fish Audio's free tier sends voice samples to their servers and is personal use only. Colab models keep data in your own Google account. Only clone voices of people who agree.

---

## ❓ Before I start
1. **Pick a name** (or tell me your own).
2. **OK to start with Phase 0 (the voice test notebook)** before the Android app? I recommend it, because the winning engine shapes the rest.
3. Do you have **Android Studio** installed, and an Android phone for testing?
