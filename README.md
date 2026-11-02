# Somnia 🌙

A family bedtime-story app for Android that reads stories in **your own (cloned) voice**, in **Farsi** and **English**.

- 📚 Story library + playlists, with a voice chosen for each story
- 🗣️ Cloned family voices (free engines: Fish Audio API, open models running in Google Colab)
- 🎭 Mood-aware narration (Gemini tags each line's emotion and speaker)
- 🌙 Fully offline playback with a sleep timer

## Repository layout

| Folder | Purpose |
|---|---|
| `docs/` | Plan, design brief, voice test results, and recording guide |
| `colab/` | Google Colab notebooks (voice test, and later the OmniVoice + story image server) |
| `android/` | Android app (Kotlin + Jetpack Compose, Dark/Light/System theme, RTL Farsi + English) |

## Current phase: 1, Android app skeleton

1. Open `Somnia\android` in **Android Studio**
2. Let Gradle sync (uses `D:\Android\Sdk`)
3. Connect your S24 Ultra and click **Run** (`▶`)
