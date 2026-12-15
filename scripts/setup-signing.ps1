# Run on a trusted Windows PC. Requires JDK 17+ and authenticated GitHub CLI.
$ErrorActionPreference = 'Stop'
$repo = 'larroldxii/MonoGlass'
Get-Command keytool, gh -ErrorAction Stop | Out-Null
gh auth status
if ($LASTEXITCODE -ne 0) { throw 'Run gh auth login first.' }
$dir = Join-Path $env:USERPROFILE 'MonoGlass-signing'
New-Item -ItemType Directory -Path $dir -Force | Out-Null
$key = Join-Path $dir 'monoglass.p12'
if (-not (Test-Path $key)) {
    Write-Host 'Create a strong keystore password and keep it in a password manager.'
    keytool -genkeypair -keystore $key -storetype PKCS12 -alias monoglass -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=MonoGlass'
    if ($LASTEXITCODE -ne 0) { throw 'Key creation failed.' }
} else {
    Write-Host 'Using the existing key. Do not replace it.'
}
$cert = Join-Path $dir 'monoglass-public.cer'
keytool -exportcert -alias monoglass -storetype PKCS12 -keystore $key -file $cert
if ($LASTEXITCODE -ne 0) { throw 'Could not export certificate.' }
$sha = (Get-FileHash -Algorithm SHA256 -Path $cert).Hash.ToLowerInvariant()
[Convert]::ToBase64String([IO.File]::ReadAllBytes($key)) | gh secret set MONOGLASS_KEYSTORE_BASE64 --repo $repo
if ($LASTEXITCODE -ne 0) { throw 'Could not upload key secret.' }
Write-Host 'Enter the SAME keystore password at the GitHub CLI prompt.'
gh secret set MONOGLASS_KEYSTORE_PASSWORD --repo $repo
if ($LASTEXITCODE -ne 0) { throw 'Could not upload password secret.' }
$sha | gh secret set MONOGLASS_CERT_SHA256 --repo $repo
if ($LASTEXITCODE -ne 0) { throw 'Could not upload fingerprint secret.' }
Write-Host "Private signing key stored at $key. Back it up securely. Never upload it to the repository."
Write-Host 'Triggering permanent-signed build...'
gh workflow run build-apk.yml --repo $repo --ref main
if ($LASTEXITCODE -ne 0) { throw 'Secrets configured; run Build MonoGlass APK manually from Actions.' }
Write-Host 'Open https://github.com/larroldxii/MonoGlass/actions to check the build.'
