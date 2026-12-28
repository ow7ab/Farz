#!/usr/bin/env bash
# Helper script to generate a PERMANENT release signing keystore for FARZ (فرز).
# Run this ONCE on your local computer (never commit the .jks file or passwords to Git!).
#
# Using the SAME permanent keystore for every future release guarantees Android lets you
# update the app in-place (preserving all receipts, templates, settings & history) without
# ever needing to uninstall the previous version first.

set -euo pipefail

KEYSTORE_FILE="${1:-farz-release.jks}"
KEY_ALIAS="${2:-farz_release}"
VALIDITY_DAYS="${3:-10000}"

if ! command -v keytool >/dev/null 2>&1; then
  echo "Error: 'keytool' not found. Please install JDK 17 (Temurin) or open Android Studio's JBR bin folder." >&2
  exit 1
fi

if [ -e "$KEYSTORE_FILE" ]; then
  echo "Refusing to overwrite existing keystore: $KEYSTORE_FILE" >&2
  exit 1
fi

echo "============================================================"
echo "  FARZ (فرز) — Permanent Release Keystore Generator"
echo "============================================================"
echo "Output file : $KEYSTORE_FILE"
echo "Key alias   : $KEY_ALIAS"
echo "Validity    : $VALIDITY_DAYS days (~27 years)"
echo ""
echo "You will be prompted to enter a strong password."
echo "BACK UP THIS FILE AND PASSWORD IN A SAFE PLACE!"
echo "If lost, future updates will NOT install over existing copies."
echo "============================================================"
echo ""

keytool -genkeypair \
  -v \
  -keystore "$KEYSTORE_FILE" \
  -storetype PKCS12 \
  -alias "$KEY_ALIAS" \
  -keyalg RSA \
  -keysize 4096 \
  -validity "$VALIDITY_DAYS" \
  -dname "CN=FARZ App, OU=Mobile, O=FARZ, L=Khartoum, C=SD"

echo ""
echo "=== Signing Certificate Fingerprint (save for reference) ==="
keytool -list -v -keystore "$KEYSTORE_FILE" -alias "$KEY_ALIAS" | grep -E "SHA1:|SHA256:" || true

echo ""
echo "=== Next Steps: Configure GitHub Actions Secrets ==="
echo "1. Base64-encode the keystore file:"
echo "   - Linux/macOS: base64 -w 0 \"$KEYSTORE_FILE\"   (macOS: base64 -i \"$KEYSTORE_FILE\" | tr -d '\\n')"
echo "   - Windows PowerShell: [Convert]::ToBase64String([IO.File]::ReadAllBytes(\"$KEYSTORE_FILE\"))"
echo ""
echo "2. Add these 4 Repository Secrets in GitHub:"
echo "   Settings -> Secrets and variables -> Actions -> New repository secret"
echo "   - FARZ_KEYSTORE_BASE64   : (paste the single-line base64 string)"
echo "   - FARZ_KEYSTORE_PASSWORD : (the password you just created)"
echo "   - FARZ_KEY_ALIAS         : $KEY_ALIAS"
echo "   - FARZ_KEY_PASSWORD      : (the same password for PKCS12)"
echo ""
echo "3. DO NOT commit '$KEYSTORE_FILE' to Git! Keep an encrypted offline backup."
