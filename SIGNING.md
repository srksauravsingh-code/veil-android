# VEIL release signing (owner-only, offline)

The public repository and CI workflow must never contain the production signing key or its passwords. The manual "Prepare unsigned VEIL release" workflow creates an unsigned APK only. It is not an installable release. The ordinary debug build remains separate. No key has been generated on the owner's behalf.

## Prerequisites
- Complete release acceptance tests, privacy/legal review, and operational readiness.
- Use a trusted computer with JDK and Android SDK Build Tools installed.
- Use your existing production signing key if one exists. Do not generate a replacement for an already published app.
- Keep encrypted offline backups and protect the key with a strong unique password. Do not send credentials through chat, email, or GitHub issues.

## Prepare the unsigned APK
Run the manual workflow on main. After it succeeds, download the artifact, extract it, and verify its SHA256SUMS.txt against the downloaded APK. Review the actual source commit and CI results. The checksum detects corruption; it is not proof of trusted provenance.

## Generate a key only for a new app
On the owner's trusted computer, choose a private directory outside the repository. Run:
```sh
keytool -genkeypair -v -keystore veil-release.jks -keyalg RSA -keysize 3072 -validity 10000 -alias veil
```
Enter passwords locally when prompted. Keep the keystore outside source control. The ignore rules are a secondary safeguard, not a substitute for protecting the file.

## Align and sign
Use zipalign and apksigner from the installed Android SDK Build Tools (add their directory to PATH). Work on the downloaded unsigned APK locally:
```sh
zipalign -P 16 -f -v 4 VEIL-unsigned.apk VEIL-aligned.apk
apksigner sign --ks /path/to/veil-release.jks --ks-key-alias veil --out VEIL-release.apk VEIL-aligned.apk
apksigner verify --verbose --print-certs VEIL-release.apk
zipalign -c -P 16 -v 4 VEIL-release.apk
sha256sum VEIL-release.apk > SHA256SUMS-release.txt
```
Use a recent Build Tools version that supports the -P option. Enter passwords only at local prompts. On Windows, use the installed build tools and an equivalent SHA-256 utility (for example Get-FileHash).

## Distribution gate
Verify the signing certificate fingerprint against the owner's expected certificate, install and test on two devices, and complete security and legal acceptance. Keep the same application ID and signing certificate for updates, with increasing versionCode. A debug-signed test build may need to be uninstalled before installing the release-signed version; this can erase app-local data. Never share a private keystore. Publish only the signed APK and verified checksum via a trusted channel after acceptance.

Google Play publication is separate and is not part of this free direct-APK release configuration. No stable APK has been signed or published by this workflow.
