# Banknote Lens — Visual Identification Architecture

## Product objective

Identify modern and historical banknotes from all countries using photographs of either side. OCR is auxiliary evidence only; visual matching is the primary method.

## Non-negotiable operating constraint

- No paid APIs, subscriptions, per-request billing, or paid hosting.
- No API key required from app users.
- Never silently switch to a paid service.
- Any free hosting or public data source may impose quotas, bandwidth limits, availability limits, or change its terms. The app must handle unavailable updates gracefully.

## Proposed zero-cost architecture

### 1. Internet-delivered catalogue, on-device matching

Use a static public catalogue (initially hosted with the project's GitHub Pages or another genuinely free static host) containing:
- A versioned JSON manifest.
- Banknote metadata and provenance.
- Compact visual descriptors/embeddings for each reference image.
- Reference image URLs or permitted small thumbnails where redistribution is allowed.
- Per-image source, copyright/licence, attribution, and retrieval date.

The Android app downloads the manifest and descriptor packs over HTTPS. It performs image preprocessing and similarity ranking locally. The user's photograph does not need to be uploaded to a third-party recognition service. This avoids recurring server inference costs and improves privacy.

GitHub Pages/static hosting is a delivery mechanism, not a guaranteed unlimited CDN. Catalogue files should be compact, versioned, cacheable, and split into downloadable packs. If hosting limits are reached, updates can pause; no paid fallback is permitted.

### 2. Recognition pipeline

1. Capture a high-resolution photograph.
2. Detect the banknote quadrilateral and correct perspective.
3. Normalize orientation, crop, scale, and illumination as far as practical.
4. Compute a visual representation using a model/descriptor suitable for mobile inference.
5. Compare against reference representations using cosine similarity or another validated distance metric.
6. Re-rank candidates using local visual evidence such as keypoint matches and geometric consistency.
7. Return the best candidates, not an unsupported absolute claim. Show a similarity/confidence indicator only after calibration on a test set.
8. Ask for the reverse side when the front alone cannot distinguish issue, series, or variant.

OCR may later contribute denomination, issuer, serial-prefix, or date clues, but must not determine identity by itself.

### 3. Initial research dataset

Investigate Microsoft's BankNote-Net as a starting point:
- The repository overview reports 24,816 image embeddings, 17 currencies, and 112 denominations. Its data-structure section inconsistently reports a 24,826 × 258 table; the exact row count must be checked against the downloadable dataset before production use.
- The repository describes 256-dimensional embeddings and provides data under CDLA-Permissive-2.0.
- It is a useful baseline for modern banknotes and robust capture conditions, but it does not cover the worldwide historical scope of this project.
- Review the repository's current licence and model-loading/security instructions before redistributing or integrating any model files. Do not treat the embeddings as reconstructable banknote images.

Reference: https://github.com/microsoft/banknote-net
Paper: https://arxiv.org/abs/2204.03738

### 4. Historical and worldwide catalogue expansion

Build the catalogue incrementally from sources whose terms permit the intended use. Wikimedia Commons can be investigated for openly licensed/public-domain images and source metadata. Each image must retain its exact licence and attribution requirements.

Do not scrape or redistribute images from Numista, Banknote Index, Bank Note Museum, or other catalogues unless their terms explicitly permit it. A public webpage is not automatically an open dataset or a free API.

### 5. Proposed record schema

Each catalogue record should support at least:

- `id`: stable internal identifier
- `country_name`, `historical_entity`, `issuer`
- `currency_name`, `currency_code`
- `denomination`, `face_value_text`
- `issue_date`, `series_name`, `catalogue_references` (including Pick where verified)
- `side`: front or back
- `variant_id`: distinguishes designs, signatures, dates, and varieties
- `reference_image_url`
- `image_source_url`
- `image_licence`, `attribution`
- `visual_descriptor_version`, `visual_descriptor`
- `metadata_source`, `metadata_verified`

Unknown values must remain unknown/null; never infer a Pick number or issue date without evidence. Front and back images should be separate records linked by the same banknote/variant identifier.

### 6. Phased implementation

**Phase A — Repository and data foundation**
- Add the catalogue schema and licence/provenance rules.
- Add a small, manually verified starter catalogue.
- Add a reproducible script/process to create compact descriptor packs.
- Keep the existing camera implementation working.

**Phase B — First visual matching prototype**
- Select and validate a mobile-compatible encoder.
- Generate descriptors for a small reference set.
- Add perspective correction and similarity ranking.
- Display the top 3–5 candidates with match scores and source references.
- Test with real photographs under different angles and lighting.

**Phase C — Catalogue expansion**
- Add more modern currencies.
- Add historical issues and obsolete currencies.
- Add both sides and known variants.
- Add a feedback mechanism to flag incorrect matches, without automatically treating user submissions as verified catalogue data.

**Phase D — Reliability**
- Measure top-1 and top-5 accuracy on photographs not used to build the catalogue.
- Calibrate match scores and include an explicit “not identified” outcome.
- Test network failures, stale catalogue versions, and limited storage.
- Publish catalogue updates without requiring a new APK for every data addition.

## Important limitations

- Zero recurring cost means no guaranteed always-on cloud inference or unlimited bandwidth.
- A catalogue cannot identify a banknote that has no suitable reference representation.
- BankNote-Net's 17-currency coverage is only a starting point, not worldwide historical coverage.
- Similar designs, multiple signatures, replacement notes, overprints, and rare varieties may require both sides and specialist metadata.
- Visual similarity is not authentication. The app must not claim that a note is genuine or determine its market value from a photograph.

## Immediate next technical task

Inspect the BankNote-Net repository's current files, data format, licence, and encoder implementation. Then build a small proof of concept that compares one captured banknote against a controlled reference set before changing the Android app's main screen or removing OCR.
