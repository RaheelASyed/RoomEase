# Public webpage and private APK delivery

## Enable the GitHub Pages website (repository owner)

GitHub Pages is enabled and the website is live at https://raheelasyed.github.io/RoomEase/. The account used for this work has push access, but no repository-administrator permission. For reference, a repository administrator can configure Pages as follows:

1. Open the RoomEase repository on GitHub.
2. Choose **Settings → Pages**.
3. Under **Build and deployment**, select **Deploy from a branch**.
4. Select branch **main** and folder **/docs**, then **Save**.
5. Wait for the Pages deployment to succeed. The expected URL is `https://raheelasyed.github.io/RoomEase/`.

The website source is `docs/index.html` and `docs/site.css`; `docs/.nojekyll` keeps it a plain static site. Future pushes to these files update the site. Enabling Pages publishes the contents of the `/docs` folder, so never put private APK links, account passwords, keys, or professor email addresses there.

The page includes the pitch-slide link, feature overview, development journal, team contributions, and verification status. The team confirmed pitch-slide access, private APK delivery, and device acceptance checks on December 3, 2026. Raheel is adding the final screenshots.

## Share the APK only with the professor

Do **not** upload the APK to a public GitHub Release or commit it to this public repository. An unlisted public URL is not access control.

Use the course's private submission area or a restricted Google Drive file:

1. Upload the supplied `RoomEase-v1.0.0.apk` to your Drive.
2. Open **Share**. Keep **General access** set to **Restricted**.
3. Add the professor's Google-account email as **Viewer**; keep downloading enabled so the professor can install the app.
4. Copy the restricted link and submit it privately through the course submission. Do not put it on the public webpage or README.
5. Confirm the professor can use the Google account granted access. Test the same APK on an Android device before submission.

The current build is signed, uses the live Firebase backend, and supports Android 8.0+. It does not need a developer workstation, USB forwarding, or local emulator services. The checksum file can be shared alongside it to verify the bytes.

Never share the Android signing keystore, Firebase CLI credentials, or administrator accounts. The app's normal signup/onboarding flow is sufficient for independent evaluation.
