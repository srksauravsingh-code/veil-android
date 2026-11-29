# VEIL push notification integration gate

The verified 4.1 RC2 APK still uses periodic Android unread checks. It does not contain an FCM client.

## Implemented server foundation
Private recipient-specific device-registration and coalesced pending-message tables, enqueue trigger, feature gate (disabled), and expired queue cleanup. No Firebase token has been registered and no notification is being sent to Google. Transactional tests verified disabled behavior, recipient isolation, coalescing and message deletion cascade.

## Owner setup needed
1. Create or authorize an existing Firebase project on the Spark plan, with Google Analytics disabled unless explicitly desired.
2. Register Android application ID `com.veil.anonymous`. Obtain the official Android configuration and confirm the project identity.
3. Authorize an appropriately scoped server-side FCM HTTP v1 sender. Store credentials only in server-side secret storage. Never commit service-account credentials, device tokens or private keys to the public GitHub repository or paste them in chat.
4. Implement and test Android FCM token registration/rotation/revocation on explicit opt-in, respecting Android notification permissions. Disable auto-initialization before consent. Keep periodic delivery as a fallback where supported.
5. Implement trusted queue processing, verify recipient membership, unread/deleted/block state and subscription validity immediately before dispatch; handle retries and invalid tokens. Use generic notification content without names, message text or invite secrets. Enable the feature gate only after device-to-device testing and privacy notice review.
6. Incoming call push requires a separate short-lived invitation protocol, authentication and Android notification handling; no automatic camera/microphone activation. Delivery is not guaranteed when force-stopped or under OS restrictions.

FCM product documentation: https://firebase.google.com/docs/cloud-messaging/android/get-started
Firebase pricing: https://firebase.google.com/pricing

No paid upgrades are authorized. Do not enable billing without explicit owner approval.
