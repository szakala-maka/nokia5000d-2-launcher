param([Parameter(Mandatory=$true)][string]$Version)
$ErrorActionPreference = 'Stop'
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw 'Expected a semantic version' }
$android = Join-Path $env:ANDROID_HOME 'build-tools\36.0.0'
$key = Join-Path $env:USERPROFILE '.android\nokia5000d2-release.jks'
$apk = "build\Nokia-5000d-2-Native-Launcher-v$Version.apk"
$source = 'app\build\outputs\apk\release\app-release-unsigned.apk'
if (!(Test-Path -LiteralPath $key)) { throw 'Release signing key unavailable' }
if (!(Select-String -LiteralPath app/build.gradle -SimpleMatch "versionName '$Version'")) { throw 'Version mismatch' }
$secret = Get-Content -LiteralPath "$key.dpapi" | ConvertTo-SecureString
try {
    $env:APK_SECRET = [System.Net.NetworkCredential]::new('', $secret).Password
    & "$android\apksigner.bat" sign --ks $key --ks-key-alias rm362 --ks-pass env:APK_SECRET --out $apk $source
    if ($LASTEXITCODE) { throw 'Signing failed' }
} finally {
    Remove-Item -LiteralPath Env:APK_SECRET -ErrorAction SilentlyContinue
}
& "$android\apksigner.bat" verify --verbose --print-certs $apk
if ($LASTEXITCODE) { throw 'Verification failed' }
Get-FileHash -LiteralPath $apk | Format-List
