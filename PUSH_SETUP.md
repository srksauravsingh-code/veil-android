# VEIL push notification integration gate

VEIL 4.2 RC1 adds the Firebase Android SDK, matching public app configuration, opt-in token registration and a data-only receiver. Push sending remains disabled. No FCM sender credential has been supplied.

## Implemented server foundation
Private recipient-specific device-registration and coalesced pending-message tables, enqueue trigger, feature gate (disabled), and expired queue cleanup. A service-only registration RPC and authenticated Edge Function are deployed. Registration, conflict rejection, rotation and removal tests passed using synthetic values; no real device token has been verified. No push notification has been sent. Transactional tests verified disabled behavior, recipient isolation, coalescing and message deletion cascade.

## Owner setup needed
1. Firebase project veil-messenger-b19c6 and Android app com.veil.anonymous are configured from the owner-supplied public client JSON. Confirm the Spark plan and keep Analytics disabled.
2. The client configuration is in app/google-services.json. It is public client metadata, not a server credential. Restrict its API key to Firebase-required APIs and review project security settings.
3. Authorize an appropriately scoped server-side FCM HTTP v1 sender. Store credentials only in server-side secret storage. Never commit service-account credentials, device tokens or private keys to the public GitHub repository or paste them in chat.
4. Android opt-in token registration, rotation/revocation paths and receiver are implemented. Verify on two real devices; automatic FCM registration is disabled, and periodic checks remain a fallback. Sender must issue data-only messages with kind=friend_message and message_id, never notification payloads or plaintext message content.
5. Implement trusted queue processing, verify recipient membership, unread/deleted/block state and subscription validity immediately before dispatch; handle retries and invalid tokens. Use generic notification content without names, message text or invite secrets. Enable the feature gate only after device-to-device testing and privacy notice review.
6. Incoming call push requires a separate short-lived invitation protocol, authentication and Android notification handling; no automatic camera/microphone activation. Delivery is not guaranteed when force-stopped or under OS restrictions.

FCM product documentation: https://firebase.google.com/docs/cloud-messaging/android/get-started
Firebase pricing: https://firebase.google.com/pricing

No paid upgrades are authorized. Do not enable billing without explicit owner approval.
