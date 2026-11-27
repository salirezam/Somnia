#!/usr/bin/env python3
"""
Export mehdi-hf/cilla-mini (pocket-tts>=4.0.1 / Mimi architecture) to modular ONNX files
for 100% offline on-device Persian voice cloning in Somnia Android.

Prerequisites:
    1. Visit https://huggingface.co/mehdi-hf/cilla-mini and accept the gated model terms.
    2. Install dependencies:
           pip install "pocket-tts>=4.0.1" torch onnx onnxruntime huggingface_hub sentencepiece pyyaml
    3. Authenticate with Hugging Face:
           hf auth login   (or set HF_TOKEN environment variable)

Usage:
    python tools/export_cilla_mini_onnx.py --output android/app/src/main/assets/cilla_mini --quantize-int8 --verify
"""

from __future__ import annotations

import argparse
import json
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
        "--config",
        default="",
        help="Optional local path to config.yaml",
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
        help="Run an ONNX Runtime verification check on all exported graphs after export",
    )
    return parser.parse_args()


def flatten_state_dict(state: Any, prefix: str = "state") -> Tuple[List[str], List[Any]]:
    """Flatten nested dict/list/tuple of PyTorch tensors into ordered (names, tensors)."""
    import torch

    names: List[str] = []
    tensors: List[Any] = []

    def _walk(obj: Any, path: str) -> None:
        if isinstance(obj, torch.Tensor):
            safe_name = path.replace(".", "_")
            names.append(safe_name)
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


def export_tokenizer_json(sp_processor: Any, output_path: Path) -> Dict[str, Any]:
    """Export SentencePiece processor to Somnia's pure-Kotlin JSON format."""
    vocab = []
    for i in range(sp_processor.GetPieceSize()):
        vocab.append(
            {
                "piece": sp_processor.IdToPiece(i),
                "score": float(sp_processor.GetScore(i)),
            }
        )
    payload = {
        "type": "sentencepiece_unigram",
        "unk_id": int(sp_processor.unk_id()),
        "bos_id": int(sp_processor.bos_id()),
        "eos_id": int(sp_processor.eos_id()),
        "pad_id": int(sp_processor.pad_id()),
        "vocab_size": len(vocab),
        "vocab": vocab,
    }
    output_path.write_text(json.dumps(payload, ensure_ascii=False), encoding="utf-8")
    print(f"[OK] Exported SentencePiece tokenizer ({len(vocab)} pieces) -> {output_path}")
    return payload


def maybe_quantize(onnx_path: Path, quantize_int8: bool) -> None:
    if not quantize_int8:
        return
    from onnxruntime.quantization import QuantType, quantize_dynamic

    tmp_q = onnx_path.with_suffix(".int8.onnx")
    quantize_dynamic(
        model_input=str(onnx_path),
        model_output=str(tmp_q),
        weight_type=QuantType.QInt8,
        op_types_to_quantize=["MatMul", "Gemm"],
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
    total_bytes = 0
    for name in required:
        p = out_dir / name
        if not p.exists():
            raise FileNotFoundError(f"Missing required artifact: {p}")
        total_bytes += p.stat().st_size
        if name.endswith(".onnx"):
            sess = ort.InferenceSession(str(p), providers=["CPUExecutionProvider"])
            in_desc = [(i.name, i.shape) for i in sess.get_inputs()]
            out_desc = [(o.name, o.shape) for o in sess.get_outputs()]
            size_mb = p.stat().st_size / (1024 * 1024)
            print(
                f"[VERIFIED] {name} ({size_mb:.2f} MB) | inputs={len(in_desc)} outputs={len(out_desc)}"
            )
        else:
            print(f"[VERIFIED] {name} ({p.stat().st_size} bytes)")
    print(f"[TOTAL] Bundle size: {total_bytes / (1024 * 1024):.2f} MB")


def main() -> int:
    args = parse_args()

    try:
        import torch
        import torch.nn as nn
        import torch.nn.functional as F
        from huggingface_hub import hf_hub_download
        from pocket_tts import TTSModel
        from pocket_tts.modules.stateful_module import increment_steps, init_states
    except ImportError as exc:
        print(
            f"[ERROR] Missing dependency: {exc}\n"
            'Install with: pip install "pocket-tts>=4.0.1" torch onnx onnxruntime huggingface_hub sentencepiece',
            file=sys.stderr,
        )
        return 1

    out_dir = Path(args.output).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)

    config_path = args.config or hf_hub_download(args.repo, "config.yaml")
    print(f"[INFO] Loading Cilla-Mini from config: {config_path}")
    tts = TTSModel.load_model(config=config_path, temp=0.3, eos_threshold=-2.0)
    tts.eval()

    flow_lm = tts.flow_lm
    mimi = tts.mimi
    sample_rate = int(tts.config.mimi.sample_rate)
    frame_rate = float(tts.config.mimi.frame_rate)
    frame_size = int(round(sample_rate / frame_rate))
    latent_dim = int(flow_lm.ldim)
    flow_type = str(getattr(flow_lm, "flow_type", "drifting"))
    z_dim = int(flow_lm.z_proj.out_features) if flow_lm.z_proj is not None else int(flow_lm.dim)
    lsd_steps = 1 if flow_type in ("drifting", "pointwise") else int(tts.sampler_decode_steps)

    # 1. Export tokenizer.json
    export_tokenizer_json(flow_lm.conditioner.tokenizer.sp, out_dir / "tokenizer.json")

    # 2. Export mimi_encoder.onnx (kept FP32 for voice-cloning fidelity, bakes speaker_proj & bos_before_voice)
    print("[INFO] Exporting mimi_encoder.onnx...")

    class MimiEncoderWrapper(nn.Module):
        def __init__(self, mimi_mod: nn.Module, lm: nn.Module):
            super().__init__()
            self.mimi = mimi_mod
            self.speaker_proj_weight = lm.speaker_proj_weight
            self.insert_bos = bool(getattr(lm, "insert_bos_before_voice", False))
            if self.insert_bos:
                self.bos_before_voice = lm.bos_before_voice

        def forward(self, audio: torch.Tensor) -> torch.Tensor:
            latents = self.mimi.encode_to_latent(audio).to(torch.float32)
            cond = F.linear(latents, self.speaker_proj_weight)
            if self.insert_bos:
                cond = torch.cat([self.bos_before_voice, cond], dim=1)
            return cond

    dummy_audio = torch.zeros(1, 1, frame_size * 10, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            MimiEncoderWrapper(mimi, flow_lm).eval(),
            (dummy_audio,),
            str(out_dir / "mimi_encoder.onnx"),
            opset_version=args.opset,
            dynamo=False,
            input_names=["audio"],
            output_names=["conditioning"],
            dynamic_axes={"audio": {2: "num_samples"}, "conditioning": {1: "frames"}},
        )
    print(f"[OK] Exported mimi_encoder.onnx ({(out_dir / 'mimi_encoder.onnx').stat().st_size / 1048576:.2f} MB)")

    # 3. Export text_conditioner.onnx
    print("[INFO] Exporting text_conditioner.onnx...")

    class TextConditionerWrapper(nn.Module):
        def __init__(self, conditioner: nn.Module):
            super().__init__()
            self.conditioner = conditioner

        def forward(self, token_ids: torch.Tensor) -> torch.Tensor:
            return self.conditioner(token_ids)

    dummy_tokens = torch.tensor([[1, 10, 20, 30, 2]], dtype=torch.long)
    with torch.no_grad():
        torch.onnx.export(
            TextConditionerWrapper(flow_lm.conditioner).eval(),
            (dummy_tokens,),
            str(out_dir / "text_conditioner.onnx"),
            opset_version=args.opset,
            dynamo=False,
            input_names=["token_ids"],
            output_names=["embeddings"],
            dynamic_axes={"token_ids": {1: "seq_len"}, "embeddings": {1: "seq_len"}},
        )
    print(f"[OK] Exported text_conditioner.onnx ({(out_dir / 'text_conditioner.onnx').stat().st_size / 1048576:.2f} MB)")

    # 4. Export flow_lm_main.onnx (stateful transformer backbone + bos_emb + out_eos + step increment)
    print("[INFO] Exporting flow_lm_main.onnx...")
    max_seq_len = 800
    init_lm_state = init_states(flow_lm, batch_size=1, sequence_length=max_seq_len)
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
            state = unflatten_state_dict(self.template_state, [t.clone() for t in flat_states])
            seq = torch.where(torch.isnan(sequence), self.lm.bos_emb, sequence)
            input_ = self.lm.input_linear(seq)
            combined = torch.cat([text_embeddings, input_], dim=1)
            out = self.lm.transformer(combined, state)
            if self.lm.out_norm is not None:
                out = self.lm.out_norm(out)
            if self.lm.z_proj is not None:
                out = self.lm.z_proj(out)
            last_h = out[:, -1, :]
            eos_logit = self.lm.out_eos(last_h)
            increment_steps(self.lm, state, increment=combined.shape[1])
            _, out_tensors = flatten_state_dict(state, prefix="state")
            return (last_h, eos_logit, *out_tensors)

    dummy_seq = torch.full((1, 1, latent_dim), float("nan"), dtype=torch.float32)
    dummy_emb = torch.zeros(1, 0, flow_lm.dim, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            FlowLmMainWrapper(flow_lm, init_lm_state).eval(),
            (dummy_seq, dummy_emb, *lm_state_tensors),
            str(out_dir / "flow_lm_main.onnx"),
            opset_version=args.opset,
            dynamo=False,
            input_names=["sequence", "text_embeddings", *lm_state_names],
            output_names=["conditioning", "eos_logit", *lm_out_state_names],
            dynamic_axes={
                "sequence": {1: "seq_len"},
                "text_embeddings": {1: "text_len"},
            },
        )
    maybe_quantize(out_dir / "flow_lm_main.onnx", args.quantize_int8)
    print(f"[OK] Exported flow_lm_main.onnx ({(out_dir / 'flow_lm_main.onnx').stat().st_size / 1048576:.2f} MB)")

    # 5. Export flow_lm_flow.onnx (1-step drifting head for cilla-mini, or LSD head)
    print(f"[INFO] Exporting flow_lm_flow.onnx (flow_type={flow_type})...")

    if flow_type in ("drifting", "pointwise"):
        class DriftingFlowWrapper(nn.Module):
            def __init__(self, flow_net: nn.Module):
                super().__init__()
                self.flow_net = flow_net

            def forward(self, c: torch.Tensor, x: torch.Tensor) -> torch.Tensor:
                return self.flow_net(c, x)

        dummy_c = torch.zeros(1, z_dim, dtype=torch.float32)
        dummy_x = torch.randn(1, latent_dim, dtype=torch.float32)
        with torch.no_grad():
            torch.onnx.export(
                DriftingFlowWrapper(flow_lm.flow_net).eval(),
                (dummy_c, dummy_x),
                str(out_dir / "flow_lm_flow.onnx"),
                opset_version=args.opset,
                dynamo=False,
                input_names=["c", "x"],
                output_names=["latent"],
            )
    else:
        class LsdFlowWrapper(nn.Module):
            def __init__(self, flow_net: nn.Module):
                super().__init__()
                self.flow_net = flow_net

            def forward(self, c: torch.Tensor, s: torch.Tensor, t: torch.Tensor, x: torch.Tensor) -> torch.Tensor:
                return self.flow_net(c, s, t, x)

        dummy_c = torch.zeros(1, z_dim, dtype=torch.float32)
        dummy_s = torch.zeros(1, 1, dtype=torch.float32)
        dummy_t = torch.ones(1, 1, dtype=torch.float32)
        dummy_x = torch.randn(1, latent_dim, dtype=torch.float32)
        with torch.no_grad():
            torch.onnx.export(
                LsdFlowWrapper(flow_lm.flow_net).eval(),
                (dummy_c, dummy_s, dummy_t, dummy_x),
                str(out_dir / "flow_lm_flow.onnx"),
                opset_version=args.opset,
                dynamo=False,
                input_names=["c", "s", "t", "x"],
                output_names=["velocity"],
            )
    maybe_quantize(out_dir / "flow_lm_flow.onnx", args.quantize_int8)
    print(f"[OK] Exported flow_lm_flow.onnx ({(out_dir / 'flow_lm_flow.onnx').stat().st_size / 1048576:.2f} MB)")

    # 6. Export mimi_decoder.onnx (stateful streaming waveform decoder + emb_std/emb_mean denorm)
    print("[INFO] Exporting mimi_decoder.onnx...")
    init_dec_state = init_states(mimi, batch_size=1, sequence_length=1000)
    dec_state_names, dec_state_tensors = flatten_state_dict(init_dec_state, prefix="state")
    dec_out_state_names = [f"out_{n}" for n in dec_state_names]

    class MimiDecoderWrapper(nn.Module):
        def __init__(self, mimi_mod: nn.Module, emb_std: torch.Tensor, emb_mean: torch.Tensor, template_state: Any):
            super().__init__()
            self.mimi = mimi_mod
            self.register_buffer("emb_std", emb_std.clone())
            self.register_buffer("emb_mean", emb_mean.clone())
            self.template_state = template_state

        def forward(self, latent: torch.Tensor, *flat_states: torch.Tensor):
            state = unflatten_state_dict(self.template_state, [t.clone() for t in flat_states])
            denorm = latent * self.emb_std + self.emb_mean
            wav = self.mimi.decode_from_latent(denorm, state)
            increment_steps(self.mimi, state, increment=latent.shape[1])
            _, out_tensors = flatten_state_dict(state, prefix="state")
            return (wav, *out_tensors)

    dummy_latent = torch.zeros(1, 1, latent_dim, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            MimiDecoderWrapper(mimi, flow_lm.emb_std, flow_lm.emb_mean, init_dec_state).eval(),
            (dummy_latent, *dec_state_tensors),
            str(out_dir / "mimi_decoder.onnx"),
            opset_version=args.opset,
            dynamo=False,
            input_names=["latent", *dec_state_names],
            output_names=["audio", *dec_out_state_names],
            dynamic_axes={"latent": {1: "num_frames"}, "audio": {2: "num_samples"}},
        )
    maybe_quantize(out_dir / "mimi_decoder.onnx", args.quantize_int8)
    print(f"[OK] Exported mimi_decoder.onnx ({(out_dir / 'mimi_decoder.onnx').stat().st_size / 1048576:.2f} MB)")

    # 7. Write Somnia config metadata
    config = {
        "model_repo": args.repo,
        "sample_rate": sample_rate,
        "frame_size": frame_size,
        "latent_dim": latent_dim,
        "flow_type": flow_type,
        "lsd_steps": lsd_steps,
        "temperature": 0.3,
        "eos_threshold": -2.0,
        "min_frames": 6,
        "max_frames_per_chunk": 450,
        "quantized_int8": bool(args.quantize_int8),
    }
    (out_dir / "cilla_config.json").write_text(
        json.dumps(config, indent=2, ensure_ascii=False),
        encoding="utf-8",
    )
    print("[OK] Wrote cilla_config.json")

    if args.verify:
        verify_bundle(out_dir)

    if args.zip:
        zip_path = out_dir.with_suffix(".zip")
        with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            for item in sorted(out_dir.iterdir()):
                if item.is_file():
                    zf.write(item, arcname=item.name)
        zip_mb = zip_path.stat().st_size / (1024 * 1024)
        print(f"\n[DONE] Created Android import bundle: {zip_path} ({zip_mb:.2f} MB)")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
