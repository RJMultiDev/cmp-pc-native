#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../androidNative"
sdk=${ANDROID_HOME:?Set ANDROID_HOME}
ndk="$sdk/ndk/28.2.13676358"
tools="$sdk/build-tools/37.0.0"
bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
glue="$ndk/sources/android/native_app_glue"
out="$PWD/build/native-apk"
lib=lib/arm64-v8a/libcmpnative.so
mkdir -p "$out/lib/arm64-v8a"
"$bin/aarch64-linux-android26-clang" -fPIC -I"$glue" -c main.c -o "$out/main.o"
"$bin/aarch64-linux-android26-clang" -fPIC -I"$glue" -c "$glue/android_native_app_glue.c" -o "$out/glue.o"
"$bin/aarch64-linux-android26-clang++" -shared -static-libstdc++ -Wl,-z,defs,-z,max-page-size=16384 \
    "$out/main.o" "$out/glue.o" build/bin/androidNativeArm64/debugStatic/libCmpAndroid.a \
    -landroid -llog -latomic -o "$out/$lib"
"$tools/aapt2" link -I "$sdk/platforms/android-37.0/android.jar" --manifest AndroidManifest.xml -o "$out/base.apk"
cd "$out"
zip -q -0 base.apk "$lib"
"$tools/zipalign" -f -P 16 4 base.apk aligned.apk
if [[ ! -e debug.jks ]]; then
    keytool -genkeypair -keystore debug.jks -storepass android -keypass android -alias androiddebugkey \
        -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Android Debug"
fi
"$tools/apksigner" sign --ks debug.jks --ks-pass pass:android --out ComposeNative.apk aligned.apk
"$tools/apksigner" verify ComposeNative.apk
"$tools/zipalign" -c -P 16 4 ComposeNative.apk
"$bin/llvm-readelf" -Ws "$lib" >symbols.txt
grep -w ANativeActivity_onCreate symbols.txt
grep -w cmp_frame symbols.txt
