#!/usr/bin/env bash

ANDROID_SDK="${ANDROID_HOME:-/home/serv/Android/Sdk}"
EMULATOR="$ANDROID_SDK/emulator/emulator"
ADB="/usr/bin/adb"

echo "=== Menjalankan Emulator Android Ringan ==="

# Cek apakah emulator sudah berjalan
if ! $ADB get-state > /dev/null 2>&1; then
    echo "Memulai emulator Medium_Phone_API_37.0 (mode ringan: 720p, GPU host, no-frame)..."
    # Jalankan emulator di background
    nohup "$EMULATOR" -avd Medium_Phone_API_37.0 \
        -gpu host \
        -accel on \
        -no-boot-anim \
        > /tmp/android-emulator.log 2>&1 &
    
    echo "Menunggu emulator booting..."
    $ADB wait-for-device
    
    # Tunggu sampai boot selesai
    boot_completed=""
    while [ "$boot_completed" != "1" ]; do
        sleep 2
        boot_completed=$($ADB shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
        echo -n "."
    done
    echo ""
    echo "Emulator siap!"
else
    echo "Emulator sudah berjalan dan terdeteksi oleh ADB."
fi

# Pasang dan jalankan aplikasi
APK_PATH="$(dirname "$0")/output/pemutar-video.apk"
if [ -f "$APK_PATH" ]; then
    echo "Memasang aplikasi: $APK_PATH..."
    $ADB install -r "$APK_PATH"
    
    echo "Membuka Aplikasi Pemutar Video di emulator..."
    $ADB shell am start -n com.kelompok.pemutarvideo/.MainActivity
    echo "=== Aplikasi Berhasil Dijalankan di Emulator! ==="
else
    echo "File APK belum ditemukan di $APK_PATH. Jalankan ./build_apk.sh terlebih dahulu."
fi
