# هدفي (Hadafi)

A free Android app for yearly goals in five areas (religious, health, family, learning, money), with daily habits, counters and a Ramadan section. Offline, no login, no ads; all data stays on the phone.

- `www/index.html`: the whole app (one file).
- `resources/`: icon, splash and notification icons.
- `capacitor.config.json`: Android wrapper settings (Capacitor 8).
- `.github/workflows/build.yml`: builds the Play bundle (AAB) and a test APK on GitHub.
- `scripts/patch-android.sh`: version numbers, permissions and notification icon.

Build: GitHub → Actions → Build Android → Run workflow. Raise versionCode by 1 for each Play upload.
