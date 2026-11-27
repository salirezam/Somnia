#!/usr/bin/env python3
"""
Export mehdi-hf/cilla-mini (Pocket-TTS / Mimi architecture) to modular ONNX files
for 100% offline on-device Persian voice cloning in Somnia Android.

Prerequisites:
    1. Visit https://huggingface.co/mehdi-hf/cilla-mini and accept the gated model terms.
    2. Install dependencies:
           pip install "pocket-tts>=4.0.1" torch onnx onnxruntime huggingface_hub sentencepiece
    3. Authenticate with Hugging Face:
           hf auth login   (or set HF_TOKEN environment variable)

Usage:
    python tools/export_cilla_mini_onnx.py --output ./cilla_mini_onnx --quantize-int8 --zip

Then either:
    - Copy cilla_mini_onnx.zip to your Android phone and import it inside Somnia
      (Voices tab -> Cilla-Mini Local -> Import ONNX Bundle), OR
    - Copy the exported files directly into:
      android/app/src/main/assets/cilla_mini/
      before building the APK.
"""

from __future__ import annotations

import argparse
import json
import os
import shutil
import sys
import zipfile
from pathlib import Path
from typing import Any, Dict, List, Tuple


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Export mehdi-hf/cilla-mini to modular ONNX bundle for Somnia Android"
    )
    parser.add_argument(
        "--repo",
        default="mehdi-hf/cilla-mini",
        help="Hugging Face model repository ID (default: mehdi-hf/cilla-mini)",
    )
    parser.add_argument(
        "--local-dir",
        default="",
        help="Optional local directory containing already-downloaded model files",
    )
    parser.add_argument(
        "--output",
        default="./cilla_mini_onnx",
        help="Output directory for exported ONNX bundle (default: ./cilla_mini_onnx)",
    )
    parser.add_argument(
        "--opset",
        type=int,
        default=17,
        help="ONNX opset version (default: 17)",
    )
    parser.add_argument(
        "--quantize-int8",
        action="store_true",
        help="Apply dynamic INT8 quantization to flow_lm and mimi_decoder (keeps mimi_encoder FP32)",
    )
    parser.add_argument(
        "--zip",
        action="store_true",
        help="Package the exported bundle into <output>.zip for easy import on Android",
    )
    parser.add_argument(
        "--verify",
        action="store_true",
        help="Run a quick ONNX Runtime smoke check on all exported graphs after export",
    )
    return parser.parse_args()


def flatten_state_dict(state: Any, prefix: str = "state") -> Tuple[List[str], List[Any]]:
    """Flatten nested dict/list/tuple of PyTorch tensors into ordered (names, tensors)."""
    import torch

    names: List[str] = []
    tensors: List[Any] = []

    def _walk(obj: Any, path: str) -> None:
        if isinstance(obj, torch.Tensor):
            names.append(path)
            tensors.append(obj)
        elif isinstance(obj, dict):
            for k in sorted(obj.keys()):
                _walk(obj[k], f"{path}_{k}")
        elif isinstance(obj, (list, tuple)):
            for idx, item in enumerate(obj):
                _walk(item, f"{path}_{idx}")

    _walk(state, prefix)
    return names, tensors


def unflatten_state_dict(template: Any, flat_tensors: List[Any]) -> Any:
    """Reconstruct nested state structure from a flat list of tensors matching template."""
    import torch

    it = iter(flat_tensors)

    def _rebuild(obj: Any) -> Any:
        if isinstance(obj, torch.Tensor):
            return next(it)
        if isinstance(obj, dict):
            return {k: _rebuild(obj[k]) for k in sorted(obj.keys())}
        if isinstance(obj, tuple):
            return tuple(_rebuild(item) for item in obj)
        if isinstance(obj, list):
            return [_rebuild(item) for item in obj]
        return obj

    return _rebuild(template)


def export_tokenizer_json(model_dir: Path, output_path: Path) -> Dict[str, Any]:
    """
    Convert SentencePiece .model (or existing tokenizer.json) into Somnia's
    lightweight JSON format so Android can tokenize in pure Kotlin without JNI.
    """
    spm_candidates = list(model_dir.rglob("*.model"))
    if spm_candidates:
        import sentencepiece as spm

        sp = spm.SentencePieceProcessor()
        sp.Load(str(spm_candidates[0]))
        vocab = []
        for i in range(sp.GetPieceSize()):
            vocab.append(
                {
                    "piece": sp.IdToPiece(i),
                    "score": float(sp.GetScore(i)),
                }
            )
        payload = {
            "type": "sentencepiece_unigram",
            "unk_id": int(sp.unk_id()),
            "bos_id": int(sp.bos_id()),
            "eos_id": int(sp.eos_id()),
            "pad_id": int(sp.pad_id()),
            "vocab_size": len(vocab),
            "vocab": vocab,
        }
        output_path.write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
        print(f"[OK] Exported SentencePiece tokenizer ({len(vocab)} pieces) -> {output_path}")
        return payload

    tok_candidates = list(model_dir.rglob("tokenizer.json"))
    if tok_candidates:
        raw = json.loads(tok_candidates[0].read_text(encoding="utf-8"))
        # Convert HuggingFace Unigram tokenizer.json into Somnia's flat format if needed
        model_sec = raw.get("model", {})
        if isinstance(model_sec.get("vocab"), list) and model_sec["vocab"]:
            first = model_sec["vocab"][0]
            if isinstance(first, list) and len(first) == 2:
                vocab = [{"piece": p, "score": float(s)} for p, s in model_sec["vocab"]]
                payload = {
                    "type": "sentencepiece_unigram",
                    "unk_id": int(model_sec.get("unk_id", 0)),
                    "bos_id": 1,
                    "eos_id": 2,
                    "pad_id": -1,
                    "vocab_size": len(vocab),
                    "vocab": vocab,
                }
                output_path.write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
                print(f"[OK] Converted HF tokenizer.json ({len(vocab)} pieces) -> {output_path}")
                return payload
        shutil.copy2(tok_candidates[0], output_path)
        print(f"[OK] Copied tokenizer.json -> {output_path}")
        return raw

    raise FileNotFoundError(
        f"Could not find a SentencePiece .model or tokenizer.json inside {model_dir}"
    )


def maybe_quantize(onnx_path: Path, quantize_int8: bool) -> None:
    if not quantize_int8:
        return
    from onnxruntime.quantization import QuantType, quantize_dynamic

    tmp_q = onnx_path.with_suffix(".int8.onnx")
    quantize_dynamic(
        model_input=str(onnx_path),
        model_output=str(tmp_q),
        weight_type=QuantType.QInt8,
    )
    tmp_q.replace(onnx_path)
    size_mb = onnx_path.stat().st_size / (1024 * 1024)
    print(f"[OK] Quantized INT8: {onnx_path.name} ({size_mb:.1f} MB)")


def verify_bundle(out_dir: Path) -> None:
    import onnxruntime as ort

    required = [
        "mimi_encoder.onnx",
        "text_conditioner.onnx",
        "flow_lm_main.onnx",
        "flow_lm_flow.onnx",
        "mimi_decoder.onnx",
        "tokenizer.json",
        "cilla_config.json",
    ]
    print("\n--- Verifying exported ONNX bundle ---")
    for name in required:
        p = out_dir / name
        if not p.exists():
            raise FileNotFoundError(f"Missing required artifact: {p}")
        if name.endswith(".onnx"):
            sess = ort.InferenceSession(str(p), providers=["CPUExecutionProvider"])
            in_desc = [(i.name, i.shape, i.type) for i in sess.get_inputs()]
            out_desc = [(o.name, o.shape, o.type) for o in sess.get_outputs()]
            size_mb = p.stat().st_size / (1024 * 1024)
            print(f"[VERIFIED] {name} ({size_mb:.1f} MB) | inputs={len(in_desc)} outputs={len(out_desc)}")
        else:
            print(f"[VERIFIED] {name} ({p.stat().st_size} bytes)")


def main() -> int:
    args = parse_args()

    try:
        import torch
        import torch.nn as nn
        from huggingface_hub import snapshot_download
        from pocket_tts import TTSModel
    except ImportError as exc:
        print(
            f"[ERROR] Missing dependency: {exc}\n"
            'Install with: pip install "pocket-tts>=4.0.1" torch onnx onnxruntime huggingface_hub sentencepiece',
            file=sys.stderr,
        )
        return 1

    out_dir = Path(args.output).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)

    # 1. Resolve local model directory (download from HF if needed)
    if args.local_dir:
        model_dir = Path(args.local_dir).resolve()
    else:
        print(f"[INFO] Downloading {args.repo} from Hugging Face...")
        model_dir = Path(
            snapshot_download(
                repo_id=args.repo,
                ignore_patterns=["phonon/*"],
            )
        )
    print(f"[INFO] Using model directory: {model_dir}")

    # 2. Load Cilla-Mini via pocket-tts
    print("[INFO] Loading Pocket-TTS / Cilla-Mini model...")
    if hasattr(TTSModel, "load_model"):
        tts = TTSModel.load_model(str(model_dir))
    else:
        tts = TTSModel.from_pretrained(str(model_dir))
    tts.eval()

    flow_lm = tts.flow_lm
    mimi = tts.mimi
    sample_rate = int(getattr(tts, "sample_rate", 24000))
    frame_size = int(getattr(mimi, "frame_size", 1920))
    latent_dim = int(getattr(flow_lm, "ldim", 32))
    lsd_steps = int(getattr(tts, "lsd_decode_steps", 1))

    # 3. Export tokenizer.json
    export_tokenizer_json(model_dir, out_dir / "tokenizer.json")

    # 4. Export mimi_encoder.onnx (kept FP32 for voice-cloning fidelity)
    print("[INFO] Exporting mimi_encoder.onnx...")

    class MimiEncoderWrapper(nn.Module):
        def __init__(self, mimi_mod: nn.Module, speaker_proj: nn.Module):
            super().__init__()
            self.mimi = mimi_mod
            self.speaker_proj = speaker_proj

        def forward(self, audio: torch.Tensor) -> torch.Tensor:
            # audio: [1, 1, N] at 24kHz -> latents -> projected conditioning [1, T, D]
            latents = self.mimi.encode_to_latent(audio)
            return self.speaker_proj(latents.transpose(1, 2))

    mimi_enc_wrapper = MimiEncoderWrapper(mimi, flow_lm.speaker_proj_weight if hasattr(flow_lm, "speaker_proj_weight") and isinstance(flow_lm.speaker_proj_weight, nn.Module) else nn.Linear(latent_dim, flow_lm.dim)).eval()
    # If speaker_proj_weight is a raw Parameter, wrap matmul directly
    if hasattr(flow_lm, "speaker_proj_weight") and not isinstance(flow_lm.speaker_proj_weight, nn.Module):
        class MimiEncoderParamWrapper(nn.Module):
            def __init__(self, mimi_mod: nn.Module, weight: torch.Tensor):
                super().__init__()
                self.mimi = mimi_mod
                self.weight = weight

            def forward(self, audio: torch.Tensor) -> torch.Tensor:
                latents = self.mimi.encode_to_latent(audio)
                return torch.nn.functional.linear(latents.transpose(1, 2), self.weight)

        mimi_enc_wrapper = MimiEncoderParamWrapper(mimi, flow_lm.speaker_proj_weight).eval()

    dummy_audio = torch.zeros(1, 1, frame_size * 10, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            mimi_enc_wrapper,
            (dummy_audio,),
            str(out_dir / "mimi_encoder.onnx"),
            opset_version=args.opset,
            input_names=["audio"],
            output_names=["conditioning"],
            dynamic_axes={"audio": {2: "num_samples"}, "conditioning": {1: "frames"}},
        )
    print(f"[OK] Exported mimi_encoder.onnx")

    # 5. Export text_conditioner.onnx
    print("[INFO] Exporting text_conditioner.onnx...")

    class TextConditionerWrapper(nn.Module):
        def __init__(self, conditioner: nn.Module):
            super().__init__()
            self.conditioner = conditioner

        def forward(self, token_ids: torch.Tensor) -> torch.Tensor:
            return self.conditioner.embed(token_ids)

    text_cond_wrapper = TextConditionerWrapper(flow_lm.conditioner).eval()
    dummy_tokens = torch.tensor([[1, 10, 20, 30, 2]], dtype=torch.long)
    with torch.no_grad():
        torch.onnx.export(
            text_cond_wrapper,
            (dummy_tokens,),
            str(out_dir / "text_conditioner.onnx"),
            opset_version=args.opset,
            input_names=["token_ids"],
            output_names=["embeddings"],
            dynamic_axes={"token_ids": {1: "seq_len"}, "embeddings": {1: "seq_len"}},
        )
    print(f"[OK] Exported text_conditioner.onnx")

    # 6. Export flow_lm_main.onnx (stateful transformer backbone)
    print("[INFO] Exporting flow_lm_main.onnx...")
    init_lm_state = flow_lm.init_state(batch_size=1, sequence_length=1000)
    lm_state_names, lm_state_tensors = flatten_state_dict(init_lm_state, prefix="state")
    lm_out_state_names = [f"out_{n}" for n in lm_state_names]

    class FlowLmMainWrapper(nn.Module):
        def __init__(self, lm: nn.Module, template_state: Any):
            super().__init__()
            self.lm = lm
            self.template_state = template_state

        def forward(
            self,
            sequence: torch.Tensor,
            text_embeddings: torch.Tensor,
            *flat_states: torch.Tensor,
        ):
            state = unflatten_state_dict(self.template_state, list(flat_states))
            cond, eos_logit = self.lm.forward_backbone(sequence, text_embeddings, model_state=state)
            _, out_tensors = flatten_state_dict(state, prefix="state")
            return (cond, eos_logit, *out_tensors)

    dummy_seq = torch.full((1, 1, latent_dim), float("nan"), dtype=torch.float32)
    dummy_emb = torch.zeros(1, 0, flow_lm.dim, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            FlowLmMainWrapper(flow_lm, init_lm_state).eval(),
            (dummy_seq, dummy_emb, *lm_state_tensors),
            str(out_dir / "flow_lm_main.onnx"),
            opset_version=args.opset,
            input_names=["sequence", "text_embeddings", *lm_state_names],
            output_names=["conditioning", "eos_logit", *lm_out_state_names],
            dynamic_axes={
                "sequence": {1: "seq_len"},
                "text_embeddings": {1: "text_len"},
            },
        )
    maybe_quantize(out_dir / "flow_lm_main.onnx", args.quantize_int8)
    print(f"[OK] Exported flow_lm_main.onnx")

    # 7. Export flow_lm_flow.onnx (1-step drifting / Euler flow head)
    print("[INFO] Exporting flow_lm_flow.onnx...")

    class FlowHeadWrapper(nn.Module):
        def __init__(self, flow_net: nn.Module):
            super().__init__()
            self.flow_net = flow_net

        def forward(
            self,
            c: torch.Tensor,
            s: torch.Tensor,
            t: torch.Tensor,
            x: torch.Tensor,
        ) -> torch.Tensor:
            return self.flow_net(c, s, t, x)

    cond_dim = int(getattr(flow_lm, "dim", 64))
    dummy_c = torch.zeros(1, cond_dim, dtype=torch.float32)
    dummy_s = torch.zeros(1, 1, dtype=torch.float32)
    dummy_t = torch.ones(1, 1, dtype=torch.float32)
    dummy_x = torch.randn(1, latent_dim, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            FlowHeadWrapper(flow_lm.flow_net).eval(),
            (dummy_c, dummy_s, dummy_t, dummy_x),
            str(out_dir / "flow_lm_flow.onnx"),
            opset_version=args.opset,
            input_names=["c", "s", "t", "x"],
            output_names=["velocity"],
        )
    maybe_quantize(out_dir / "flow_lm_flow.onnx", args.quantize_int8)
    print(f"[OK] Exported flow_lm_flow.onnx")

    # 8. Export mimi_decoder.onnx (stateful streaming waveform decoder)
    print("[INFO] Exporting mimi_decoder.onnx...")
    init_dec_state = mimi.init_state(batch_size=1, sequence_length=1000)
    dec_state_names, dec_state_tensors = flatten_state_dict(init_dec_state, prefix="state")
    dec_out_state_names = [f"out_{n}" for n in dec_state_names]

    class MimiDecoderWrapper(nn.Module):
        def __init__(self, mimi_mod: nn.Module, template_state: Any):
            super().__init__()
            self.mimi = mimi_mod
            self.template_state = template_state

        def forward(self, latent: torch.Tensor, *flat_states: torch.Tensor):
            state = unflatten_state_dict(self.template_state, list(flat_states))
            # latent: [1, N, latent_dim] -> mimi expects [1, latent_dim, N]
            wav = self.mimi.decode_from_latent(latent.transpose(1, 2), model_state=state)
            _, out_tensors = flatten_state_dict(state, prefix="state")
            return (wav, *out_tensors)

    dummy_latent = torch.zeros(1, 1, latent_dim, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            MimiDecoderWrapper(mimi, init_dec_state).eval(),
            (dummy_latent, *dec_state_tensors),
            str(out_dir / "mimi_decoder.onnx"),
            opset_version=args.opset,
            input_names=["latent", *dec_state_names],
            output_names=["audio", *dec_out_state_names],
            dynamic_axes={"latent": {1: "num_frames"}, "audio": {2: "num_samples"}},
        )
    maybe_quantize(out_dir / "mimi_decoder.onnx", args.quantize_int8)
    print(f"[OK] Exported mimi_decoder.onnx")

    # 9. Write Somnia config metadata
    config = {
        "model_repo": args.repo,
        "sample_rate": sample_rate,
        "frame_size": frame_size,
        "latent_dim": latent_dim,
        "lsd_steps": lsd_steps,
        "temperature": 0.7,
        "eos_threshold": -4.0,
        "min_frames": 8,
        "max_frames_per_chunk": 450,
        "quantized_int8": bool(args.quantize_int8),
    }
    (out_dir / "cilla_config.json").write_text(
        json.dumps(config, indent=2, ensure_ascii=False),
        encoding="utf-8",
    )
    print(f"[OK] Wrote cilla_config.json")

    if args.verify:
        verify_bundle(out_dir)

    if args.zip:
        zip_path = out_dir.with_suffix(".zip")
        with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            for item in sorted(out_dir.iterdir()):
                if item.is_file():
                    zf.write(item, arcname=item.name)
        zip_mb = zip_path.stat().st_size / (1024 * 1024)
        print(f"\n[DONE] Created Android import bundle: {zip_path} ({zip_mb:.1f} MB)")
        print("Import this ZIP inside Somnia -> Voices -> Cilla-Mini Local -> Import ONNX Bundle.")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
