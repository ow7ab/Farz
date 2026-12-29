#!/usr/bin/env bash
# Helper script to generate a PERMANENT release signing keystore for FARZ (فرز)
# and optionally upload the 4 secrets directly to GitHub Actions via GitHub CLI (gh).
#
# Supported environments: Linux, macOS, and Android (Termux: pkg install openjdk-17 openssl-tool gh)
#
# SECURITY:
# - Never commit the .jks or .b64 files or passwords to Git.
# - Passwords are passed to keytool via environment variables (never command-line args).
# - Secrets are piped to `gh secret set` via stdin so they never appear in shell history.

set -euo pipefail

KEYSTORE_FILE="farz-release.jks"
KEY_ALIAS="farz_release"
VALIDITY_DAYS="10000"
UPLOAD_GITHUB="false"
GITHUB_REPO=""

while [ "$#" -gt 0 ]; do
  case "$1" in
    --output|-o)
      KEYSTORE_FILE="${2:?Missing keystore path}"
      shift 2
      ;;
    --alias|-a)
      KEY_ALIAS="${2:?Missing key alias}"
      shift 2
      ;;
    --validity)
      VALIDITY_DAYS="${2:?Missing validity days}"
      shift 2
      ;;
    --upload-github)
      UPLOAD_GITHUB="true"
      shift
      ;;
    --repo|-R)
      GITHUB_REPO="${2:?Missing owner/repo}"
      shift 2
      ;;
    --help|-h)
      echo "Usage: $0 [--output path.jks] [--alias farz_release] [--upload-github] [--repo owner/repo]"
      exit 0
      ;;
    *)
      KEYSTORE_FILE="$1"
      shift
      ;;
  esac
done

if ! command -v keytool >/dev/null 2>&1; then
  echo "Error: 'keytool' not found." >&2
  echo "  - Android Termux : pkg install openjdk-17" >&2
  echo "  - Ubuntu/Debian  : sudo apt install openjdk-17-jdk-headless" >&2
  echo "  - macOS          : brew install openjdk@17" >&2
  exit 1
fi

if ! command -v base64 >/dev/null 2>&1; then
  echo "Error: 'base64' command not found." >&2
  exit 1
fi

if [ -e "$KEYSTORE_FILE" ]; then
  echo "Refusing to overwrite existing keystore: $KEYSTORE_FILE" >&2
  echo "Keep using your existing permanent keystore so future updates install in-place!" >&2
  exit 1
fi

B64_FILE="${KEYSTORE_FILE}.b64"
if [ -e "$B64_FILE" ]; then
  echo "Refusing to overwrite existing file: $B64_FILE" >&2
  exit 1
fi

echo "============================================================"
echo "  FARZ (فرز) — Permanent Release Keystore Generator"
echo "============================================================"
echo "Output file : $KEYSTORE_FILE"
echo "Key alias   : $KEY_ALIAS"
echo "Validity    : $VALIDITY_DAYS days (~27 years)"
echo "============================================================"
echo ""

read -r -s -p "Enter strong keystore password (min 12 chars): " KS_PASSWORD
echo ""
if [ "${#KS_PASSWORD}" -lt 8 ]; then
  echo "Error: Password must be at least 8 characters (12+ recommended)." >&2
  unset KS_PASSWORD
  exit 1
fi

read -r -s -p "Confirm keystore password: " KS_PASSWORD_CONFIRM
echo ""
if [ "$KS_PASSWORD" != "$KS_PASSWORD_CONFIRM" ]; then
  echo "Error: Passwords do not match." >&2
  unset KS_PASSWORD KS_PASSWORD_CONFIRM
  exit 1
fi
unset KS_PASSWORD_CONFIRM

export FARZ_TMP_KS_PASS="$KS_PASSWORD"
trap 'unset FARZ_TMP_KS_PASS KS_PASSWORD || true' EXIT

umask 077
keytool -genkeypair \
  -keystore "$KEYSTORE_FILE" \
  -storetype PKCS12 \
  -alias "$KEY_ALIAS" \
  -keyalg RSA \
  -keysize 4096 \
  -validity "$VALIDITY_DAYS" \
  -storepass:env FARZ_TMP_KS_PASS \
  -keypass:env FARZ_TMP_KS_PASS \
  -dname "CN=FARZ App, OU=Mobile, O=FARZ, L=Khartoum, C=SD"

chmod 600 "$KEYSTORE_FILE"

# Cross-platform single-line Base64 (works on GNU coreutils, Termux & macOS)
base64 < "$KEYSTORE_FILE" | tr -d '\r\n' > "$B64_FILE"
chmod 600 "$B64_FILE"

echo ""
echo "=== Signing Certificate Fingerprint (save for reference) ==="
keytool -list -v \
  -keystore "$KEYSTORE_FILE" \
  -alias "$KEY_ALIAS" \
  -storepass:env FARZ_TMP_KS_PASS \
  | grep -E "SHA1:|SHA256:" || true

echo ""
echo "Created securely (chmod 600):"
echo "  - Keystore : $KEYSTORE_FILE  (BACK UP OFFLINE!)"
echo "  - Base64   : $B64_FILE       (DELETE after uploading to GitHub Secrets!)"
echo ""

# Optional direct upload via GitHub CLI (never commits secrets to Git)
if [ "$UPLOAD_GITHUB" = "false" ] && command -v gh >/dev/null 2>&1; then
  read -r -p "Upload the 4 secrets directly to GitHub Actions now via 'gh'? [y/N]: " ANS
  if [[ "$ANS" =~ ^[Yy]$ ]]; then
    UPLOAD_GITHUB="true"
  fi
fi

if [ "$UPLOAD_GITHUB" = "true" ]; then
  if ! command -v gh >/dev/null 2>&1; then
    echo "Error: GitHub CLI ('gh') not found. Install it or copy the secrets manually." >&2
    exit 1
  fi
  if ! gh auth status >/dev/null 2>&1; then
    echo "Please sign in to GitHub CLI first:"
    gh auth login
  fi
  REPO_ARGS=()
  if [ -n "$GITHUB_REPO" ]; then
    REPO_ARGS=(-R "$GITHUB_REPO")
  fi
  echo "Uploading 4 encrypted secrets to GitHub Actions..."
  gh secret set FARZ_KEYSTORE_BASE64 "${REPO_ARGS[@]}" < "$B64_FILE"
  printf '%s' "$KS_PASSWORD" | gh secret set FARZ_KEYSTORE_PASSWORD "${REPO_ARGS[@]}"
  printf '%s' "$KEY_ALIAS" | gh secret set FARZ_KEY_ALIAS "${REPO_ARGS[@]}"
  printf '%s' "$KS_PASSWORD" | gh secret set FARZ_KEY_PASSWORD "${REPO_ARGS[@]}"
  echo ""
  echo "Done! All 4 secrets uploaded directly to GitHub Actions."
  rm -f "$B64_FILE"
  echo "Removed temporary Base64 file: $B64_FILE"
  echo "Remember: Keep an encrypted offline backup of '$KEYSTORE_FILE' and your password!"
  exit 0
fi

echo "=== Next Steps: Add Secrets in GitHub (DO NOT commit these files!) ==="
echo "Go to: GitHub -> Settings -> Secrets and variables -> Actions -> New repository secret"
echo ""
echo "  1. FARZ_KEYSTORE_BASE64   : single-line contents of $B64_FILE"
echo "  2. FARZ_KEYSTORE_PASSWORD : (the password you just entered)"
echo "  3. FARZ_KEY_ALIAS         : $KEY_ALIAS"
echo "  4. FARZ_KEY_PASSWORD      : (the same password you just entered)"
echo ""
echo "After adding the secrets, delete '$B64_FILE' and back up '$KEYSTORE_FILE' offline."
