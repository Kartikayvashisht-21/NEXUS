#!/bin/bash
set -eu
B=${BT:-$ANDROID_HOME/build-tools/35.0.0}
A=${SDK:-$ANDROID_HOME/platforms/android-35/android.jar}
rm -rf obj candidate.apk candidate.apk.idsig
mkdir -p obj
"$B/aapt" package -f -M AndroidManifest.xml -S res -I "$A" -F obj/base.apk
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -proc:none -1.8 -nowarn -classpath "$A" -d obj Main.java
else
 javac -proc:none -source 8 -target 8 -encoding UTF-8 -classpath "$A" -d obj Main.java
fi
"$B/d8" --min-api 26 --lib "$A" --output obj obj/dev/astris/arislite/*.class
(cd obj && "$B/aapt" add base.apk classes.dex)
"$B/zipalign" -f 4 obj/base.apk obj/aligned.apk
if [ -z "${SIGNING:-}" ]; then
 export PASS=$(openssl rand -hex 20)
 SIGNING=obj/test.jks
 keytool -genkeypair -keystore "$SIGNING" -storepass:env PASS -alias test -keyalg RSA -validity 365 -dname CN=Review
fi
"$B/apksigner" sign --ks "$SIGNING" --ks-pass env:PASS --out candidate.apk obj/aligned.apk
"$B/apksigner" verify candidate.apk
"$B/zipalign" -c 4 candidate.apk
