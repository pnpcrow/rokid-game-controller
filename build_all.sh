#!/usr/bin/env bash
set -euo pipefail

BASE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/opt/android-sdk}}"
BT="${ANDROID_BUILD_TOOLS:-$(ls -d "${SDK}"/build-tools/* 2>/dev/null | sort -V | tail -n 1)}"
PLATFORM="${ANDROID_PLATFORM_JAR:-${SDK}/platforms/android-34/android.jar}"

if [[ ! -x "${BT}/aapt2" || ! -f "${PLATFORM}" ]]; then
    echo "ERROR: Android SDK build-tools and android-34/android.jar are required." >&2
    echo "Set ANDROID_SDK_ROOT (current: ${SDK})." >&2
    exit 1
fi

KEYSTORE="${KEYSTORE_PATH:-${BASE}/build/debug.keystore}"
KEY_ALIAS="${KEY_ALIAS:-rokid_debug}"
KEY_PASS="${KEY_PASS:-android}"

mkdir -p "${BASE}/dist" "${BASE}/build"

if [[ ! -f "${KEYSTORE}" ]]; then
    echo "Generating local signing keystore at ${KEYSTORE}..."
    keytool -genkeypair -v \
        -keystore "${KEYSTORE}" \
        -alias "${KEY_ALIAS}" \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass "${KEY_PASS}" -keypass "${KEY_PASS}" \
        -dname "CN=RokidGameController, OU=Dev, O=Community, L=Seoul, C=KR"
fi

python3 "${BASE}/generate_icons.py"

build_apk() {
    local name="$1"
    local module_dir="$2"
    local out_apk="$3"

    echo "=== Building ${name} ==="
    local work="${BASE}/build/${name}"
    rm -rf "${work}"
    mkdir -p "${work}/res_flat" "${work}/gen" "${work}/classes" "${work}/dex"

    # 1. Compile resources with aapt2
    find "${module_dir}/res" -type f | while read -r res_file; do
        "${BT}/aapt2" compile "${res_file}" -o "${work}/res_flat/"
    done

    # 2. Link resources and generate R.java + base APK
    "${BT}/aapt2" link \
        -I "${PLATFORM}" \
        --manifest "${module_dir}/AndroidManifest.xml" \
        --java "${work}/gen" \
        --min-sdk-version 28 \
        --target-sdk-version 34 \
        -o "${work}/base.apk" \
        "${work}/res_flat"/*.flat

    # 3. Compile Java sources
    find "${BASE}/shared" "${module_dir}/src" "${work}/gen" -name "*.java" > "${work}/sources.txt"
    javac --release 11 \
        -classpath "${PLATFORM}" \
        -d "${work}/classes" \
        @"${work}/sources.txt"

    # 4. Convert class files to DEX using d8
    find "${work}/classes" -name "*.class" > "${work}/classes.txt"
    "${BT}/d8" \
        --release \
        --min-api 28 \
        --lib "${PLATFORM}" \
        --output "${work}/dex" \
        $(cat "${work}/classes.txt")

    # 5. Package classes.dex into APK
    cp "${work}/base.apk" "${work}/unsigned.apk"
    (cd "${work}/dex" && zip -q -j "${work}/unsigned.apk" classes.dex)

    # 6. Zipalign & sign (v1+v2+v3)
    "${BT}/zipalign" -f 4 "${work}/unsigned.apk" "${work}/aligned.apk"
    "${BT}/apksigner" sign \
        --ks "${KEYSTORE}" \
        --ks-key-alias "${KEY_ALIAS}" \
        --ks-pass "pass:${KEY_PASS}" \
        --key-pass "pass:${KEY_PASS}" \
        --v1-signing-enabled true \
        --v2-signing-enabled true \
        --v3-signing-enabled true \
        --v4-signing-enabled false \
        --out "${out_apk}" \
        "${work}/aligned.apk"

    echo "Built: ${out_apk}"
}

build_apk "photo" "${BASE}/photo" "${BASE}/dist/RokidPhoto.apk"
build_apk "video" "${BASE}/video" "${BASE}/dist/RokidVideo.apk"
build_apk "shortcut" "${BASE}/shortcut" "${BASE}/dist/RokidABShortcut.apk"

ls -lh "${BASE}/dist/"
