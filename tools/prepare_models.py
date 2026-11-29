#!/usr/bin/env python3
"""Packages and verifies the FP32 NudeNet 320n ONNX model for Android 9-15 CPUs."""

from __future__ import annotations

import shutil
from pathlib import Path

import nudenet
import numpy as np
import onnxruntime as ort

REPO_ROOT = Path(__file__).resolve().parent.parent
MODELS_DIR = REPO_ROOT / "android" / "app" / "src" / "main" / "assets" / "models"
OUT_MODEL_PATH = MODELS_DIR / "nudenet_320n.onnx"

OBSOLETE_MODELS = (
    "nsfw_mobilenet_int8.onnx",
    "nudenet_320n_fp16.onnx",
)


def main() -> None:
    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    for obsolete in OBSOLETE_MODELS:
        path = MODELS_DIR / obsolete
        if path.exists():
            path.unlink()
            print(f"Removed obsolete model: {path.name}")

    src_model = Path(nudenet.__file__).resolve().parent / "320n.onnx"
    if not src_model.exists():
        raise FileNotFoundError(f"Missing bundled 320n.onnx at {src_model}")

    tmp_path = OUT_MODEL_PATH.with_suffix(".onnx.tmp")
    shutil.copyfile(src_model, tmp_path)
    tmp_path.replace(OUT_MODEL_PATH)

    session = ort.InferenceSession(str(OUT_MODEL_PATH), providers=["CPUExecutionProvider"])
    inputs = session.get_inputs()
    outputs = session.get_outputs()
    dummy = np.random.default_rng(11).uniform(0.0, 1.0, size=(1, 3, 320, 320)).astype(np.float32)
    out_arr = np.asarray(session.run(None, {inputs[0].name: dummy})[0])

    if tuple(out_arr.shape) != (1, 22, 2100):
        raise RuntimeError(f"Unexpected output shape: {out_arr.shape} != (1, 22, 2100)")
    if inputs[0].type != "tensor(float)" or outputs[0].type != "tensor(float)":
        raise RuntimeError(f"Expected float32 tensors, got in={inputs[0].type}, out={outputs[0].type}")

    size_mb = OUT_MODEL_PATH.stat().st_size / (1024 * 1024)
    print(f"\n=== Verified {OUT_MODEL_PATH.name} ({size_mb:.2f} MB) ===")
    for inp in inputs:
        print(f"  Input : name={inp.name!r}, type={inp.type}, shape={inp.shape}")
    for out in outputs:
        print(f"  Output: name={out.name!r}, type={out.type}, shape={out.shape}")


if __name__ == "__main__":
    main()
