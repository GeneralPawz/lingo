# Windows only. Protect a local PKCS12 password with the current account's DPAPI.
[CmdletBinding()]
param([switch]$Initialize)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$keys = Join-Path $root '.signing'
$key = Join-Path $keys 'lingo.p12'
$secret = Join-Path $keys 'password.dpapi'
$output = Join-Path $root 'app\build\outputs\apk\release'
$unsigned = Join-Path $output 'app-release-unsigned.apk'
$signed = Join-Path $output 'Lingo-1.0.0.apk'
$signer = Join-Path $env:ANDROID_HOME 'build-tools\35.0.0\apksigner.bat'
$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
foreach ($file in @($signer,$keytool,$unsigned)) {
    if (!(Test-Path -LiteralPath $file -PathType Leaf)) { throw "Missing $file" }
}
if ($Initialize) {
    if (Test-Path -LiteralPath $keys) { throw 'Signing directory exists. Refusing to replace an identity.' }
    New-Item -ItemType Directory -Path $keys | Out-Null
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $bytes = New-Object byte[] 36
    try {
        $rng.GetBytes($bytes)
        $password = ConvertTo-SecureString ([Convert]::ToBase64String($bytes)) -AsPlainText -Force
        ConvertFrom-SecureString $password | Set-Content -LiteralPath $secret -Encoding ASCII
    } finally { $rng.Dispose(); [Array]::Clear($bytes,0,$bytes.Length) }
}
$password = ConvertTo-SecureString (Get-Content -LiteralPath $secret)
try {
    $env:LINGO_SIGNING_PASS = [Net.NetworkCredential]::new('', $password).Password
    if ($Initialize) {
        & $keytool -genkeypair -storetype PKCS12 -keystore $key -alias lingo -keyalg RSA -keysize 3072 -validity 12000 -dname 'CN=Lingo Android' -storepass:env LINGO_SIGNING_PASS
        if ($LASTEXITCODE) { throw 'Key generation failed' }
    }
    & $signer sign --ks $key --ks-key-alias lingo --ks-pass env:LINGO_SIGNING_PASS --out $signed $unsigned
    if ($LASTEXITCODE) { throw 'APK signing failed' }
} finally {
    $env:LINGO_SIGNING_PASS = $null
    $password.Dispose()
}
& $signer verify --verbose --print-certs $signed
if ($LASTEXITCODE) { throw 'Signature verification failed' }
Get-FileHash -Algorithm SHA256 -LiteralPath $signed | Format-List Path,Hash
