# SAIFUL VIP REMOTE

Consent-based Android remote support and screen-sharing application built with Kotlin, Jetpack Compose, Firebase Authentication, Firebase Realtime Database, WebRTC (`stream-webrtc-android`), Android `MediaProjection`, and opt-in `AccessibilityService`.

## Implemented Features
- **Identity & Theme**: Package `com.saiful.vipremote`, minSdk 26 (Android 8.0), JDK 17, Premium Black + Purple Material 3 design with bundled Space Grotesk, Plus Jakarta Sans, and JetBrains Mono fonts.
- **Authentication**:
  - Username + password registration and sign-in via Firebase Auth.
  - Unique username validation (`^[a-z0-9_]{3,20}$`) and atomic RTDB `usernameIndex` claim with automatic rollback on duplicate collision.
  - Persistent login session via `FirebaseAuth.AuthStateListener` and clean logout.
  - Passwords are never stored in Realtime Database or logs.
- **User-to-User Connections & Presence**:
  - Real-time online/offline/in-session presence with `onDisconnect()` cleanup.
  - Search users by unique `@username`.
  - Send, receive, accept, reject, and cancel connection requests with duplicate prevention in both app logic and RTDB rules.
  - Connected peers list with live presence and peer disconnect.
- **Consent-Based Screen Sharing (MediaProjection + WebRTC)**:
  - Explicit session request & acceptance required before any capture begins.
  - Official Android `MediaProjectionManager.createScreenCaptureIntent()` dialog on every sharing session.
  - Persistent foreground service (`ScreenShareService`, `foregroundServiceType="mediaProjection"`) with ongoing notification and immediate **STOP SHARING** action.
  - Automatic teardown if the user revokes permission via Android's status bar chip or locks the screen (`MediaProjection.Callback.onStop()`).
  - Real-time WebRTC signaling (SDP Offer/Answer + ICE candidates) over Firebase RTDB.
  - Built-in STUN (`stun.l.google.com:19302`) and user-configurable custom TURN relay settings saved in DataStore.
- **Consent-Gated Remote Interaction (AccessibilityService)**:
  - Disabled by default; shows an explicit explanation dialog before opening Android Accessibility Settings.
  - `canRetrieveWindowContent="false"` in `accessibility_service_config.xml` so screen text/passwords are never read.
  - Requires explicit per-session approval toggle by the sharer AND only supports normalized TAP, SWIPE, Back, Home, and Recents over WebRTC `DataChannel`.
  - Immediate **STOP CONTROL** button both in-app and in the foreground notification.

## Authentication Note (Synthetic Email Alias)
Firebase Authentication does not natively provide a username/password provider. This app maps each username to `<username>@saifulvip.example`. Because this is not a real inbox, email verification and password-reset emails are unavailable without migrating to real email addresses or a custom backend.

## STUN / TURN & Multi-Device Testing Notes
- **STUN**: `stun:stun.l.google.com:19302` and `stun:stun1.l.google.com:19302` are preconfigured for peer-to-peer NAT traversal on standard Wi-Fi networks.
- **TURN Server**: Devices behind strict symmetric NATs or carrier cellular firewalls require a TURN server (e.g., `coturn`). Configure your `turn:host:3478`, username, and credential inside **Settings -> WebRTC STUN / TURN Servers**.
- **Two Real Devices Needed**: End-to-end live screen streaming and remote gesture control require running the app on two physical Android devices (or two separate accounts) with Firebase Email/Password Auth enabled and `database.rules.json` published.

## GitHub Actions Automated APK Build
- Workflow file: `.github/workflows/build-apk.yml`
- Automatically runs on pushes/PRs to `main` or `master`, or manually via **Actions -> Build SAIFUL VIP REMOTE APK -> Run workflow**.
- Uses JDK 17, provisions `debug.keystore` from `debug.keystore.base64` (with `keytool` fallback), runs `:app:testDebugUnitTest`, builds `app/build/outputs/apk/debug/app-debug.apk`, and uploads it as the `SAIFUL-VIP-REMOTE-debug-apk` artifact.
