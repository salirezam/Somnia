# Cilla-Mini On-Device Persian Voice Cloning for Somnia

[`mehdi-hf/cilla-mini`](https://huggingface.co/mehdi-hf/cilla-mini) is an ultra-lightweight **18.2M-parameter** Persian (Farsi) text-to-speech and zero-shot voice-cloning model (plus a 9.7M Mimi voice encoder) built on Kyutai's Pocket-TTS architecture.

Because the Hugging Face repository is **gated** (CC BY-NC 4.0 license), Somnia does not redistribute the model weights directly. Instead, you export the ONNX bundle once on your PC and either import the `.zip` into the app or bundle it into your personal APK build.

## 1. Export the ONNX Bundle on PC

1. Visit <https://huggingface.co/mehdi-hf/cilla-mini> and accept the license terms.
2. Install Python dependencies:
   ```bash
   pip install "pocket-tts>=4.0.1" torch onnx onnxruntime huggingface_hub sentencepiece
   ```
3. Log in to Hugging Face:
   ```bash
   hf auth login
   ```
4. Run the export script (with optional INT8 quantization to shrink the bundle to ~50–65 MB):
   ```bash
   python tools/export_cilla_mini_onnx.py --output ./cilla_mini_onnx --quantize-int8 --zip --verify
   ```

## 2. Install into Somnia Android

Choose either method:

* **Method A — Runtime Import (Recommended, keeps APK small):**
  1. Copy `cilla_mini_onnx.zip` to your Android phone (or host it on your LAN/private server).
  2. Open Somnia → **Voices** tab → **Cilla-Mini Local** (or select **Cilla-Mini Local** as the voice engine in any story sheet).
  3. Tap **Import ONNX Bundle (.zip)** and pick `cilla_mini_onnx.zip` (or enter its URL and tap **Download**).

* **Method B — Bundle into Personal APK:**
  1. Copy the exported files (`mimi_encoder.onnx`, `text_conditioner.onnx`, `flow_lm_main.onnx`, `flow_lm_flow.onnx`, `mimi_decoder.onnx`, `tokenizer.json`, `cilla_config.json`) into:
     ```
     android/app/src/main/assets/cilla_mini/
     ```
  2. Rebuild the APK; Somnia will automatically unpack and initialize the model on first launch.
