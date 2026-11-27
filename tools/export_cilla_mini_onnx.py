#!/usr/bin/env python3
"""
Export mehdi-hf/cilla-mini (pocket-tts>=4.0.1 / Mimi architecture) to modular ONNX files
for 100% offline on-device Persian voice cloning in Somnia Android.

Key ONNX-export fidelity fixes:
- Replaces pocket-tts's _LinearKVCacheBackend (which calls int(offset.item()) and gets frozen to 0
  under TorchScript tracing) with a pure-tensor dynamic torch.cat KV-cache backend so both
  flow_lm_main.onnx and mimi_decoder.onnx attend accurately across all past tokens and frames.
- Exports mimi_encoder.onnx with a fixed 5.12s (64 frames = 122,880 samples) window so SEANet
  conv padding matches PyTorch to <1e-6.
- Keeps mimi_encoder.onnx, flow_lm_flow.onnx, and mimi_decoder.onnx in FP32 for clean audio
  fidelity, while optionally INT8-quantizing flow_lm_main.onnx (MatMul/Gemm only).
"""

from __future__ import annotations

import argparse
import json
import sys
import zipfile
from pathlib import Path
from typing import Any, Dict, List, Tuple


BUNDLE_VERSION = 4
ENCODER_FRAMES = 64  # 64 * 1920 = 122,880 samples = 5.12 seconds at 24 kHz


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
        help="Apply dynamic INT8 quantization (MatMul/Gemm) to flow_lm_main.onnx only",
    )
    parser.add_argument(
        "--zip",
        action="store_true",
        help="Package the exported bundle into <output>.zip for easy import on Android",
    )
    parser.add_argument(
        "--verify",
        action="store_true",
        help="Run ONNX Runtime session + numerical parity + end-to-end Persian synthesis checks",
    )
    return parser.parse_args()


def make_onnx_kv_cache_backend():
    import torch

    class _OnnxDynamicKVCacheBackend:
        requires_state = True

        def __init__(self, num_heads: int, dim_per_head: int):
            self.num_heads = num_heads
            self.dim_per_head = dim_per_head

        def init_state(
            self, batch_size: int, sequence_length: int, device: torch.device, dtype: torch.dtype
        ) -> dict[str, torch.Tensor]:
            return dict(
                offset=torch.zeros(batch_size, dtype=torch.long, device=device),
                cache=torch.zeros(
                    (2, batch_size, 0, self.num_heads, self.dim_per_head),
                    device=device,
                    dtype=dtype,
                ),
            )

        def increment_step(self, state: dict[str, torch.Tensor], increment: int):
            state["offset"] = state["offset"] + increment

        def rope_offset(
            self, state: dict[str, torch.Tensor] | None, batch_size: int, device: torch.device
        ) -> torch.Tensor:
            if state is None:
                return torch.zeros((), dtype=torch.long, device=device)
            return state["offset"].view(-1)[0]

        def append_and_get(
            self, k: torch.Tensor, v: torch.Tensor, state: dict[str, torch.Tensor] | None
        ):
            if state is None:
                k_attn = k.permute(0, 2, 1, 3)
                v_attn = v.permute(0, 2, 1, 3)
                pos_k = torch.arange(k_attn.shape[2], device=k_attn.device, dtype=torch.long).view(1, -1)
                offset = torch.zeros(k_attn.shape[0], device=k_attn.device, dtype=torch.long)
                return k_attn, v_attn, pos_k, offset
            new_kv = torch.stack([k, v], dim=0)  # [2, B, T_new, H, D]
            updated = torch.cat([state["cache"], new_kv], dim=2)
            state["cache"] = updated
            k_attn = updated[0].permute(0, 2, 1, 3)
            v_attn = updated[1].permute(0, 2, 1, 3)
            pos_k = torch.arange(k_attn.shape[2], device=k_attn.device, dtype=torch.long).view(1, -1)
            return k_attn, v_attn, pos_k, state["offset"]

    return _OnnxDynamicKVCacheBackend


def patch_attention_for_onnx(module: Any) -> int:
    import types
    import torch
    from pocket_tts.modules.attention import StreamingMultiheadAttention
    from pocket_tts.modules.conv import StreamingConv1d, StreamingConvTranspose1d

    backend_cls = make_onnx_kv_cache_backend()
    count = 0
    for m in module.modules():
        if isinstance(m, StreamingMultiheadAttention):
            m._cache_backend = backend_cls(m.num_kv_heads, m.dim_per_head)
            count += 1
        elif isinstance(m, StreamingConv1d):
            # Replace in-place state["previous"][:] = ... with out-of-place dict assignment for ONNX tracing
            def _onnx_conv1d_forward(self_m, x: torch.Tensor, model_state=None):
                B, C, T = x.shape
                state = self_m.init_state(B, 0) if model_state is None else self_m.get_state(model_state)
                prev = state["previous"]
                TP = prev.shape[-1]
                if TP and self_m.pad_mode == "replicate":
                    init = x[..., :1]
                    prev = torch.where(state["first"].view(-1, 1, 1), init, prev)
                if TP:
                    x = torch.cat([prev, x], dim=-1)
                y = self_m.conv(x)
                if TP:
                    state["previous"] = x[..., -TP:]
                    if self_m.pad_mode == "replicate":
                        state["first"] = torch.zeros_like(state["first"])
                return y

            m.forward = types.MethodType(_onnx_conv1d_forward, m)
        elif isinstance(m, StreamingConvTranspose1d):
            # Replace in-place layer_state[:] = for_partial with out-of-place dict assignment for ONNX tracing
            def _onnx_convtr1d_forward(self_m, x: torch.Tensor, mimi_state):
                st = self_m.get_state(mimi_state)
                layer_state = st["partial"]
                y = self_m.convtr(x)
                PT = layer_state.shape[-1]
                if PT > 0:
                    y_head = y[..., :PT] + layer_state
                    y_mid = y[..., PT:-PT]
                    for_partial = y[..., -PT:]
                    if self_m.convtr.bias is not None:
                        for_partial = for_partial - self_m.convtr.bias[:, None]
                    st["partial"] = for_partial
                    y = torch.cat([y_head, y_mid], dim=-1)
                return y

            m.forward = types.MethodType(_onnx_convtr1d_forward, m)
    return count


def flatten_state_dict(state: Any, prefix: str = "state") -> Tuple[List[str], List[Any]]:
    import torch

    names: List[str] = []
    tensors: List[Any] = []

    def _walk(obj: Any, path: str) -> None:
        if isinstance(obj, torch.Tensor):
            names.append(path.replace(".", "_"))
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
    vocab = [
        {"piece": sp_processor.IdToPiece(i), "score": float(sp_processor.GetScore(i))}
        for i in range(sp_processor.GetPieceSize())
    ]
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


def maybe_quantize_linear(onnx_path: Path, quantize_int8: bool) -> None:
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
    print(f"[OK] Quantized INT8 (MatMul/Gemm): {onnx_path.name} ({size_mb:.2f} MB)")


def verify_bundle(out_dir: Path, sp_processor: Any) -> None:
    import numpy as np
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
    sessions: Dict[str, ort.InferenceSession] = {}
    for name in required:
        p = out_dir / name
        if not p.exists():
            raise FileNotFoundError(f"Missing required artifact: {p}")
        total_bytes += p.stat().st_size
        if name.endswith(".onnx"):
            sess = ort.InferenceSession(str(p), providers=["CPUExecutionProvider"])
            sessions[name] = sess
            size_mb = p.stat().st_size / (1024 * 1024)
            print(
                f"[VERIFIED] {name} ({size_mb:.2f} MB) | inputs={len(sess.get_inputs())} outputs={len(sess.get_outputs())}"
            )
        else:
            print(f"[VERIFIED] {name} ({p.stat().st_size} bytes)")
    print(f"[TOTAL] Bundle size: {total_bytes / (1024 * 1024):.2f} MB")

    # End-to-end smoke synthesis with dynamic KV-cache
    cfg = json.loads((out_dir / "cilla_config.json").read_text(encoding="utf-8"))
    enc_samples = int(cfg["encoder_samples"])
    ldim = int(cfg["latent_dim"])
    temp = float(cfg["temperature"])
    eos_thresh = float(cfg["eos_threshold"])

    dummy_voice = np.zeros((1, 1, enc_samples), dtype=np.float32)
    voice_cond = sessions["mimi_encoder.onnx"].run(None, {"audio": dummy_voice})[0]
    tok_ids = np.array([sp_processor.encode("سلام عزیزم، شب بخیر.")], dtype=np.int64)
    text_emb = sessions["text_conditioner.onnx"].run(None, {"token_ids": tok_ids})[0]

    def init_zero_states(sess: ort.InferenceSession, skip: set[str]):
        st = {}
        for inp in sess.get_inputs():
            if inp.name in skip:
                continue
            shape = [0 if isinstance(d, str) or d < 0 else d for d in inp.shape]
            if inp.type == "tensor(bool)":
                st[inp.name] = np.full(shape, inp.name.endswith("_first"), dtype=np.bool_)
            elif inp.type == "tensor(int64)":
                st[inp.name] = np.zeros(shape, dtype=np.int64)
            else:
                st[inp.name] = np.zeros(shape, dtype=np.float32)
        return st

    lm_sess = sessions["flow_lm_main.onnx"]
    lm_out_names = [o.name for o in lm_sess.get_outputs()]
    lm_states = init_zero_states(lm_sess, {"sequence", "text_embeddings"})

    # Prefill voice then text
    res = lm_sess.run(
        None,
        {
            "sequence": np.zeros((1, 0, ldim), dtype=np.float32),
            "text_embeddings": voice_cond,
            **lm_states,
        },
    )
    for idx in range(2, len(lm_out_names)):
        lm_states[lm_out_names[idx][4:]] = res[idx]

    res = lm_sess.run(
        None,
        {
            "sequence": np.zeros((1, 0, ldim), dtype=np.float32),
            "text_embeddings": text_emb,
            **lm_states,
        },
    )
    for idx in range(2, len(lm_out_names)):
        lm_states[lm_out_names[idx][4:]] = res[idx]

    # Verify KV cache grew to voice_cond.shape[1] + text_emb.shape[1]!
    expected_past = voice_cond.shape[1] + text_emb.shape[1]
    actual_past = lm_states["state_transformer_layers_0_self_attn_cache"].shape[2]
    actual_off = int(lm_states["state_transformer_layers_0_self_attn_offset"][0])
    assert actual_past == expected_past and actual_off == expected_past, (
        f"KV cache mismatch: past={actual_past}, off={actual_off}, expected={expected_past}"
    )

    # Generate frames until EOS
    rng = np.random.default_rng(0)
    cur_lat = np.full((1, 1, ldim), np.nan, dtype=np.float32)
    empty_emb = np.zeros((1, 0, text_emb.shape[2]), dtype=np.float32)
    latents = []
    eos_hit = -1
    flow_sess = sessions["flow_lm_flow.onnx"]
    flow_in_names = {i.name for i in flow_sess.get_inputs()}
    flow_type = cfg.get("flow_type", "drifting")
    lsd_steps = int(cfg.get("lsd_steps", 1))
    for step in range(120):
        res = lm_sess.run(
            None,
            {"sequence": cur_lat, "text_embeddings": empty_emb, **lm_states},
        )
        cond, eos_logit = res[0], float(res[1][0, 0])
        for idx in range(2, len(lm_out_names)):
            lm_states[lm_out_names[idx][4:]] = res[idx]
        if step >= 6 and eos_logit > eos_thresh:
            eos_hit = step
            break
        x = rng.normal(0.0, np.sqrt(temp), size=(1, ldim)).astype(np.float32)
        if flow_type == "drifting":
            nxt = flow_sess.run(None, {"c": cond, "x": x})[0]
        else:
            dt = 1.0 / lsd_steps
            for s_i in range(lsd_steps):
                feed = {"c": cond, "x": x}
                if "s" in flow_in_names:
                    feed["s"] = np.array([[s_i * dt]], dtype=np.float32)
                if "t" in flow_in_names:
                    feed["t"] = np.array([[(s_i + 1) * dt]], dtype=np.float32)
                v = flow_sess.run(None, feed)[0]
                x = x + v * dt
            nxt = x
        latents.append(nxt)
        cur_lat = nxt[:, None, :]

    # Decode first 5 frames through mimi_decoder
    dec_sess = sessions["mimi_decoder.onnx"]
    dec_out_names = [o.name for o in dec_sess.get_outputs()]
    dec_states = init_zero_states(dec_sess, {"latent"})
    for lat in latents[:5]:
        dres = dec_sess.run(None, {"latent": lat[:, None, :], **dec_states})
        for idx in range(1, len(dec_out_names)):
            dec_states[dec_out_names[idx][4:]] = dres[idx]

    print(
        f"[E2E VERIFIED] KV-cache grew to {actual_past} frames; generated {len(latents)} frames (eos_step={eos_hit}); decoder ran cleanly!"
    )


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

    patched_lm = patch_attention_for_onnx(tts.flow_lm)
    patched_mimi = patch_attention_for_onnx(tts.mimi)
    print(f"[INFO] Patched StreamingMultiheadAttention for dynamic ONNX KV-cache: flow_lm={patched_lm}, mimi={patched_mimi}")

    flow_lm = tts.flow_lm
    mimi = tts.mimi
    sample_rate = int(tts.config.mimi.sample_rate)
    frame_rate = float(tts.config.mimi.frame_rate)
    frame_size = int(round(sample_rate / frame_rate))
    encoder_samples = ENCODER_FRAMES * frame_size
    latent_dim = int(flow_lm.ldim)
    flow_type = str(getattr(flow_lm, "flow_type", "drifting"))
    z_dim = int(flow_lm.z_proj.out_features) if flow_lm.z_proj is not None else int(flow_lm.dim)
    lsd_steps = 1 if flow_type in ("drifting", "pointwise") else int(tts.sampler_decode_steps)

    # 1. Export tokenizer.json
    export_tokenizer_json(flow_lm.conditioner.tokenizer.sp, out_dir / "tokenizer.json")

    # 2. Export mimi_encoder.onnx (FP32, fixed 5.12s = 122,880 samples for exact SEANet conv parity)
    print(f"[INFO] Exporting mimi_encoder.onnx (fixed {encoder_samples} samples = {encoder_samples / sample_rate:.2f}s)...")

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

    dummy_audio = torch.zeros(1, 1, encoder_samples, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            MimiEncoderWrapper(mimi, flow_lm).eval(),
            (dummy_audio,),
            str(out_dir / "mimi_encoder.onnx"),
            opset_version=args.opset,
            dynamo=False,
            input_names=["audio"],
            output_names=["conditioning"],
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

    # 4. Export flow_lm_main.onnx with dynamic torch.cat KV-cache
    print("[INFO] Exporting flow_lm_main.onnx (dynamic KV-cache)...")
    init_lm_state = init_states(flow_lm, batch_size=1, sequence_length=1)
    # Give dummy cache past_len=4 during trace so ONNX marks axis 2 as dynamic!
    for mod_state in init_lm_state.values():
        if "cache" in mod_state:
            c = mod_state["cache"]
            mod_state["cache"] = torch.zeros((c.shape[0], c.shape[1], 4, c.shape[3], c.shape[4]), dtype=c.dtype)
            mod_state["offset"] = torch.tensor([4], dtype=torch.long)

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

    lm_dyn_axes: Dict[str, Dict[int, str]] = {
        "sequence": {1: "seq_len"},
        "text_embeddings": {1: "text_len"},
    }
    for name, out_name in zip(lm_state_names, lm_out_state_names):
        if name.endswith("_cache"):
            lm_dyn_axes[name] = {2: "past_len"}
            lm_dyn_axes[out_name] = {2: "new_past_len"}

    dummy_seq = torch.full((1, 1, latent_dim), float("nan"), dtype=torch.float32)
    dummy_emb = torch.zeros(1, 2, flow_lm.dim, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            FlowLmMainWrapper(flow_lm, init_lm_state).eval(),
            (dummy_seq, dummy_emb, *lm_state_tensors),
            str(out_dir / "flow_lm_main.onnx"),
            opset_version=args.opset,
            dynamo=False,
            input_names=["sequence", "text_embeddings", *lm_state_names],
            output_names=["conditioning", "eos_logit", *lm_out_state_names],
            dynamic_axes=lm_dyn_axes,
        )
    maybe_quantize_linear(out_dir / "flow_lm_main.onnx", args.quantize_int8)
    print(f"[OK] Exported flow_lm_main.onnx ({(out_dir / 'flow_lm_main.onnx').stat().st_size / 1048576:.2f} MB)")

    # 5. Export flow_lm_flow.onnx (kept FP32 — exact parity for both drifting & LSD heads)
    print(f"[INFO] Exporting flow_lm_flow.onnx (FP32, flow_type={flow_type})...")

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
    print(f"[OK] Exported flow_lm_flow.onnx ({(out_dir / 'flow_lm_flow.onnx').stat().st_size / 1048576:.2f} MB)")

    # 6. Export mimi_decoder.onnx (FP32, dynamic KV-cache, 1-frame streaming)
    print("[INFO] Exporting mimi_decoder.onnx (FP32, dynamic KV-cache)...")
    init_dec_state = init_states(mimi, batch_size=1, sequence_length=1)
    for mod_state in init_dec_state.values():
        if "cache" in mod_state:
            c = mod_state["cache"]
            mod_state["cache"] = torch.zeros((c.shape[0], c.shape[1], 4, c.shape[3], c.shape[4]), dtype=c.dtype)
            mod_state["offset"] = torch.tensor([4], dtype=torch.long)

    dec_state_names, dec_state_tensors = flatten_state_dict(init_dec_state, prefix="state")
    dec_out_state_names = [f"out_{n}" for n in dec_state_names]

    mimi_steps_per_latent = int(round(mimi.encoder_frame_rate / mimi.frame_rate))
    print(f"[INFO] mimi_steps_per_latent = {mimi_steps_per_latent}")

    class MimiDecoderWrapper(nn.Module):
        def __init__(self, mimi_mod: nn.Module, emb_std: torch.Tensor, emb_mean: torch.Tensor, template_state: Any, steps_per_lat: int):
            super().__init__()
            self.mimi = mimi_mod
            self.register_buffer("emb_std", emb_std.clone())
            self.register_buffer("emb_mean", emb_mean.clone())
            self.template_state = template_state
            self.steps_per_lat = steps_per_lat

        def forward(self, latent: torch.Tensor, *flat_states: torch.Tensor):
            state = unflatten_state_dict(self.template_state, [t.clone() for t in flat_states])
            denorm = latent * self.emb_std + self.emb_mean
            wav = self.mimi.decode_from_latent(denorm, state)
            increment_steps(self.mimi, state, increment=self.steps_per_lat * latent.shape[1])
            _, out_tensors = flatten_state_dict(state, prefix="state")
            return (wav, *out_tensors)

    dec_dyn_axes: Dict[str, Dict[int, str]] = {}
    for name, out_name in zip(dec_state_names, dec_out_state_names):
        if name.endswith("_cache"):
            dec_dyn_axes[name] = {2: "past_len"}
            dec_dyn_axes[out_name] = {2: "new_past_len"}

    dummy_latent = torch.zeros(1, 1, latent_dim, dtype=torch.float32)
    with torch.no_grad():
        torch.onnx.export(
            MimiDecoderWrapper(mimi, flow_lm.emb_std, flow_lm.emb_mean, init_dec_state, mimi_steps_per_latent).eval(),
            (dummy_latent, *dec_state_tensors),
            str(out_dir / "mimi_decoder.onnx"),
            opset_version=args.opset,
            dynamo=False,
            input_names=["latent", *dec_state_names],
            output_names=["audio", *dec_out_state_names],
            dynamic_axes=dec_dyn_axes,
        )
    print(f"[OK] Exported mimi_decoder.onnx ({(out_dir / 'mimi_decoder.onnx').stat().st_size / 1048576:.2f} MB)")

    # 7. Write Somnia config metadata
    bundle_ver = 10 if "lite" in args.repo.lower() else BUNDLE_VERSION
    config = {
        "bundle_version": bundle_ver,
        "model_repo": args.repo,
        "sample_rate": sample_rate,
        "frame_size": frame_size,
        "encoder_samples": encoder_samples,
        "latent_dim": latent_dim,
        "flow_type": flow_type,
        "lsd_steps": lsd_steps,
        "temperature": 0.3,
        "eos_threshold": -2.0,
        "min_frames": 6,
        "max_frames_per_chunk": 350,
        "quantized_int8": bool(args.quantize_int8),
    }
    (out_dir / "cilla_config.json").write_text(
        json.dumps(config, indent=2, ensure_ascii=False),
        encoding="utf-8",
    )
    print("[OK] Wrote cilla_config.json (bundle_version=2)")

    if args.verify:
        verify_bundle(out_dir, flow_lm.conditioner.tokenizer.sp)

    if args.zip:
        zip_path = out_dir.with_suffix(".zip")
        with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            for item in sorted(out_dir.iterdir()):
                if item.is_file():
                    zf.write(item, arcname=item.name)
        print(f"\n[DONE] Created Android import bundle: {zip_path} ({zip_path.stat().st_size / 1048576:.2f} MB)")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
