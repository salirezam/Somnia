# Somnia 🌙

A family bedtime-story app for Android that reads stories in **your own (cloned) voice**, in **Farsi** and **English**.

- 📚 Story library + playlists, with a voice chosen for each story
- 🗣️ Cloned family voices (free engines: Fish Audio API, open models running in Google Colab)
- 🎭 Mood-aware narration (Gemini tags each line's emotion and speaker)
- 🌙 Fully offline playback with a sleep timer

## Repository layout

| Folder | Purpose |
|---|---|
| `docs/` | Plan and recording guide |
| `colab/` | Google Colab notebooks (voice test, and later the voice server) |
| `android/` | Android app (Kotlin + Jetpack Compose), coming in Phase 1 |

## Current phase: 0, voice test

1. Record your reference clips → see [docs/recording_guide.md](docs/recording_guide.md)
2. Open [colab/voice_test.ipynb](colab/voice_test.ipynb) in Google Colab and click **Run all**
3. Listen, score, and pick the winning engine
