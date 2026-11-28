# Somnia 🌙

**🇬🇧 English** | [🇮🇷 فارسی](README.fa.md)

A family bedtime-story app for Android that reads illustrated stories in **your own cloned voice**, in **Persian (Farsi)** and **English** — with fully offline playback once generated.

[![Download APK](https://img.shields.io/badge/Download%20APK-Latest%20Release-f4b961?logo=android&logoColor=white)](https://github.com/salirezam/Somnia/releases/latest)

---

## ✨ Features

- 🗣️ **Zero-Shot Family Voice Cloning** — Record a 10–25 second sample of Mom, Dad, or Grandparents and hear any bedtime story narrated in their voice.
- 🎨 **Paragraph-by-Paragraph AI Illustrations** — Automatically splits each story into scenes and generates borderless storybook illustrations for every paragraph.
- 📖 **Full-Screen Storybook Mode** — Tap the cover picture during playback for a full-screen slidable picture book (`HorizontalPager`) with **smooth 250ms live gold-highlighted text**, auto-advancing scenes synced via `.sync.json` timestamps across **all voice engines** (Raavi, Gemini 3.8 Flash TTS, Cilla-Mini, Google TTS, Pocket-TTS, OmniVoice), and `-5s` / Play-Pause / `+5s` controls.
- ✍️ **On-Device Offline Persian Diacritizer** — Restore accurate Modern Persian short vowels (`َ ِ ُ ّ`), homograph disambiguation, and *Ezafe* (`ِ` / `ٔ`) 100% offline via the 6.4 MB quantized **`Persian-G2P-Tiny`** ONNX model (auto-downloaded once, zero API key), plus one-tap **Remove Diacritics** in the Story Editor and **Supports Diacritics** badges on compatible voice engines.
- 🌙 **Bedtime-Ready Offline Playback** — Once generated, audio (`.wav`) and covers (`.jpg`) are stored permanently on your phone. Includes a sleep timer with smooth 10-second fade-out, playlists, RTL Persian + English UI, and Dark/Light/System themes.
- 📦 **Signed Multi-ABI & Universal Releases** — Automated GitHub Actions builds with unit tests, `apksigner` certificate fingerprints, and SHA-256 checksums.

---

## 📱 Screenshots

| Stories Library | Story Player & Sliding Scenes | Full-Screen Storybook | Story & Engine Setup |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/stories_library.png" width="210" alt="Stories Library"/> | <img src="docs/screenshots/story_player.png" width="210" alt="Story Player"/> | <img src="docs/screenshots/fullscreen_storybook.png" width="210" alt="Full-Screen Storybook"/> | <img src="docs/screenshots/add_story_config.png" width="210" alt="Story & Engine Setup"/> |

---

## 🎙️ Step-by-Step: How to Clone Your Voice

Follow these steps to narrate bedtime stories in your own voice (recommended setup uses **Raavi Persian TTS** on a free **Google Colab T4 GPU**):

### Step 1 — Record Your Voice Sample in Somnia
1. Open **Somnia** and go to the **Voices (صداها)** tab at the bottom.
2. Tap **+ Record New Voice (ضبط صدای جدید)** (or edit an existing profile like *Dad* / *Mom*).
3. Find a quiet room, hold the phone ~15–20 cm away, and record **10 to 25 seconds** of calm, natural bedtime speech (reading the sample prompt on screen).
4. Tap **Preview** to make sure there is no background noise or clipping, then **Save**.

### Step 2 — Start the Free Raavi GPU Server on Google Colab
1. Open the 1-click Colab notebook (also linked directly inside Somnia's **Raavi Private Server** settings):
   👉 **[Open Raavi GPU Notebook in Google Colab](https://colab.research.google.com/github/salirezam/Somnia/blob/main/tools/raavi_colab.ipynb)**
2. In Colab's top menu, enable the free GPU:
   **Runtime → Change runtime type → T4 GPU → Save**.
3. Click **Runtime → Run all**.
   - Cell 1 installs `raavi-tts`, patches `tts_onnx.py` to use `CUDAExecutionProvider` on the T4 GPU, downloads the Persian ONNX weights, and installs `cloudflared` (~2 minutes the first time).
   - Cell 2 starts the Raavi server and prints a temporary public HTTPS URL like:
     ```
     https://something-random.trycloudflare.com
     ```
4. **Copy** that `https://....trycloudflare.com` URL and keep the Colab tab open while generating.

### Step 3 — Connect Somnia & Generate Your Story
1. In Somnia, open any story (or tap **+ Add New Story**), tap the **⋮** menu → **Regenerate Voice (ساخت مجدد صدا)**.
2. Select **Raavi Persian TTS (راوی پارسی‌گو)**.
3. Paste the `https://....trycloudflare.com` URL into **Raavi Private Server URL** (tap **⚡ Test Connection** to verify it's live).
4. Select your recorded voice profile and tap **Generate**.
   - Somnia uploads your sample, synthesizes the story in balanced chunks with a **live progress bar** (`Chunk X / Y`), merges the WAV audio, and writes an exact `.sync.json` timestamp sidecar.
   - Once complete, the audio is saved permanently on your phone — you can close Colab and play the story **100% offline** anytime!

> **Tip for long stories:** Keep Somnia in the foreground while generating (the app automatically keeps your screen awake so Android doesn't pause Wi-Fi mid-generation).

---

## 🗣️ Voice Generation Engines — Configuration Guide

Somnia supports multiple voice engines. You can switch engines per story or in the **Regenerate Voice** dialog:

| Engine | Best For | Internet / Cost | Configuration Needed |
| :--- | :--- | :--- | :--- |
| **Raavi Persian TTS** *(Recommended)* | Highest-quality Persian zero-shot voice cloning | Free Google Colab T4 GPU or self-hosted server | Paste your Colab `trycloudflare.com` URL (or private server domain) in **Raavi Private Server URL**. Optional: adjust **Server Timeout** (default `300s`). |
| **Cilla-Mini Local (ONNX)** | 100% offline on-device Persian cloning | Offline / Free | Bundled in app assets or import `cilla_mini_onnx.zip` via **Voices → Cilla-Mini Local → Import ONNX Bundle** (exportable via `tools/export_cilla_mini_onnx.py`). |
| **OmniVoice Cloud** | Quick Farsi + English cloud cloning | Free HF Space | Zero config — works out of the box (subject to public Space GPU queue/quotas). |
| **Pocket-TTS Farsi Cloud** | Cloud Persian cloning fallback | Free HF Space | Zero config — connects automatically to public Pocket-TTS Farsi Space. |
| **Google Gemini Flash TTS** | Studio-quality natural narration | Google AI Studio API key | Enter your **Gemini API Key** (from [aistudio.google.com/apikey](https://aistudio.google.com/apikey)). Optional: paste a **Gemini Voice ID** from [Google AI Studio Speech](https://aistudio.google.com/generate-speech) per voice profile. |
| **Google Translate TTS** | Fast zero-setup narration (no cloning) | Free | Zero config — works immediately for Farsi & English. |
| **Local Sample** | Testing / raw playback | Offline / Free | Plays your recorded voice sample directly without synthesis. |

---

## 🎨 Image / Cover Generation Engines — Configuration Guide

Somnia automatically splits each story into **paragraph-based scenes** (up to 16 scenes) and trims any white borders so every illustration displays full-bleed. Configure your preferred cover engine in **Add/Edit Story** or via **⋮ → Regenerate Covers**:

| Engine | Quality & Speed | Cost / Quota | Configuration Steps |
| :--- | :--- | :--- | :--- |
| **Cloudflare Workers AI (FLUX.1 Schnell)** *(Recommended)* | Full-resolution dedicated borderless image per paragraph (~2–3s each) | Free tier: **10,000 Neurons/day** (~60–100 images/day) | 1. Sign in to [dash.cloudflare.com](https://dash.cloudflare.com) and copy your **Account ID** (from the Workers & Pages sidebar or URL).<br>2. Go to **My Profile → API Tokens → Create Token** → use the **Workers AI** template (or grant `Account > Workers AI > Read/Edit`).<br>3. Paste both **Account ID** and **API Token** into Somnia's **Cloudflare FLUX** config box (direct shortcut buttons are built right into the app). |
| **Hugging Face FLUX Free** | High-quality 2×2 paragraph grids | Free (public Spaces) | Zero config — automatically fails over across 3 public FLUX Spaces and crops/trims each panel. |
| **Google Gemini Image** | Painterly storybook grids | Requires Gemini API key with image billing/quota | Paste your **Gemini API Key** from [aistudio.google.com/apikey](https://aistudio.google.com/apikey). Somnia auto-discovers available `gemini-*-image` models. |
| **Pollinations AI** | Free public illustration generator | Free | Zero config — works out of the box. |
| **Somnia Cartoon (Offline)** | Cozy built-in vector night illustrations | 100% Offline / Free | Zero config — renders locally on-device with zero network usage. |

---

## 📦 Download & Install

Download the latest signed APK from **[GitHub Releases](https://github.com/salirezam/Somnia/releases/latest)**:
- **`Somnia-x.y.z-arm64-v8a.apk`** — Recommended for modern 64-bit Android phones (Galaxy S24, Pixel, etc.)
- **`Somnia-x.y.z-armeabi-v7a.apk`** — Older 32-bit ARM devices
- **`Somnia-x.y.z-x86_64.apk` / `x86.apk`** — Android emulators / x86 tablets
- **`Somnia-x.y.z-universal.apk`** — Works on all architectures

Every release includes per-APK `.sha256` checksums, `SHA256SUMS.txt`, and `SIGNING_CERT_FINGERPRINTS.txt`.

---

## ☁️ Google Account Backup & Family Sharing

- **Optional Google Sign-In & Drive Backup:** Tap the **Account** icon in the top header bar to sign in with Gmail and enable **Auto-backup to Google Drive**. All stories, voices, `.wav` + `.sync.json` narrations, and scene `.jpg` covers are synced incrementally (via SHA-256 diffing). Offline edits are queued locally and sync automatically when internet returns.
- **Share Stories & Voices with Family:** Tap the **Share** icon on any **Story** (choose which voice(s) to bundle) or **Voice** to send a portable `.somniastory` / `.somniavoice` file via WhatsApp, Telegram, Quick Share, or a one-tap **Google Drive Link**.
- **Building from source with your own keystore?** See the step-by-step **[Google Cloud & Drive OAuth Setup Guide](docs/google_drive_oauth_setup.md)**.

---

## 🛠️ Repository Layout & Local Development

| Folder | Purpose |
| :--- | :--- |
| `android/` | Android app (Kotlin + Jetpack Compose, Material 3, ONNX Runtime, MediaPlayer) |
| `tools/` | `raavi_colab.ipynb` (1-click Colab T4 GPU server), `export_cilla_mini_onnx.py`, & `export_persian_g2p_onnx.py` |
| `docs/` | Screenshots, [Google Drive OAuth setup guide](docs/google_drive_oauth_setup.md), design notes, and recording guides |
| `.github/workflows/` | Automated CI test gate + signed multi-ABI & universal APK release workflow |

### Build Locally
```powershell
cd android
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

To build all multi-ABI + universal release APKs locally:
```powershell
.\gradlew.bat :app:assembleRelease -PenableAbiSplits=true
```

---

## 🙏 Credits & Upstream Projects

Somnia builds on and integrates with these awesome open-source projects and models:

- **[Raavi Persian TTS (`hamid-morsali-786/raavi-tts`)](https://github.com/hamid-morsali-786/raavi-tts)** — Self-hosted / Colab Persian zero-shot voice cloning server
- **[Pocket-TTS Farsi v2 ONNX (`Nimaone/pocket-tts-farsi-v2-onnx`)](https://huggingface.co/Nimaone/pocket-tts-farsi-v2-onnx)** & **[`mehdi-hf/pocket-tts-farsi-v2`](https://huggingface.co/mehdi-hf/pocket-tts-farsi-v2)** — Persian ONNX TTS weights, G2P, and tokenizer
- **[Cilla-Mini (`mehdi-hf/cilla-mini`)](https://huggingface.co/mehdi-hf/cilla-mini)** — Compact 18M Persian TTS model for 100% offline on-device ONNX inference
- **[Persian-G2P-Tiny (`mehdi-hf/persian-g2p-tiny`)](https://huggingface.co/mehdi-hf/persian-g2p-tiny)**, **[HomoRich (`MahtaFetrat/HomoRich-G2P-Persian`)](https://huggingface.co/datasets/MahtaFetrat/HomoRich-G2P-Persian)** & **[Persian Ezafe ALBERT (`abreza/persian-ezafe-albert`)](https://huggingface.co/abreza/persian-ezafe-albert)** — On-device offline Persian diacritization, homograph disambiguation, and Ezafe detection
- **[Kyutai Pocket-TTS](https://github.com/kyutai-labs/pocket-tts)** — Underlying Pocket-TTS architecture
- **[ONNX Runtime Android (`microsoft/onnxruntime`)](https://github.com/microsoft/onnxruntime)** — 16 KB page-aligned on-device inference runtime
- **[FLUX.1 Schnell (`black-forest-labs/FLUX.1-schnell`)](https://huggingface.co/black-forest-labs/FLUX.1-schnell)** — Storybook illustration generation via Cloudflare Workers AI & Hugging Face Spaces
- **[Cloudflare Tunnel (`cloudflare/cloudflared`)](https://github.com/cloudflare/cloudflared)** — Instant HTTPS tunnel for the free Google Colab Raavi server

---

## 📄 License

Licensed under the **[PolyForm Noncommercial License 1.0.0 (`PolyForm-Noncommercial-1.0.0`)](LICENSE)** — free to use, modify, and share for **personal, educational, and non-commercial** purposes only. Commercial use is not permitted without written permission.
