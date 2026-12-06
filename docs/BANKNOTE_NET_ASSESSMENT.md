# BankNote-Net technical assessment

## Purpose

This note records what has been verified before Banknote Lens integrates any part of Microsoft's BankNote-Net. It is a research baseline, not an approval to ship the model or claim worldwide/historical recognition.

## Verified upstream facts

- Repository: https://github.com/microsoft/banknote-net
- Paper: https://arxiv.org/abs/2204.03738
- The README overview reports 24,816 embeddings across 17 currencies and 112 denominations.
- The same README later describes the Feather/CSV table as 24,826 × 258. This is an internal discrepancy of ten rows. Do not hard-code either count as authoritative until the actual dataset is inspected.
- Each embedding is described as 256-dimensional, with additional currency, denomination, and face labels.
- The encoder is a Keras MobileNetV2 model stored at `models/banknote_net_encoder.h5`.
- The README specifies 224 × 224 square input images for its custom-image example.
- The dataset is stated to be available under CDLA-Permissive-2.0. The repository source code has an MIT license. The exact redistribution/use scope for the pretrained model weights must be checked separately before copying those weights into Banknote Lens or distributing a converted model.

## Conversion proof-of-concept: passed (2026-12-06)

An isolated GitHub Actions job successfully completed a float32 TensorFlow Lite conversion using the pinned upstream encoder.

- Workflow run: https://github.com/vaggelisf7/BanknoteLens/actions/runs/47698933052
- Upstream source commit: `57a6bf549879d6c6f700b6ba26724c957f770c5d`
- SHA-256 verification: passed; actual digest matched the reviewed digest exactly.
- Upstream security validation: passed using the pinned upstream security module and trusted-model manifest.
- Runtime used for conversion: TensorFlow CPU 2.15.1.
- Input/output: `(1, 224, 224, 3)` to `(1, 256)`.
- TensorFlow Lite conversion: passed; float32 model size 16,542,300 bytes (about 15.8 MiB).
- Numerical smoke test: maximum absolute error 6.68e-6, mean absolute error 1.09e-6, cosine similarity approximately 1.0.
- The converted model and source weights were kept only in the ephemeral CI runner. Only a small JSON report was retained as an artifact; no model weights were committed or distributed.

**Important limitation:** the parity check used a deterministic synthetic input tensor. It proves that this model can be converted and that the converted graph closely matches the Keras graph for that smoke test. It does not measure recognition accuracy on real banknote photographs, prove Android-device inference, or establish model-weight redistribution rights.

## Android compatibility: partially proven; device inference remains untested

The upstream encoder is an HDF5/Keras model, not an Android model package. Android cannot load the `.h5` file directly as a TensorFlow Lite model.

The isolated conversion experiment has passed. Remaining Android validation work is:
1. Download the exact upstream encoder from the official repository.
2. Verify its SHA-256 against the upstream `src/trusted_models.json` entry before parsing or loading it:
   `dac0226b785ec22ae3b198a386b0f5842affdf9e18ab49cd4de31cbf8cb28477`.
3. Inspect the HDF5 model configuration for unsafe or unsupported serialized objects/layers before model deserialization. Follow the upstream fail-closed security approach; never load an arbitrary model file.
4. Attempt conversion to TensorFlow Lite in an isolated CI job, starting with float32. Test float16 or dynamic-range quantization only if the baseline conversion succeeds.
5. Compare the converted model's 256-dimensional outputs with the verified source model on fixed test images. Record maximum/mean error and cosine similarity.
6. Run a small Android-side inference test before considering app integration.

A successful conversion alone is not sufficient. We must also establish that the model's preprocessing, embedding normalization, and output semantics match the upstream reference implementation.

## Data and recognition limitations

- The embeddings are vectors, not source banknote photographs. They cannot be used to reconstruct high-resolution reference images.
- The 17-currency dataset is not a worldwide historical banknote catalogue.
- Similar denominations, series, signatures, dates, and design variants may not be distinguishable from a single side.
- The app must return ranked candidates or “not identified”, not imply certainty when similarity is weak.
- Visual matching must not be presented as banknote authentication or valuation.

## Security and licensing gates

- Do not download or deserialize the HDF5 model in an ordinary app build.
- Do not bypass the SHA-256 verification or upstream model-configuration checks.
- Do not publish the encoder or a converted derivative until the model-weight redistribution terms have been established.
- Preserve the required notices and citations for any upstream code/data actually used.
- Keep the experiment in CI and do not change the Android app's runtime dependencies until the conversion and inference checks pass.

## Decision

**Status: research candidate only.** BankNote-Net is promising as an initial visual feature extractor/reference baseline, but Android conversion, numerical equivalence, dataset row count, and model-weight licensing remain open validation tasks. No production integration or new APK is authorized by this assessment.
