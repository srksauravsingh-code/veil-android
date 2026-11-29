# VEIL — Privacy notice (beta draft)
Last updated: 29 November 2026

**Release status:** VEIL is an experimental 18+ anonymous communication service. This draft must be reviewed by the operator, and a verified privacy/grievance contact must be published before general public distribution.

## Information processed
Ordinary chat does not require a registered account, name, phone number, or email. The service generates a random session credential; its hash, session timestamps, language and optional interests are processed for matching and access control. Match identifiers and temporary public keys support private conversations. The server processes encrypted message, attachment and call-signaling envelopes, timestamps and expiration information. Reports contain reasons and conversation/session identifiers. Hosting and networking providers may process IP addresses and request metadata in accordance with their own practices. No claim of complete anonymity or zero logging is made.

## Private messages and calls
Private text and media use experimental client-side encryption. Peer identity is not independently authenticated, and the implementation has not undergone an independent security audit. Direct WebRTC calls may expose IP addresses to the other participant and to network/STUN infrastructure. TURN relay is not configured; calls may fail on some networks. Do not share sensitive personal information.

## Device permissions
Microphone and camera permissions are requested for intentionally initiated or accepted voice/video features. The Android file picker is used for user-selected attachments and saving received files. Saved attachments remain on the device until the user deletes them. Voice recordings may temporarily exist in the app cache during recording or playback. Permissions can be withdrawn in Android Settings.

## Friends Messenger beta
Friends mode uses a persistent random device credential, a single-use invitation secret (24-digit cryptographically random PIN for new invitations, with legacy 64-character codes supported) and locally stored conversation keys. Messages are encrypted client-side using a shared invitation secret and are stored separately from anonymous conversations without automatic expiry. The invitation secret must be kept private; the SMS or sharing provider and anyone who obtains the code may be able to access the secret. Device loss, clearing app data or reinstalling can permanently remove access to the keys; account recovery is not provided. Storage and service quotas apply. Deletion for me hides a message from that participant; deletion for everyone removes the sender's message from the service. Other copies may remain. A selected phone number is used locally to open the SMS composer; no address book is uploaded. If notifications are enabled, the device credential is also stored in app-private preferences and used to check unread message identifiers. Notifications show generic text, not message contents. Foreground checks are periodic; background Android jobs can be delayed or stopped and do not provide immediate push delivery. Notifications can be disabled in Android settings. No automatic phone-number discovery is available.

Friends attachments use the same experimental shared-secret encryption and are stored without an automatic expiry. Selected files are not uploaded until sending is confirmed. The beta limits individual attachments to 950,000 bytes and aggregate friend attachment payloads to 30 MB; sending stops when the limit is reached. Downloaded copies remain on the recipient device until deleted locally.

Friends voice messages are limited to 30-second recordings and 512,000 bytes, count toward the persistent attachment storage limit, and do not expire automatically. Recording requires microphone permission and user confirmation before upload. Temporary native audio files are cleaned up during normal playback/recording completion and activity lifecycle cleanup. Recipients can retain copies outside the service.

Friends audio and video calling are experimental foreground-only features. Video calls require separate acceptance and camera permission; the camera can be stopped and restarted or switched during the call. Call video is not intentionally stored by the service. Recipients may independently record it. Both participants must open the same conversation and enable calls; microphone access requires consent. Direct peer-to-peer networking may disclose IP addresses and has no TURN relay. Encrypted call signaling expires after 90 seconds and is subject to periodic cleanup. Call audio is not intentionally stored by the service, although recipients may record independently. Friend chat history remains persistent.

Friends profiles optionally store a display name, About text, a small JPEG profile photo and a text status. Profile fields are stored server-side and are NOT end-to-end encrypted. Profile sharing and online/last-seen sharing are separate opt-in controls, both disabled by default; shared data is available to connected, unblocked friends. Profile photos are resized on-device to 128 × 128 pixels and limited to 16,384 bytes, with a 12 MB aggregate photo payload limit. Text status is visible for up to 24 hours and scheduled cleanup runs every 15 minutes. Presence is approximate, based on foreground Friends Messenger heartbeats; an abrupt disconnect can show online for up to about 35 seconds. Disabling presence clears the stored last-seen time. Profile photo and text can be changed or removed through profile settings. Recipients may retain copies. Anonymous chat does not expose these profile fields.

Phone contact selection is optional and uses Android's system picker without bulk contact access. Only the selected display name is saved locally as a conversation label; the chosen phone number is held temporarily in app memory to open the SMS composer when you explicitly request sharing. No phone number or full address book is sent to VEIL servers. You may join an invitation without selecting a contact.

Optional Firebase Cloud Messaging: enabling friend notifications in VEIL 4.2 explicitly permits Google/Firebase to generate an installation registration token. VEIL stores that token associated with your friend device credential, only for generic notification delivery; it is not a message or conversation encryption key. Automatic FCM registration and analytics collection are disabled by default. Disabling notifications requests deletion of the token and server subscription; offline requests may not complete immediately. No message text, friend names, private invitation codes, audio or video are included in the intended FCM data payload. Google Play services and Google infrastructure are involved in push delivery. Server-side push delivery is disabled until sender authorization and testing are complete; periodic notifications remain available as fallback.

## Public communities
Communities are disabled until moderation is operational. If enabled, community posts are public to room participants and not end-to-end encrypted. Reported content can be retained for moderation. Guest aliases are generated by the service. Do not post personal information.

## Retention and deletion
- Private text: selected service expiry of 30 seconds, 1 minute, 5 minutes, 15 minutes, or 1 hour.
- Attachments and voice messages: up to 15 minutes.
- Call signaling: 90 seconds.
- Room invitations: 10 minutes.
- Community posts: 15 minutes; reported community text: up to 24 hours.
- Inactive chat session cleanup: after one hour; community membership cleanup after 20 minutes of inactivity.
- A database cleanup job is configured every five minutes; physical deletion may occur later if a run is delayed or fails. Backups and infrastructure logs may have separate retention. Private report metadata and administrator audit records do not yet have a verified independent retention schedule.

Ending a session or leaving a room does not erase recipient copies, screenshots, downloaded files, provider logs or backups. Users may end their sessions and delete local copies. A verified contact and process for applicable privacy requests must be established before public launch.

## Hosting and disclosure
VEIL uses Vercel hosting and Supabase backend infrastructure. Direct calls use STUN infrastructure. Data may be processed by those providers in accordance with their applicable terms. Reported community content may be reviewed by authorized moderators. Information may be disclosed when legally required. This draft does not establish a verified jurisdiction, legal basis, or operator identity.

## Operator contact
Pending verification and publication by the operator. Do not publish this draft as a finalized privacy policy until this information and applicable legal requirements have been reviewed.
