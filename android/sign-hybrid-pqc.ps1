<#
.SYNOPSIS
    Signs a release APK with Android APK Signature Scheme v3.2 Hybrid Post-Quantum
    (EC secp521r1 + NIST FIPS 204 ML-DSA-87) chained via v3 Signing Certificate
    Lineage from the existing RSA-4096 release key.

.DESCRIPTION
    - Android 8–16 devices verify the original RSA-4096 signature (v2 + v3) so
      existing installations upgrade cleanly without losing progress.
    - Android 17+ devices verify the v3.2 Hybrid block (EC-521 + ML-DSA-87)
      backed by the cryptographic proof-of-rotation lineages.

    Reads credentials from android/keystore.properties and
    android/hybrid-keystore.properties (both gitignored).
#>
param(
    [Parameter(Mandatory = $true)]
    [string]$ApkPath,

    [string]$OutputPath = "",
    [string]$Jdk25Home = $(if ($env:HANZI_PQC_JAVA_HOME) { $env:HANZI_PQC_JAVA_HOME } else { "C:\tools\jdk-25" }),
    [string]$BuildTools37 = $(if ($env:ANDROID_HOME) { "$env:ANDROID_HOME\build-tools\37.0.0" } else { "C:\tools\android-sdk\build-tools\37.0.0" })
)

$ErrorActionPreference = "Stop"

function Read-SimpleProps([string]$Path) {
    if (-not (Test-Path $Path)) { throw "Missing properties file: $Path" }
    $map = @{}
    Get-Content $Path | ForEach-Object {
        $line = $_.Trim()
        if ($line -and -not $line.StartsWith("#") -and -not $line.StartsWith("!")) {
            $idx = $line.IndexOf("=")
            if ($idx -gt 0) {
                $map[$line.Substring(0, $idx).Trim()] = $line.Substring($idx + 1).Trim()
            }
        }
    }
    return $map
}

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$props = Read-SimpleProps (Join-Path $scriptDir "keystore.properties")
$hprops = Read-SimpleProps (Join-Path $scriptDir "hybrid-keystore.properties")

$apksigner = Join-Path $BuildTools37 "apksigner.bat"
if (-not (Test-Path $apksigner)) { throw "apksigner 37.0.0 not found at $apksigner" }
if (-not (Test-Path (Join-Path $Jdk25Home "bin\java.exe"))) { throw "JDK 24+ not found at $Jdk25Home" }

$env:JAVA_HOME = $Jdk25Home
$env:PATH = "$Jdk25Home\bin;$env:PATH"
$env:HANZI_OLD_STORE_PASS = $props["storePassword"]
$env:HANZI_OLD_KEY_PASS = $props["keyPassword"]
$env:HANZI_HYBRID_PASS = $hprops["hybridStorePassword"]

$target = if ($OutputPath) { $OutputPath } else { $ApkPath }
$signArgs = @(
    "sign",
    "--min-sdk-version", "26",
    "--hybrid-min-sdk-version", "37",
    "--v1-signing-enabled", "true",
    "--v2-signing-enabled", "true",
    "--v3-signing-enabled", "true",
    "--v4-signing-enabled", "false",
    "--ks", $props["storeFile"],
    "--ks-key-alias", $props["keyAlias"],
    "--ks-pass", "env:HANZI_OLD_STORE_PASS",
    "--key-pass", "env:HANZI_OLD_KEY_PASS",
    "--next-signer",
    "--hybrid-signer-role", "classical",
    "--signer-lineage", $hprops["hybridClassicalLineage"],
    "--ks", $hprops["hybridStoreFile"],
    "--ks-key-alias", $hprops["hybridClassicalAlias"],
    "--ks-pass", "env:HANZI_HYBRID_PASS",
    "--key-pass", "env:HANZI_HYBRID_PASS",
    "--next-signer",
    "--hybrid-signer-role", "pqc",
    "--signer-lineage", $hprops["hybridPqcLineage"],
    "--ks", $hprops["hybridStoreFile"],
    "--ks-key-alias", $hprops["hybridPqcAlias"],
    "--ks-pass", "env:HANZI_HYBRID_PASS",
    "--key-pass", "env:HANZI_HYBRID_PASS",
    "--in", $ApkPath,
    "--out", $target
)

& $apksigner @signArgs
if ($LASTEXITCODE -ne 0) { throw "apksigner v3.2 hybrid sign failed (exit $LASTEXITCODE)" }

& $apksigner verify --verbose --print-certs $target
if ($LASTEXITCODE -ne 0) { throw "apksigner v3.2 hybrid verify failed (exit $LASTEXITCODE)" }
