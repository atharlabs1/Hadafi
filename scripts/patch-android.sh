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
grep -q ACTIVITY_RECOGNITION "$MANIFEST" || \
  sed -i 's#</manifest>#    <uses-permission android:name="android.permission.ACTIVITY_RECOGNITION" />\n</manifest>#' "$MANIFEST"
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

# Home-screen widgets: Java sources, layouts and the three widget receivers.
JAVA="$APP/src/main/java/com/atharlabs/hadafi"
mkdir -p "$JAVA"
cp android-extra/java/*.java "$JAVA/"
cp -r android-extra/res/. "$APP/src/main/res/"
if ! grep -q 'WidgetToday' "$MANIFEST"; then
  python3 - "$MANIFEST" <<'PY'
import sys
p=sys.argv[1]; s=open(p).read()
rec=''
for n,k in (('Today','today'),('List','list'),('Year','year'),('Goal','goal'),('Daily','daily')):
    rec+=f"""        <receiver android:name=".Widget{n}" android:exported="false" android:label="@string/w_{k}_label">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
            </intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/widget_{k}_info" />
        </receiver>
"""
rec+='''        <service android:name=".DailyService" android:exported="false" android:permission="android.permission.BIND_REMOTEVIEWS" />
        <receiver android:name=".StepsReceiver" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
            </intent-filter>
        </receiver>
'''
rec+='''        <activity android:name=".WidgetInput" android:exported="false" android:theme="@android:style/Theme.Translucent.NoTitleBar" android:excludeFromRecents="true" android:noHistory="true" android:taskAffinity="" android:windowSoftInputMode="stateAlwaysVisible|adjustResize" />
'''
rec+='''        <activity android:name=".WidgetGoalConfig" android:exported="true" android:label="@string/w_goal_label" android:theme="@android:style/Theme.Material.NoActionBar" android:excludeFromRecents="true">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_CONFIGURE" />
            </intent-filter>
        </activity>
'''
i=s.rindex('</application>'); s=s[:i]+rec+'    '+s[i:]
open(p,'w').write(s)
PY
fi

echo "Patched: versionCode=$VERSION_CODE versionName=$VERSION_NAME"
