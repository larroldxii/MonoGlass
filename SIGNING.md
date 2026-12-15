# One-time permanent APK signing setup

Android only accepts updates with a compatible signing certificate, the same package name and a non-decreasing version code. Older MonoGlass builds were signed with temporary CI debug keys. Their private keys were not retained; switching to the permanent key requires a one-time uninstall/reinstall if signatures differ. Back up designs in Settings first. Launcher placements and Home Assistant credentials are not restored by design backups.

## Windows (recommended)
1. Install JDK 17 or newer and GitHub CLI. In PowerShell, verify that keytool and gh are available and run gh auth login.
2. Download scripts/setup-signing.ps1 from this repository. Review it, then run it in PowerShell.
3. Choose a strong keystore password when prompted. Enter that same password when GitHub CLI asks for the password secret. The script creates a PKCS12 key at %USERPROFILE%\MonoGlass-signing\monoglass.p12, uploads the three Actions secrets, and triggers a build. It reuses the same file on subsequent runs. Keep a secure offline backup and never commit the private key or password.
4. In Actions, verify the build and release passed. Download the APK from Releases. Back up the old app before the one-time migration, then restore the backup inside the new app.

## Manual setup (any OS)
Create a PKCS12 key with alias monoglass in a private folder outside the source repository:
    keytool -genkeypair -keystore monoglass.p12 -storetype PKCS12 -alias monoglass -keyalg RSA -keysize 3072 -validity 10000

Export its public certificate (not the private key):
    keytool -exportcert -alias monoglass -storetype PKCS12 -keystore monoglass.p12 -file monoglass-public.cer

Set three repository Actions secrets through GitHub CLI or Settings → Secrets and variables → Actions:
- MONOGLASS_KEYSTORE_BASE64: Base64 of the PKCS12 file (Base64 is not encryption).
- MONOGLASS_KEYSTORE_PASSWORD: the same keystore/key password.
- MONOGLASS_CERT_SHA256: SHA-256 hash of the DER public certificate file, 64 hex digits without colons.

Use the same private key for every future release. Never send secrets through chat or commit them. Run Build MonoGlass APK from Actions.

## Release safeguards
CI builds and tests can run without the secrets, but temporary debug APKs are not published as public releases. A partially configured key fails signing. The workflow verifies the APK and checks its signer against the expected fingerprint and the previous public stable release's certificate fingerprint, when present. Public releases contain the APK and the public certificate fingerprint. A changed certificate blocks publication.

Keep your private key backed up. Losing it can prevent updates. This is persistent sideload signing, not yet Play Store release signing.
