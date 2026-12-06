# Banknote Lens 0.4.2

## User-facing changes
- The full screen is now vertically scrollable, including camera controls, recognition output and external catalogue results.
- Added user-initiated Wikimedia Commons file search for banknote images.
- Commons results are shown only when the API provides a licence name and licence URL. The app displays attribution fields and links to the original file page for licence review.
- Added Wikidata entity search for banknote-related metadata, issuer/currency/country information where indexed.
- Commons and Wikidata searches are explicit user actions. No continuous polling or paid service is used.
- Commons metadata parsing remains compatible with Android API 23.

## Limitations
- External searches are catalogue discovery tools, not automatic image recognition.
- The visual matcher still compares only with samples the user has manually saved on the same phone.
- It does not identify every banknote worldwide, authenticate notes, or estimate collector value.
- Numista API is not embedded: its free plan requires credentials, excludes image search and imposes licence/attribution/cache rules. Credentials must not be placed in a public APK.
- BankNote-Net weights are not bundled because redistribution permission remains unresolved.

## Build
- Android versionName: 0.4.2
- Android versionCode: 4
- minSdk: 23
- compileSdk / targetSdk: 35
- Build is produced by GitHub Actions.
