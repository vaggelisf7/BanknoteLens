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

## Android compatibility: not yet proven

The upstream encoder is an HDF5/Keras model, not an Android model package. Android cannot load the `.h5` file directly as a TensorFlow Lite model.

A separate, controlled conversion experiment is required:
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
