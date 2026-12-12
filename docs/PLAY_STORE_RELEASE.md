# Customer app CI and Google Play releases

| Branch | Purpose | On push |
| --- | --- | --- |
| main | Internal testing | Checks and signed AAB build, then upload to the Play internal track |

Every push to `main` deploys Qist Customer to Google Play internal testing. There is no separate stage or production upload in this workflow. Pull requests to `main` run Customer CI without release credentials and do not publish. Each release runs the checks and builds the signed bundle on the exact pushed commit. Only a successful build and signature verification can proceed to upload. For a signed APK without Play publishing, dispatch Customer CI manually on the branch you want to validate.

The package ID is `pk.qist.customer`. AABs are Play upload files. Customer CI provides debug APK artifacts for installation on a test device. Play release runs provide the signed bundle, R8 mapping and check reports as artifacts.

## Required GitHub Actions secrets

Add these to **ubaidbadar/qist-customer**. Repository secrets are not copied from another repository.

- ANDROID_KEYSTORE_BASE64 — base64 of the customer app's registered Play upload keystore.
- ANDROID_KEYSTORE_PASSWORD — keystore password.
- ANDROID_KEY_ALIAS — upload key alias.
- ANDROID_KEY_PASSWORD — key password.
- PLAY_SERVICE_ACCOUNT_JSON — complete Google Cloud service-account JSON authorised for this app in Play Console.

Use the existing key only if it matches the upload certificate registered for this Play app. Keep credentials in GitHub secrets. The workflow does not need Cloudflare R2 secrets.

Enable Google Play Android Developer API in the service account's Cloud project. Grant the service account access to this specific app in Play Console, including permission to release apps to testing tracks.

## Versioning

The user-visible versionName stays in `customer/build.gradle.kts`. Update it deliberately for each product release.

Each `main` deploy bumps `versionCode` by exactly 1. Before building, the workflow reads the highest bundle version code already in Google Play, compares it with `build-customer.txt` and the pre-change internal release floor (`220087369`), and uses the highest value plus 1. This prevents reuse of a code from an earlier failed upload while avoiding the old time-based jumps.

After a successful internal-testing publish, the workflow writes the new code back into `build-customer.txt` on `main` with a `[skip ci]` commit, so recording the version does not trigger another deploy. That record step is best-effort; if `main` moved during the release and the record push is rejected, the next run still derives the correct next code from Google Play. Uploads are serialised, so queued pushes cannot race for the same code. A rerun after a failed publish selects the next unused code from Play rather than generating a time-based code.

## Checks and limitations

The release job verifies lossless assets, builds the signed release bundle, runs Android Lint for debug and release, and runs the test aggregate task for `:customer`. A unit-test task reporting NO-SOURCE means there are no tests for that variant, not that test assertions passed. CI does not run emulator tests.

Missing Play or signing secrets stop the release before upload. Check reports are collected when available. A failed Play upload leaves the built artifacts available. Publishing is not verified until a real Play upload succeeds.

The app currently uses sample data and demo sign-in. Store-readiness, privacy declarations and real backend integration remain separate product work.

## References

- https://developers.google.com/android-publisher/getting_started
- https://developer.android.com/studio/publish/versioning
- https://github.com/r0adkll/upload-google-play

## Optional private document uploads

Before releasing a build containing Documents, update Data safety and the hosted privacy policy to describe optional user-selected photos/files, identity information (including CNIC or a permitted guarantor submission), account/contract identifiers, encrypted queued copies, authorized retailer access and the retailer's retention disclosure. Confirm the declarations against the actual enabled backend configuration; do not describe documents as transient when the retailer retains them. No broad media or storage permission is needed: use the system photo/document picker. No document scanning or OCR SDK receives these files. Sign-out removes queued local copies; app-account deletion does not delete separate retailer business records. Validate that all linked disclosures are reachable without sign-in before publication.
