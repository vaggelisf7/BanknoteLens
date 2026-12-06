# Wikidata entity enrichment

This document defines the next catalogue-enrichment step for Banknote Lens. Wikidata is a discovery and metadata source, not a visual-recognition database and not proof that an image is reusable.

## Request flow

1. Keep the existing user-entered text search (`wbsearchentities`) as the discovery step.
2. When a result is selected, request its entity record with the Wikibase Action API:
   `https://www.wikidata.org/w/api.php?action=wbgetentities&ids=Q…&props=labels|descriptions|claims|sitelinks/urls&languages=en|el&languagefallback=1&format=json`
3. Parse only properties that are actually present. Useful initial fields:
   - `P18`: image filename (candidate image only; not a licence grant).
   - `P17`: country (where present).
   - `P31`: instance of / item classification (where present).
   - labels and descriptions in English and Greek, with language fallback.
   - Wikipedia sitelinks, when available.
4. For a P18 filename, resolve the Commons file page and request image metadata using the Commons API (`imageinfo` with `url|extmetadata`). Display a preview only with its source-page link and the available licence/creator/credit fields.
5. Mark an image `metadata_only_needs_review` until the original Commons page has been checked for the exact licence and attribution requirements. Do not mark an image as a visual training reference merely because P18 exists.
6. Keep the entity record and its source URLs separate from image-licensing metadata. Missing or malformed claims must not crash the screen.

## Privacy and cost

- Requests are user-initiated; do not send the photographed banknote to Wikidata or Commons.
- No API key, paid API, paid hosting, or per-request billing is required for this public read-only lookup.
- Use a descriptive application User-Agent and respect Wikimedia API etiquette and rate limits.
- Cache only modest metadata needed for the app; do not bulk-download Wikidata or Commons.
- If a service is unavailable or rate-limited, retain the local screen and show a retry message. Never fall back to a paid service.

## Recognition boundary

Wikidata text and P18 images enrich the candidate information shown to the user. They do not provide a dependable set of labelled obverse/reverse photographs for automatic visual matching. A catalogue record is eligible for on-device visual matching only after image reuse rights, image identity, side, and provenance have been checked. The app must continue to say “not identified” when no validated local reference matches.

## Catalogue format

New catalogue records should follow [banknote.schema.v1.json](../catalog/banknote.schema.v1.json). Pick catalogue numbers remain null unless independently verified. Do not infer authenticity, grade, or collector value from a photograph.
