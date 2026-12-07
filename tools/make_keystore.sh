#!/usr/bin/env bash
# Creates the release signing key. KEEP THE FILE AND PASSWORDS SAFE: every future update
# of the game on Myket must be signed with this same key.
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p keystore
keytool -genkeypair -v -keystore keystore/shahan-release.jks -alias shahan \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Shahan Chess, O=Shahan Games, C=IR"
echo "Now copy keystore.properties.example to keystore.properties and fill in the passwords."
