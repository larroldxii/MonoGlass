# Persistent APK signing (one-time owner setup)

MonoGlass's existing CI workflow accepts two GitHub Actions repository secrets:
- MONOGLASS_KEYSTORE_BASE64
- MONOGLASS_KEYSTORE_PASSWORD

The keystore must be PKCS12, with alias monoglass and the same store/key password. Keep a secure offline backup. Never commit the keystore, password or Base64 content to the public repository. Base64 is not encryption.

On a trusted computer with JDK 17, GitHub CLI and Python installed, sign in to GitHub CLI and create a private directory outside your clone. In that directory run:

```sh
keytool -genkeypair -v -keystore monoglass.p12 -storetype PKCS12 -alias monoglass -keyalg RSA -keysize 3072 -validity 10000
```

Choose a strong unique password when prompted. Use the same password for the private key. Keep this file in a secure backup location.

To set the keystore secret directly (without printing it):
```sh
python -c "import base64; from pathlib import Path; print(base64.b64encode(Path('monoglass.p12').read_bytes()).decode())" | gh secret set MONOGLASS_KEYSTORE_BASE64 --repo larroldxii/MonoGlass
gh secret set MONOGLASS_KEYSTORE_PASSWORD --repo larroldxii/MonoGlass
```
Enter the keystore password when prompted by gh. Alternatively use Settings → Secrets and variables → Actions → New repository secret, keeping the encoded key and password out of source files and chat.

Run Build MonoGlass APK from the Actions tab. Check that the release notes say it was signed with the configured persistent key. Save a backup of your designs before installing. Switching from a previous debug signature to the new key may require uninstalling the old app once. Future APKs signed by the same key can update in place, provided their version codes do not decrease. Do not rotate or replace the key casually. This setup is not yet a Play Store signing configuration.
