# HobbyCards


## Releasing

Push a tag like `v1.2` to run the release workflow. It builds a signed APK and an
app bundle (AAB), attaches both to a GitHub release, and uploads the bundle to
Google Play's internal testing track as a draft.

### One-time setup

1. **Upload key.** Make the key once and keep a backup somewhere safe. If you lose it,
   only Google support can reset it.

   ```bash
   keytool -genkeypair -keystore upload.p12 -storetype PKCS12 -alias hobbycards \
     -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=HobbyCards"
   ```

   Add these repo secrets: `KEYSTORE_BASE64` (output of `base64 -w0 upload.p12`),
   `KEYSTORE_PASSWORD` and `KEY_ALIAS` (`hobbycards`).

2. **Create the app in Play Console** with package name
   `io.github.brigham4210.hobbycards`, and turn on Play App Signing.

3. **First upload is manual.** Push a tag, download the `.aab` from the GitHub
   release, and upload it to Internal testing in Play Console. The Play API can't
   register a new app.

4. **Service account for automatic uploads.**
   - In Google Cloud Console, enable the *Google Play Android Developer API*.
   - Create a service account and download a JSON key for it.
   - In Play Console, go to **Users and permissions**, invite the service account's
     email, and give it release permissions for HobbyCards.
   - Add the JSON file's contents as the repo secret `PLAY_SERVICE_ACCOUNT_JSON`.

   The upload step is skipped until this secret is set.

5. After the app has been published once, change `releaseStatus` in
   `app/build.gradle.kts` from `DRAFT` to `COMPLETED` so uploads go to testers
   without a manual rollout.

For the store listing, privacy policy and Play Console forms, see
[docs/play-console-checklist.md](docs/play-console-checklist.md).
