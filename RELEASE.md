# VEIL 2.0 — Release candidate

This is an Android WebView-based beta for adults, not a fully native application or independently audited secure messaging service.

## Build
Use GitHub Actions → Build VEIL APK. The workflow checks JavaScript syntax, compiles the debug APK, runs Android lint, verifies the APK signature, and produces an APK and SHA-256 checksum. A successful build is required before distribution.

## Included source modules
- Anonymous one-to-one chat and private invitations using the hosted VEIL site.
- Optional interest matching and message expiration.
- Android document/image selection and explicit file saving.
- Consent-based voice recording and playback.
- Experimental peer-to-peer audio and video calls.
- Gated public communities.
- Owner-only moderation functions in the Supabase console.

## Release limitations
- Communities remain disabled pending active moderation and readiness review.
- Calls use direct WebRTC with STUN, without TURN. Peer and infrastructure IP visibility is possible; connectivity is not guaranteed.
- Text and media encryption is experimental; peer identity is not independently authenticated. Public community posts are not end-to-end encrypted.
- Expiry restricts retrieval on the service and periodic cleanup removes expired records. Recipients can keep copies.
- Device-to-device call, media and message testing, penetration testing and load testing are outstanding.
- This workflow creates a debug-signed APK, not a Play Store release. Different signing keys may require uninstalling a prior test build. Do not publish debug builds as a stable production release.
- Free-tier quotas apply.

## Manual acceptance checklist
1. Verify the APK checksum and install on two test Android devices.
2. Check startup, private-room invitations, interest matching and anonymous message exchange.
3. Check message expiry and session termination, including report/block.
4. Verify image, PDF and text file sharing and saving.
5. Verify voice preview, cancellation, send and playback; confirm microphone permission is requested.
6. Test audio and video calls after both parties consent; verify mute, camera switching, ending calls and loss of connectivity.
7. Check that backgrounding or ending a session closes media capture.
8. Verify public communities remain disabled and normal users cannot access admin functions.
9. Test low-memory, rotation, network failure and unsupported WebView behavior.

Do not distribute as a production-ready release until acceptance testing and security review are complete.
