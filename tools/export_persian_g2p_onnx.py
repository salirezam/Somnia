#!/usr/bin/env python3
"""
Exports `mehdi-hf/persian-g2p-tiny` (8.26M params, MIT license, ByT5) to two
mobile-friendly INT8 ONNX files (`encoder_int8.onnx` + `decoder_int8.onnx`)
and packages them into `persian_g2p_tiny_onnx.zip` for Somnia on-device
Persian diacritization.
"""

import argparse
import os
import zipfile
from pathlib import Path

import numpy as np
import onnxruntime as ort
import torch
from onnxruntime.quantization import QuantType, quantize_dynamic
from transformers import AutoTokenizer, T5ForConditionalGeneration


MODEL_ID = "mehdi-hf/persian-g2p-tiny"


class T5EncoderWrapper(torch.nn.Module):
    def __init__(self, model: T5ForConditionalGeneration):
        super().__init__()
        self.encoder = model.get_encoder()

    def forward(self, input_ids: torch.Tensor, attention_mask: torch.Tensor):
        out = self.encoder(input_ids=input_ids, attention_mask=attention_mask, return_dict=True)
        return out.last_hidden_state


class T5DecoderWrapper(torch.nn.Module):
    def __init__(self, model: T5ForConditionalGeneration):
        super().__init__()
        self.decoder = model.decoder
        self.lm_head = model.lm_head

    def forward(
        self,
        decoder_input_ids: torch.Tensor,
        encoder_hidden_states: torch.Tensor,
        encoder_attention_mask: torch.Tensor,
    ):
        dec_out = self.decoder(
            input_ids=decoder_input_ids,
            encoder_hidden_states=encoder_hidden_states,
            encoder_attention_mask=encoder_attention_mask,
            use_cache=False,
            return_dict=True,
        )
        logits = self.lm_head(dec_out.last_hidden_state)
        return logits


def run_onnx_greedy(enc_sess, dec_sess, text: str, max_len: int = 160) -> str:
    raw_bytes = list(text.encode("utf-8"))
    input_ids = np.array([[b + 3 for b in raw_bytes] + [1]], dtype=np.int64)
    attention_mask = np.ones_like(input_ids, dtype=np.int64)

    enc_hidden = enc_sess.run(
        None, {"input_ids": input_ids, "attention_mask": attention_mask}
    )[0]

    dec_ids = [0]
    for _ in range(max_len):
        dec_arr = np.array([dec_ids], dtype=np.int64)
        logits = dec_sess.run(
            None,
            {
                "decoder_input_ids": dec_arr,
                "encoder_hidden_states": enc_hidden,
                "encoder_attention_mask": attention_mask,
            },
        )[0]
        next_id = int(np.argmax(logits[0, -1, :]))
        if next_id == 1:  # EOS
            break
        dec_ids.append(next_id)

    out_bytes = bytes([tid - 3 for tid in dec_ids[1:] if 3 <= tid <= 258])
    return out_bytes.decode("utf-8", errors="ignore").strip()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out-dir", type=str, default="persian_g2p_tiny_onnx")
    parser.add_argument("--zip", action="store_true", help="Create persian_g2p_tiny_onnx.zip")
    args = parser.parse_args()

    out_dir = Path(args.out_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    print(f"Loading {MODEL_ID}...")
    tokenizer = AutoTokenizer.from_pretrained(MODEL_ID)
    model = T5ForConditionalGeneration.from_pretrained(MODEL_ID).eval().cpu()

    sample_text = "خرگوش کوچولو در جنگل سبز زندگی می‌کرد"
    inputs = tokenizer(sample_text, return_tensors="pt")
    input_ids = inputs["input_ids"]
    attention_mask = inputs["attention_mask"]

    enc_fp32 = out_dir / "encoder_fp32.onnx"
    dec_fp32 = out_dir / "decoder_fp32.onnx"
    enc_int8 = out_dir / "encoder_int8.onnx"
    dec_int8 = out_dir / "decoder_int8.onnx"

    print("Exporting encoder to ONNX...")
    enc_wrapper = T5EncoderWrapper(model).eval()
    with torch.no_grad():
        enc_hidden = enc_wrapper(input_ids, attention_mask)
        torch.onnx.export(
            enc_wrapper,
            (input_ids, attention_mask),
            str(enc_fp32),
            input_names=["input_ids", "attention_mask"],
            output_names=["encoder_hidden_states"],
            dynamic_axes={
                "input_ids": {0: "batch", 1: "enc_seq"},
                "attention_mask": {0: "batch", 1: "enc_seq"},
                "encoder_hidden_states": {0: "batch", 1: "enc_seq"},
            },
            opset_version=14,
            do_constant_folding=True,
            dynamo=False,
        )

    print("Exporting decoder to ONNX...")
    dec_wrapper = T5DecoderWrapper(model).eval()
    dec_input_ids = torch.tensor([[0, 100, 101]], dtype=torch.long)
    with torch.no_grad():
        torch.onnx.export(
            dec_wrapper,
            (dec_input_ids, enc_hidden, attention_mask),
            str(dec_fp32),
            input_names=["decoder_input_ids", "encoder_hidden_states", "encoder_attention_mask"],
            output_names=["logits"],
            dynamic_axes={
                "decoder_input_ids": {0: "batch", 1: "dec_seq"},
                "encoder_hidden_states": {0: "batch", 1: "enc_seq"},
                "encoder_attention_mask": {0: "batch", 1: "enc_seq"},
                "logits": {0: "batch", 1: "dec_seq"},
            },
            opset_version=14,
            do_constant_folding=True,
            dynamo=False,
        )

    print("Quantizing encoder & decoder to INT8...")
    quantize_dynamic(str(enc_fp32), str(enc_int8), weight_type=QuantType.QUInt8)
    quantize_dynamic(str(dec_fp32), str(dec_int8), weight_type=QuantType.QUInt8)

    enc_fp32.unlink(missing_ok=True)
    dec_fp32.unlink(missing_ok=True)

    print(
        f"Quantized sizes: encoder={enc_int8.stat().st_size / 1e6:.2f} MB, "
        f"decoder={dec_int8.stat().st_size / 1e6:.2f} MB"
    )

    # Verify ONNX INT8 outputs on real Persian homographs & story sentences
    enc_sess = ort.InferenceSession(str(enc_int8), providers=["CPUExecutionProvider"])
    dec_sess = ort.InferenceSession(str(dec_int8), providers=["CPUExecutionProvider"])
    tests = [
        "خرگوش کوچولو در جنگل سبز زندگی می‌کرد",
        "گل قرمز روی میز است",
        "کفش او پر از گل شد",
        "شیر در جنگل زندگی می‌کند",
        "مادر برای کودک شیر گرم آورد",
        "این کتاب علی است",
        "او زیر درخت بلوط نشست",
    ]
    print("\n--- ONNX INT8 Verification ---")
    for t in tests:
        phon = run_onnx_greedy(enc_sess, dec_sess, t)
        print(f"IN : {t}\nOUT: {phon}\n")

    if args.zip:
        zip_path = out_dir.parent / "persian_g2p_tiny_onnx.zip"
        with zipfile.ZipFile(zip_path, "w", compression=zipfile.ZIP_DEFLATED) as zf:
            zf.write(enc_int8, "encoder_int8.onnx")
            zf.write(dec_int8, "decoder_int8.onnx")
        print(f"Packaged: {zip_path} ({zip_path.stat().st_size / 1e6:.2f} MB)")


if __name__ == "__main__":
    main()
