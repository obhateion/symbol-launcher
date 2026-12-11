#!/bin/bash
# Builds symbol.apk without Gradle.
# Needs: JDK 17+, curl, unzip, and the Android SDK (ANDROID_HOME) with platform 35 and build tools 35.
# Signing: set KEYSTORE, KEY_PASS_FILE (and KEY_EXTRA for more apksigner options). Without them a throwaway debug key is made.
set -e
cd "$(dirname "$0")"; O=out; T=tools; mkdir -p $T
SDK=${ANDROID_HOME:-$HOME/Android/Sdk}; JAR=${ANDROID_JAR:-$SDK/platforms/android-35/android.jar}; RES=${RES_JAR:-$JAR}
[ -d "$SDK/build-tools" ] && PATH="$(ls -d "$SDK"/build-tools/* | sort -V | tail -1):$PATH"
[ -f "$JAR" ] || { echo "android.jar not found: set ANDROID_HOME or ANDROID_JAR"; exit 1; }

# Conscrypt, for pairing with wireless debugging
if [ ! -f $T/conscrypt/classes.jar ]; then
  curl -fsSL -o $T/conscrypt.aar https://repo1.maven.org/maven2/org/conscrypt/conscrypt-android/2.5.3/conscrypt-android-2.5.3.aar
  echo "551ae4e301c571760d1791e647db6ed1dcb10d34dcae7aa12b67f220f2ce98d1  $T/conscrypt.aar" | sha256sum -c - >/dev/null || { echo "Conscrypt: wrong checksum"; rm -f $T/conscrypt.aar; exit 1; }
  mkdir -p $T/conscrypt && unzip -qo $T/conscrypt.aar -d $T/conscrypt; mkdir -p $T/conscrypt/lib; cp -r $T/conscrypt/jni/arm64-v8a $T/conscrypt/jni/armeabi-v7a $T/conscrypt/lib/; chmod -R u+rw,a+r $T/conscrypt
fi
C=$T/conscrypt/classes.jar
d8() { if [ -n "$R8_JAR" ]; then java -Xmx768m -cp "$R8_JAR" com.android.tools.r8.D8 "$@"; else command d8 "$@"; fi; }

rm -rf $O; mkdir -p $O/gen $O/classes $O/dex
aapt package -f -m -J $O/gen -M AndroidManifest.xml -S res -0 zip -A assets -I "$RES" -F $O/app.apk
javac -encoding UTF-8 --release 17 -Xlint:-options -cp "$JAR:$C" -d $O/classes $(find src $O/gen -name '*.java')
d8 --release --min-api 30 --lib "$JAR" --output $O/dex $(find $O/classes -name '*.class') $C
A="$PWD/$O/app.apk"; (cd $O/dex && aapt add "$A" classes.dex >/dev/null); (cd $T/conscrypt && aapt add "$A" lib/arm64-v8a/libconscrypt_jni.so lib/armeabi-v7a/libconscrypt_jni.so >/dev/null)
zipalign -f -p 4 $O/app.apk $O/aligned.apk
if [ -z "$KEYSTORE" ]; then
  KEYSTORE=$T/debug.jks; KEY_PASS_FILE=$T/debug.pass; echo -n android > $KEY_PASS_FILE
  [ -f $KEYSTORE ] || keytool -genkeypair -keystore $KEYSTORE -storepass android -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Symbol debug" 2>/dev/null
fi
apksigner sign $KEY_EXTRA --ks "$KEYSTORE" --ks-pass "file:$KEY_PASS_FILE" --out symbol.apk $O/aligned.apk
apksigner verify symbol.apk && ls -la symbol.apk
