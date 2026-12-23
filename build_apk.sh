#!/usr/bin/env bash
set -e

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$PROJECT_DIR"

ANDROID_SDK="${ANDROID_HOME:-/home/serv/Android/Sdk}"
BUILD_TOOLS="$ANDROID_SDK/build-tools/36.0.0"
PLATFORM="$ANDROID_SDK/platforms/android-37.0"

echo "=== Membangun APK an (Music & Video Player) ==="
echo "SDK: $ANDROID_SDK"
echo "Build Tools: $BUILD_TOOLS"

# Bersihkan artifact kompilasi lama agar tidak ada class sisa
rm -rf build/gen build/obj build/dex build/compiled_res.zip build/base.apk build/aligned.apk
mkdir -p build/gen build/obj build/dex output

# 1. Kompilasi Resource
echo "[1/6] Mengompilasi resource dengan aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir app/src/main/res -o build/compiled_res.zip

# 2. Link Resource dan Generate R.java
echo "[2/6] Melakukan link resource..."
"$BUILD_TOOLS/aapt2" link \
  -I "$PLATFORM/android.jar" \
  --manifest app/src/main/AndroidManifest.xml \
  --java build/gen \
  -o build/base.apk \
  build/compiled_res.zip \
  --auto-add-overlay

# 3. Kompilasi Java secara rekursif
echo "[3/6] Mengompilasi kode Java..."
find app/src/main/java -name "*.java" | sort > build/sources.txt
javac -encoding UTF-8 --release 8 -Xlint:-options \
  -cp "$PLATFORM/android.jar" \
  -d build/obj \
  @build/sources.txt \
  build/gen/com/an/music/R.java

# 4. Dexing dengan D8 (semua class & inner class)
echo "[4/6] Mengonversi ke DEX dengan d8..."
CLASS_FILES=()
while IFS= read -r -d '' f; do
  CLASS_FILES+=("$f")
done < <(find build/obj -name "*.class" -print0)

"$BUILD_TOOLS/d8" \
  --lib "$PLATFORM/android.jar" \
  --min-api 21 \
  --output build/dex \
  "${CLASS_FILES[@]}"

# 5. Gabungkan classes.dex ke APK
echo "[5/6] Menggabungkan classes.dex..."
(cd build && zip -uj base.apk dex/classes.dex > /dev/null)

# 6. Zipalign & Sign
echo "[6/6] Zipalign dan Sign APK..."
"$BUILD_TOOLS/zipalign" -p -f 4 build/base.apk build/aligned.apk

if [ ! -f "build/debug.keystore" ]; then
    keytool -genkeypair -keystore build/debug.keystore -storepass android \
      -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=Android Debug,O=Android,C=US" > /dev/null 2>&1
fi

"$BUILD_TOOLS/apksigner" sign --ks build/debug.keystore --ks-pass pass:android \
  --out output/an-music.apk build/aligned.apk
"$BUILD_TOOLS/apksigner" verify output/an-music.apk

echo "=== BUILD BERHASIL! ==="
echo "File APK siap digunakan di: output/an-music.apk"
ls -lh output/an-music.apk
