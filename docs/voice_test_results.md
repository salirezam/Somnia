# Phase 0: Voice test results (2026-11-02)

Scores are 1 (bad) to 5 (perfect), given by the app owner after listening to each engine clone their own voice.

| Engine | Sounds like me (fa) | Farsi pronunciation | Natural / warm (fa) | Sounds like me (en) | Natural (en) |
|---|---|---|---|---|---|
| A. Fish Audio (free) | 3 | 2 | 3 | 2 | 2 |
| B. OmniVoice | **4** | **4** | **4** | **4** | **4** |
| C. F5-TTS (Persian fine-tune for fa, base model for en) | 1 | 1 | 1 | 3 | 3 |

## Decision
- **Main engine: OmniVoice**, run on a free Colab GPU. It scored best on every measure, in both languages.
- Fish Audio is dropped as the main engine (weak Farsi pronunciation).
- F5-TTS is dropped for Farsi (unusable). Its English output (3/5) is not needed.

## Next steps
1. Try the Persian-tuned checkpoint `C1Tech/OmniVoice_Persian_TTS` against the base `k2-fsa/OmniVoice` for Farsi.
2. Test mood clips (calm, excited, scary, whisper) as references to see if OmniVoice carries the mood.
3. Build the Colab voice server around OmniVoice (Phase 3).
