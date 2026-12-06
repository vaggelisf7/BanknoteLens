#!/usr/bin/env python3
"""Isolated, fail-closed BankNote-Net -> TensorFlow Lite feasibility check.

Downloads only the pinned upstream encoder and its upstream security files.
Never stores model weights in this repository or publishes a converted model.
"""
from __future__ import annotations

import hashlib
import importlib.util
import json
import os
import pathlib
import sys
import traceback
import urllib.request

UPSTREAM_COMMIT = "57a6bf549879d6c6f700b6ba26724c957f770c5d"
UPSTREAM_BASE = (
    "https://raw.githubusercontent.com/microsoft/banknote-net/"
    + UPSTREAM_COMMIT
    + "/"
)
EXPECTED_SHA256 = (
    "dac0226b785ec22ae3b198a386b0f5842affdf9e18ab49cd4de31cbf8cb28477"
)
ROOT = pathlib.Path("banknote_net_work")
REPORT = pathlib.Path("banknote_net_poc_report.json")


def download(relative_path: str, destination: pathlib.Path) -> None:
    destination.parent.mkdir(parents=True, exist_ok=True)
    request = urllib.request.Request(
        UPSTREAM_BASE + relative_path,
        headers={"User-Agent": "BanknoteLens-Research-POC"},
    )
    with urllib.request.urlopen(request, timeout=90) as response:
        destination.write_bytes(response.read())


def write_report(report: dict, exit_code: int) -> None:
    REPORT.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps(report, indent=2))
    if exit_code:
        sys.exit(exit_code)


def main() -> None:
    report = {
        "status": "started",
        "upstream_repository": "microsoft/banknote-net",
        "upstream_commit": UPSTREAM_COMMIT,
        "expected_model_sha256": EXPECTED_SHA256,
        "model_file_is_not_published": True,
    }
    try:
        model_path = ROOT / "models" / "banknote_net_encoder.h5"
        security_path = ROOT / "src" / "model_security.py"
        manifest_path = ROOT / "src" / "trusted_models.json"

        download("models/banknote_net_encoder.h5", model_path)
        download("src/model_security.py", security_path)
        download("src/trusted_models.json", manifest_path)

        actual_sha = hashlib.sha256(model_path.read_bytes()).hexdigest()
        report["actual_model_sha256"] = actual_sha
        if actual_sha != EXPECTED_SHA256:
            raise RuntimeError("Model SHA-256 does not match the reviewed upstream digest.")

        spec = importlib.util.spec_from_file_location(
            "upstream_model_security", security_path
        )
        if spec is None or spec.loader is None:
            raise RuntimeError("Could not load the pinned upstream security module.")
        security = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(security)

        # Uses Microsoft's own path-bound digest verification and pre-deserialization
        # layer allow-list. A Lambda/unknown layer must fail closed.
        model = security.load_verified_keras_model(str(model_path), str(manifest_path))
        report["security_validation"] = "passed"
        report["tensorflow_version"] = __import__("tensorflow").__version__
        report["keras_input_shape"] = str(model.input_shape)
        report["keras_output_shape"] = str(model.output_shape)

        output_shape = model.output_shape
        if isinstance(output_shape, list) or not output_shape:
            raise RuntimeError("Expected one model output tensor.")
        if output_shape[-1] != 256:
            raise RuntimeError(
                "Unexpected embedding dimension; expected 256, got "
                + str(output_shape[-1])
            )

        import numpy as np
        import tensorflow as tf

        input_shape = model.input_shape
        if isinstance(input_shape, list) or len(input_shape) != 4:
            raise RuntimeError("Expected a single 4D image input.")
        if any(d is None for d in input_shape[1:]):
            raise RuntimeError("Model has dynamic spatial/channel dimensions.")
        sample = np.random.default_rng(20261206).uniform(
            low=0.0, high=255.0, size=(1,) + tuple(input_shape[1:])
        ).astype(np.float32)

        keras_output = np.asarray(model(sample, training=False))
        converter = tf.lite.TFLiteConverter.from_keras_model(model)
        tflite_bytes = converter.convert()
        report["tflite_conversion"] = "passed"
        report["tflite_size_bytes"] = len(tflite_bytes)

        # Keep the converted model only in the ephemeral runner workspace.
        tflite_path = ROOT / "banknote_net_encoder.tflite"
        tflite_path.write_bytes(tflite_bytes)
        interpreter = tf.lite.Interpreter(model_path=str(tflite_path))
        interpreter.allocate_tensors()
        input_details = interpreter.get_input_details()
        output_details = interpreter.get_output_details()
        interpreter.set_tensor(input_details[0]["index"], sample)
        interpreter.invoke()
        tflite_output = interpreter.get_tensor(output_details[0]["index"])

        difference = np.abs(keras_output - tflite_output)
        keras_flat = keras_output.reshape(-1)
        tflite_flat = tflite_output.reshape(-1)
        denom = float(np.linalg.norm(keras_flat) * np.linalg.norm(tflite_flat))
        cosine = (
            float(np.dot(keras_flat, tflite_flat) / denom)
            if denom > 0 else None
        )
        report["parity_test"] = {
            "test_input": "deterministic random float32 image tensor",
            "max_absolute_error": float(np.max(difference)),
            "mean_absolute_error": float(np.mean(difference)),
            "cosine_similarity": cosine,
            "tflite_output_shape": list(tflite_output.shape),
        }
        report["status"] = "passed"
        report["note"] = (
            "This is a conversion smoke test only, not a banknote recognition "
            "accuracy test. No model file is uploaded or committed."
        )
        write_report(report, 0)
    except Exception as exc:
        report["status"] = "failed"
        report["error"] = str(exc)
        report["traceback"] = traceback.format_exc(limit=8)
        write_report(report, 1)


if __name__ == "__main__":
    main()
