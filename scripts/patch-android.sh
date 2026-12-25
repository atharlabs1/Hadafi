#!/usr/bin/env bash
# Runs in CI after `npx cap add android` and before the Gradle build.
set -euo pipefail
VERSION_CODE="${VERSION_CODE:-1}"
VERSION_NAME="${VERSION_NAME:-1.0.0}"
APP=android/app

# Version numbers
sed -i -E "s/versionCode [0-9]+/versionCode ${VERSION_CODE}/" "$APP/build.gradle"
sed -i -E "s/versionName \"[^\"]*\"/versionName \"${VERSION_NAME}\"/" "$APP/build.gradle"

# Notification permission (Android 13+) and exact-time reminders are not needed; inexact daily is fine.
MANIFEST="$APP/src/main/AndroidManifest.xml"
grep -q POST_NOTIFICATIONS "$MANIFEST" || \
  sed -i 's#</manifest>#    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />\n</manifest>#' "$MANIFEST"
grep -q RECEIVE_BOOT_COMPLETED "$MANIFEST" || \
  sed -i 's#</manifest>#    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />\n</manifest>#' "$MANIFEST"

# Notification small icon
for d in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
  mkdir -p "$APP/src/main/res/drawable-$d"
  cp "resources/ic_stat_hadafi-$d.png" "$APP/src/main/res/drawable-$d/ic_stat_hadafi.png"
done

# Arabic by default, English also offered; keep RTL support on.
grep -q 'android:supportsRtl="true"' "$MANIFEST" || \
  sed -i 's#<application#<application android:supportsRtl="true"#' "$MANIFEST"

# Show the launcher name "Hadafi" on phones set to English.
mkdir -p "$APP/src/main/res/values-en"
cat > "$APP/src/main/res/values-en/strings.xml" <<'XML'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">Hadafi</string>
    <string name="title_activity_main">Hadafi</string>
</resources>
XML

echo "Patched: versionCode=$VERSION_CODE versionName=$VERSION_NAME"
