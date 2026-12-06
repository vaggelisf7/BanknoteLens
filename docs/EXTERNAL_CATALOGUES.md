# External catalogue integrations — v0.4.0

## Implemented: Wikimedia Commons search

The Android app queries the public Wikimedia Commons MediaWiki Action API when the user explicitly enters a search phrase. It requests up to eight file results and asks for image URL plus machine-readable extended metadata. Results without both a declared licence name and licence URL are omitted from the app's result list.

For each result the app displays the file title, thumbnail, declared licence, creator/credit where available, and a link to the original Commons file-description page. The user must inspect the original file page and comply with the exact licence and attribution requirements before any image is copied into the app's own catalogue.

Official API metadata guidance:
- https://commons.wikimedia.org/wiki/Commons:Machine-readable_data
- https://www.mediawiki.org/wiki/Prop%3Dimageinfo

This is a catalogue discovery feature, not image-based automatic recognition. The app does not download Commons images into its own reference database and does not treat search relevance as proof that an image depicts the exact banknote variant.

## Other source assessment

### Numista API
Numista publishes an API licence agreement and a Free Plan with up to 2,000 requests per calendar month. The Free Plan excludes Search by Image. API use requires an API account/credentials, attribution of Numista and N# identifiers, and compliance with caching and redistribution restrictions. API credentials must remain confidential and must not be embedded in a publicly distributed Android APK. The current project therefore does not call Numista directly from the APK. A future integration would require a secure, free server-side credential proxy or an individual user's own credential, and must remain disabled if it could incur charges. The API's image-search endpoint is not free.

References:
- https://en.numista.com/api/license.php
- https://en.numista.com/conditions.php

### DataVault / commercial banknote databases
DataVault offers extensive international banknote coverage but is subscription-based. It is not compatible with the project's strict zero-cost requirement unless the provider offers a written free public API licence.

### BankNote-Net
The upstream dataset is described as CDLA-Permissive-2.0, but redistribution rights for the pretrained encoder file have not been independently established. The converted model is not bundled in the app.

## Zero-cost and privacy rules

- No paid API, paid hosting, subscription, API key, or metered service is activated by the app.
- The Commons lookup occurs only after the user presses the search button.
- Captured banknote photographs are not uploaded to Commons or any external recognition service.
- The Commons API is a public service and may apply rate limits; the app makes one request per explicit search, not continuous polling.
- If the public service is unavailable or rate-limits requests, the app reports the error and does not fall back to a paid provider.

## Next stages

1. Add Wikidata structured entity lookup for banknote issuer/currency/denomination metadata, with source links.
2. Build an internal catalogue index containing only metadata and image references whose reuse rights have been checked.
3. Improve on-device visual recognition and validate it with a legally usable set of front/back photographs.
4. Only then enable automatic ranked identification. Until then, Commons results are research references, not recognition answers.

### Wikidata
The Android app also offers a text search against the public Wikidata entity search endpoint. It displays the entity label, description and source record URL. This is a discovery aid only: entity search relevance is not proof of a banknote match, and coverage/metadata quality varies by record. The app does not download a full Wikidata dump or create a mirror of the database.

API documentation:
- https://www.wikidata.org/w/api.php?action=help&modules=wbsearchentities
- https://www.wikidata.org/wiki/Wikidata:Data_access

