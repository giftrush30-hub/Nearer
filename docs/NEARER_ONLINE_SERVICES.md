# NeaRer Online Services

## Product boundary

NeaRer is the only product identity presented by the Android app. Online accounts, messaging, notifications, media upload and social features must use a NeaRer-controlled HTTPS service endpoint. The app must never display another product name or send members to another product's website.

## Endpoint configuration

The Android client has no hard-coded production website or download host.

Configure the API endpoint at build time with:

```bash
./gradlew :app:assembleDebug -PnearerApiBaseUrl=https://<your-nearer-api-host>
```

Configure the update-download hostname independently with:

```bash
./gradlew :app:assembleDebug -PnearerUpdateDownloadHost=<your-nearer-download-host>
```

Configure the official invite/release page independently with:

```bash
./gradlew :app:assembleDebug -PnearerReleasesUrl=https://<your-nearer-release-page>
```

All three values are empty by default. With no API endpoint, online account registration, login, chat, social feed, notifications and online media upload fail closed with a clear NeaRer message. Offline identity, nearby discovery, local chat history, and device-to-device sharing remain available.

A required CI brand guard scans Android production sources, tests, and build configuration for legacy product identifiers and former destinations. Keep those references out of shipped Android code.

The update manifest may still describe an app version without an APK URL. A download URL is accepted only when its HTTPS hostname exactly matches the configured NeaRer update host and its SHA-256 digest is valid. Do not weaken host validation or accept arbitrary download hosts.

## API contract

The configured service owns these authenticated routes:

- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/auth/refresh`
- `POST /api/auth/forgot-password`
- `GET /api/auth/me`
- `GET /api/chat/conversations`
- `GET /api/chat/contacts`
- `POST /api/media/upload-ticket`
- `GET /api/notifications`
- `GET /api/social/feed`

Additional routes are declared by the Android online client. The service must authenticate every member request, authorize conversation membership, rate-limit identity and recovery routes, and return only the fields required by NeaRer.

## Media security

- Never ship a Supabase service-role key in the Android application.
- The server issues short-lived upload capabilities after checking account and conversation authorization.
- The upload ticket must return the exact Storage bucket name, storage path, upload URL, temporary token and publishable key.
- The Android app streams voice-note bytes directly to the returned Supabase Storage TUS endpoint; it does not hard-code a bucket or project hostname.
- The server creates short-lived playback URLs only after checking conversation membership.
- Keep media private and enforce object ownership and path authorization.

## Session security

- Access and refresh tokens are stored together using Android Keystore AES-GCM encryption.
- Passwords are never persisted.
- Refresh-token rotation must be serialized and the newest token pair must replace the previous pair atomically.
- A cleared or invalid session must not continue through stale in-memory credentials.
- No online feature may silently upload local chats, contacts, or files.

## Identity and privacy

- A local NeaRer ID is not proof of ownership of an online account.
- Do not upload a member's address book for contact discovery.
- People discovery remains nearby-only; do not add a public global member directory.
- Never put credentials, service-role keys, or private storage capabilities in logs, analytics, or client-visible configuration.

## Release gate

Before enabling online features in a production build:

1. Deploy and security-review the NeaRer API service.
2. Configure the HTTPS API host and update-download host using protected build configuration.
3. Verify authentication, session rotation, authorization, rate limits, and RLS against the connected production database.
4. Verify private media upload and playback with real accounts.
5. Run Android unit tests and device acceptance tests on supported Android versions.
6. Confirm the app, Play listing, update flow, password recovery and all links display only NeaRer branding and NeaRer-controlled destinations.
