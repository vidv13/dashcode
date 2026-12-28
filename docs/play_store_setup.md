# Play Store setup

One-time setup for the deploy job in `.github/workflows/ci.yml`. Every push to `main` then publishes
the phone app to the `internal` track and the watch app to the `wear:internal` track.

## 1. Enable the Wear OS track (required before the watch can install the app)

1. Open DashCode in the [Play Console](https://play.google.com/console).
2. Go to **Advanced settings → Form factors**, choose **Add form factor → Wear OS**.
3. Next to Wear OS choose **Manage** and select the dedicated Wear OS release track.
4. Under **Testing → Internal testing**, switch the form factor selector to **Wear OS only** and add your
   Google account to the testers. Phone and watch testers are listed separately.
5. Re-run the deploy job, or push to `main`.

If the upload fails with `Track(s) "wear:internal" could not be found`, the error lists the tracks that do
exist. If one of them is `wear:qa`, set the repository variable `PLAY_WEAR_TRACK` to `wear:qa`. If no
`wear:` track is listed, step 1 is not finished.

## 2. GitHub secrets (Settings → Secrets and variables → Actions)

| Secret | Value |
| --- | --- |
| `KEYSTORE_FILE` | `base64 -w 0 dashcode.jks` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | key alias |
| `KEY_PASSWORD` | key password |
| `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` | `base64 -w 0 service-account.json` |

## 3. Store listing

The `Play listing` workflow adds `play/wear-screenshots` to every listing that has no Wear OS screenshots. The
service account needs **Manage store presence** (Play Console → Users and permissions) as well as its release
permissions. Without it the upload fails with `The caller does not have permission`.

The app icon, feature graphic and phone screenshots are in `play/graphics` and are uploaded by hand. To change
them, edit and run `play/graphics/render.js`. If the icon changes, update `res/drawable/ic_launcher_*.xml` in both
apps to match.

## Installing without the Play Store

Download `debug-apks` from any CI run. Uninstall DashCode from the phone and watch first: the two apps only
sync when signed with the same key, so a Play install cannot talk to a debug install.

On the watch, enable **Developer options → Wireless debugging**, pair with `adb pair <ip>:<port>`, then:

```bash
adb -s <phone> install mobile-debug.apk
adb -s <watch> install app-debug.apk
```
