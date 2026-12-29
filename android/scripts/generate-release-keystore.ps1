# Helper script to generate a PERMANENT release signing keystore for FARZ (فرز) on Windows
# and optionally upload the 4 secrets directly to GitHub Actions via GitHub CLI (gh).
#
# SECURITY:
# - Never commit the .jks or .b64 files or passwords to Git.
# - Passwords are read securely and passed via environment variables.
# - Secrets are piped to `gh secret set` via stdin.

param(
    [string]$KeystoreFile = "farz-release.jks",
    [string]$KeyAlias = "farz_release",
    [int]$ValidityDays = 10000,
    [switch]$UploadGitHub,
    [string]$Repo = ""
)

$ErrorActionPreference = "Stop"

if (-not (Get-Command keytool -ErrorAction SilentlyContinue)) {
    Write-Error "keytool not found. Install JDK 17 (Temurin) or add Android Studio's jbr\bin to PATH."
    exit 1
}

if (Test-Path $KeystoreFile) {
    Write-Error "Refusing to overwrite existing keystore: $KeystoreFile"
    exit 1
}

$B64File = "$KeystoreFile.b64"
if (Test-Path $B64File) {
    Write-Error "Refusing to overwrite existing file: $B64File"
    exit 1
}

$sec1 = Read-Host -AsSecureString "Enter strong keystore password (min 12 chars)"
$sec2 = Read-Host -AsSecureString "Confirm keystore password"

$bstr1 = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec1)
$bstr2 = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec2)
$plain1 = [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr1)
$plain2 = [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr2)
[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr1)
[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr2)

if ($plain1.Length -lt 8) {
    Write-Error "Password must be at least 8 characters (12+ recommended)."
    exit 1
}
if ($plain1 -ne $plain2) {
    Write-Error "Passwords do not match."
    exit 1
}
$plain2 = $null

$env:FARZ_TMP_KS_PASS = $plain1
try {
    & keytool -genkeypair `
        -keystore $KeystoreFile `
        -storetype PKCS12 `
        -alias $KeyAlias `
        -keyalg RSA `
        -keysize 4096 `
        -validity $ValidityDays `
        -storepass:env FARZ_TMP_KS_PASS `
        -keypass:env FARZ_TMP_KS_PASS `
        -dname "CN=FARZ App, OU=Mobile, O=FARZ, L=Khartoum, C=SD"

    if ($LASTEXITCODE -ne 0) { throw "keytool failed." }

    $b64 = [Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path $KeystoreFile)))
    Set-Content -Path $B64File -Value $b64 -NoNewline -Encoding Ascii

    Write-Host "`n=== Signing Certificate Fingerprint ===" -ForegroundColor Cyan
    & keytool -list -v -keystore $KeystoreFile -alias $KeyAlias -storepass:env FARZ_TMP_KS_PASS |
        Select-String -Pattern "SHA1:|SHA256:"

    if (-not $UploadGitHub -and (Get-Command gh -ErrorAction SilentlyContinue)) {
        $ans = Read-Host "Upload the 4 secrets directly to GitHub Actions now via 'gh'? [y/N]"
        if ($ans -match "^[Yy]$") { $UploadGitHub = $true }
    }

    if ($UploadGitHub) {
        if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
            Write-Error "GitHub CLI (gh) not found. Install it or add the secrets manually."
            exit 1
        }
        $repoArgs = @()
        if ($Repo) { $repoArgs = @("-R", $Repo) }

        $b64 | & gh secret set FARZ_KEYSTORE_BASE64 @repoArgs
        $plain1 | & gh secret set FARZ_KEYSTORE_PASSWORD @repoArgs
        $KeyAlias | & gh secret set FARZ_KEY_ALIAS @repoArgs
        $plain1 | & gh secret set FARZ_KEY_PASSWORD @repoArgs

        Remove-Item -Path $B64File -Force -ErrorAction SilentlyContinue
        Write-Host "`nAll 4 secrets uploaded to GitHub Actions and temporary .b64 removed." -ForegroundColor Green
    } else {
        Write-Host "`nAdd these 4 secrets in GitHub -> Settings -> Secrets and variables -> Actions:" -ForegroundColor Yellow
        Write-Host "  1. FARZ_KEYSTORE_BASE64   : contents of $B64File"
        Write-Host "  2. FARZ_KEYSTORE_PASSWORD : (password you entered)"
        Write-Host "  3. FARZ_KEY_ALIAS         : $KeyAlias"
        Write-Host "  4. FARZ_KEY_PASSWORD      : (same password)"
        Write-Host "Delete $B64File after uploading, and back up $KeystoreFile offline!"
    }
} finally {
    Remove-Item Env:FARZ_TMP_KS_PASS -ErrorAction SilentlyContinue
    $plain1 = $null
}
