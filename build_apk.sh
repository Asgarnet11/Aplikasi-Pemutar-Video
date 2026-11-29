#!/usr/bin/env bash
set -e

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$PROJECT_DIR"

ANDROID_SDK="${ANDROID_HOME:-/home/serv/Android/Sdk}"
BUILD_TOOLS="$ANDROID_SDK/build-tools/36.0.0"
PLATFORM="$ANDROID_SDK/platforms/android-37.0"

echo "=== Membangun APK Pemutar Video ==="
echo "SDK: $ANDROID_SDK"
echo "Build Tools: $BUILD_TOOLS"

# Buat direktori build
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

# 3. Kompilasi Java
echo "[3/6] Mengompilasi kode Java..."
javac --release 8 \
  -cp "$PLATFORM/android.jar" \
  -d build/obj \
  build/gen/com/kelompok/pemutarvideo/R.java \
  app/src/main/java/com/kelompok/pemutarvideo/MainActivity.java

# 4. Dexing dengan D8
echo "[4/6] Mengonversi ke DEX dengan d8..."
"$BUILD_TOOLS/d8" \
  --lib "$PLATFORM/android.jar" \
  --output build/dex \
  build/obj/com/kelompok/pemutarvideo/*.class

# 5. Gabungkan classes.dex ke APK
echo "[5/6] Menggabungkan classes.dex..."
cd build
zip -uj base.apk dex/classes.dex > /dev/null
cd "$PROJECT_DIR"

# 6. Zipalign & Sign
echo "[6/6] Zipalign dan Sign APK..."
"$BUILD_TOOLS/zipalign" -v -p -f 4 build/base.apk build/aligned.apk > /dev/null

if [ ! -f "build/debug.keystore" ]; then
    keytool -genkeypair -v -keystore build/debug.keystore -storepass android \
      -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=Android Debug,O=Android,C=US" > /dev/null 2>&1
fi

"$BUILD_TOOLS/apksigner" sign --ks build/debug.keystore --ks-pass pass:android --out output/pemutar-video.apk build/aligned.apk

echo "=== BUILD BERHASIL! ==="
echo "File APK siap digunakan di: output/pemutar-video.apk"
ls -lh output/pemutar-video.apk

