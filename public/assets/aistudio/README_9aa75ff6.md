# SAIFUL VIP REMOTE — Firebase starter

## Included in this build
- Black + Purple Android Compose UI
- Firebase Authentication registration and sign-in
- Username index in Firebase Realtime Database
- Send connection request by username
- Receiver sees incoming requests and can Accept or Reject
- Basic Realtime Database security rules template

## Not included in this ZIP
- Live screen capture / WebRTC media transport
- Remote click or Accessibility control
- Push notifications when the app is closed
- Production-grade trusted-user/session renewal

These require additional Android components, a signaling/TURN deployment, device-owner consent UI, foreground service lifecycle, and end-to-end testing. This ZIP is a functional Firebase authentication + username request/accept starter, not a completed remote-control app.

Accepting a request only changes its database status. It does not start screen capture or remote control. Android MediaProjection consent and visible foreground-session controls are required for each screen-sharing session.

## Firebase Console setup — REQUIRED
1. Open Firebase Console for project `account-636da`.
2. Authentication -> Sign-in method -> enable **Email/Password**.
3. Realtime Database -> create/confirm the database at the configured URL.
4. Realtime Database -> Rules -> paste `database.rules.json` and Publish.
5. Check that the Android app is registered to package name `com.saiful.vipremote` if you later add Google services or FCM.

The provided Firebase web-style config values are embedded via FirebaseOptions. The API key identifies the Firebase project; it is not an authorization secret. Database rules and Authentication must be configured correctly.

## Username login implementation note
Firebase Authentication does not provide username/password as a native provider. This starter maps each username to an internal alias `username@saifulvip.example` for Email/Password Auth. This is not a real email address, so email verification and password-reset emails are not available. For a production app, use a trusted backend / Cloud Function to map usernames securely or switch to real email login.

## Open / build
- Extract ZIP and open this folder in Android Studio.
- Use JDK 17 and install Android SDK 35.
- Allow Gradle sync.
- Build -> Build Bundle(s) / APK(s) -> Build APK(s).

## Important setup notes
- The Android package ID is `com.saiful.vipremote`.
- The Firebase Console must have Email/Password sign-in enabled.
- Publish the included Realtime Database rules before testing.
- Username/password authentication uses an internal synthetic email alias because Firebase Auth has no built-in username provider. Password reset/email verification are not provided in this starter.
- Build has not been executed in this environment; open in Android Studio and sync with JDK 17 / SDK 35.

## Security checklist
- Never publish permissive Realtime Database rules.
- Do not put service-account credentials in the APK.
- Enable App Check before public release.
- Add rate limiting / abuse protection through a trusted backend before production.
- Rotate Firebase API key if it was exposed in a public place and restrict it by Android app/package + SHA-1/SHA-256 where applicable.
