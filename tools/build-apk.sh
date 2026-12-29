#!/usr/bin/env bash
# Builds dist/spira.apk. Needs only podman.
set -euo pipefail
cd "$(dirname "$0")/.."
# Android only installs an update signed with the same key, so keep both files. Git ignores them.
if [ ! -f spira.keystore ]; then
  umask 077
  pass=$(head -c 24 /dev/urandom | base64 | tr -d '+/=')
  echo "password=$pass" > keystore.properties
  podman run --rm --security-opt label=disable -v "$PWD":/app -w /app sam-spira-build keytool -genkeypair \
    -keystore spira.keystore -alias spira -storepass "$pass" -keypass "$pass" -keyalg RSA -keysize 3072 -validity 20000 -dname "CN=spira"
fi
unset VERSION_CODE
tools/gradle.sh -q assembleRelease
mkdir -p dist
cp app/build/outputs/apk/release/app-release.apk dist/spira.apk
ls -lh dist/spira.apk
