#!/usr/bin/env bash
# ============================================================
#  DocMind Kyvora — APK build  (real Java + aapt2 + d8 chain)
#  Usage: ./build.sh ["https://relay.address"]
#  All intermediate files live in /tmp so the workspace stays small.
# ============================================================
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_SDK:-/tmp/kt/android-sdk}"
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-34/android.jar"
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
JAVA="$JAVA_HOME/bin/java"; JAVAC="$JAVA_HOME/bin/javac"
KEYTOOL="$JAVA_HOME/bin/keytool"
RELAY="${1:-${KYVORA_RELAY:-}}"

SRC="$ROOT/android/AOSP"
WORK="$(mktemp -d /tmp/kyvora-build-XXXXXX)"
OUT="$ROOT/apk"
NAME="DocMind-Kyvora"
mkdir -p "$OUT" "$WORK/classes" "$WORK/dex" "$SRC/assets/www/vendor"
cp "$ROOT/app/vendor/mqtt.min.js" "$SRC/assets/www/vendor/"

echo "› 1/7  web assets"
python3 - "$ROOT/app/index.template.html" "$SRC/assets/www/index.html" "$RELAY" <<'PY'
import sys
tpl, out, relay = sys.argv[1], sys.argv[2], sys.argv[3]
html = open(tpl, encoding='utf-8').read()
if '__KYVORA_RELAY__' in html:
    html = html.replace('__KYVORA_RELAY__', relay)
open(out, 'w', encoding='utf-8').write(html)
print('   relay =', relay if relay else '(set inside the app)')
PY

echo "› 2/7  aapt2 compile (resources)"
"$BT/aapt2" compile --dir "$SRC/res" -o "$WORK/res.zip" 2>&1 | grep -v "^$" | tail -3 || true

echo "› 3/7  aapt2 link (manifest + arsc)"
"$BT/aapt2" link -o "$WORK/base.apk" -I "$PLATFORM" \
  --manifest "$SRC/AndroidManifest.xml" \
  --min-sdk-version 21 --target-sdk-version 34 \
  --version-code 14 --version-name 1.0.1 \
  -A "$SRC/assets" \
  "$WORK/res.zip"

echo "› 4/7  javac"
find "$SRC/java" -name '*.java' > "$WORK/srcs.txt"
# javac hatasi derlemeyi DURDURUR: eski kod hatayi yutuyor, eksik sinifli (bozuk) APK uretiyordu
if ! "$JAVAC" -source 8 -target 8 -nowarn -encoding UTF-8 -bootclasspath "$PLATFORM" \
  -classpath "$PLATFORM" -d "$WORK/classes" @"$WORK/srcs.txt" > "$WORK/javac.log" 2>&1; then
  grep -v "^Note:" "$WORK/javac.log" | tail -20 || true
  echo "✖ javac hatası — derleme durduruldu (bozuk APK uretilmedi)"; exit 1
fi
grep -v "^Note:" "$WORK/javac.log" | tail -5 || true

echo "› 5/7  d8 (dex)  [modern R8 — SDK 34 d8 JDK21 ile hatali]"
R8JAR="${R8_JAR:-/tmp/kt/r8.jar}"
[ -f "$R8JAR" ] || curl -sSL -o "$R8JAR" https://maven.google.com/com/android/tools/r8/8.3.37/r8-8.3.37.jar
"$JAVA" -cp "$R8JAR" com.android.tools.r8.D8 --release --min-api 21 --lib "$PLATFORM" \
  --output "$WORK/dex" $(find "$WORK/classes" -name '*.class')
ls -la "$WORK/dex"

echo "› 6/7  package + zipalign"
cd "$WORK"
cp base.apk work.apk
(cd "$WORK/dex" && zip -q -X "$WORK/work.apk" classes.dex)
"$BT/zipalign" -p -f 4 work.apk aligned.apk

echo "› 7/7  sign"
KS="$ROOT/keystore/kyvora.jks"
if [ ! -f "$KS" ]; then
  mkdir -p "$ROOT/keystore"
  "$KEYTOOL" -genkeypair -keystore "$KS" -storepass kyvora2026 -keypass kyvora2026 \
    -alias kyvora -keyalg RSA -keysize 2048 -validity 10950 \
    -dname "CN=DocMind Kyvora, OU=Kyvora, O=DocMind, L=Istanbul, C=TR" >/dev/null 2>&1
fi
rm -f "$OUT/$NAME.apk" "$OUT/$NAME.apk.idsig"
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:kyvora2026 --key-pass pass:kyvora2026 \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT/$NAME.apk" aligned.apk
"$BT/apksigner" verify "$OUT/$NAME.apk" >/dev/null && echo "   signature OK"

cp "$OUT/$NAME.apk" "$ROOT/../DocMind-Kyvora.apk"
rm -rf "$WORK"
echo "✔ $OUT/$NAME.apk  ($(stat -c%s "$OUT/$NAME.apk") bytes)"
