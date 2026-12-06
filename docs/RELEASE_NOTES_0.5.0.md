# Banknote Lens 0.5.0

## New in this version

- Wikidata search results now retain their entity IDs instead of showing only labels and descriptions.
- Added an on-demand entity details request using the Wikibase Action API.
- Displays available Wikidata claims for country (P17), item classification (P31), and currency (P38).
- When an entity has a P18 image, the app looks up the corresponding Wikimedia Commons file metadata.
- A preview is shown only when Commons returns both a licence name and licence URL.
- The image details show creator, credit, description, licence and the original Commons file page link when available.
- Added clear warnings that metadata is not a legal clearance and that the original file page must be checked before reuse.

## Cost and privacy

- Uses public read-only Wikidata and Wikimedia Commons endpoints.
- No API key, paid service, paid hosting or per-request billing is introduced.
- The photographed banknote is not uploaded; external requests are based only on the user's search term or a selected Wikidata entity.

## Limitations

- This is metadata and image discovery, not automatic banknote identification.
- P17, P31 and P38 may be missing or incomplete; displayed Q-identifiers are not a substitute for verified catalogue descriptions.
- A P18 image is not necessarily a photograph of the exact banknote side or issue under examination.
- A licence field in Commons metadata is not a substitute for checking the original file page and complying with its terms.
- Automatic global visual recognition, a curated licensed reference dataset, and real-device testing remain future work.

