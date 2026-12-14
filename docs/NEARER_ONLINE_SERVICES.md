# NeaRer Online Services

## Product identity and existing backend

NeaRer is the only product identity presented to members. The Android app must not display the previous product name, old branding, or an old website link.

**Do not remove or replace the existing online backend just to complete the rebrand.** The Android app continues using the existing authenticated service and its connected Supabase project for online accounts, chats, notifications, social features and media upload. The backend hostname is an internal transport setting; it must never be shown as a member-facing website or invitation link.

The current API base is supplied through the root Gradle property `nearerApiBaseUrl`. Keep it configured for production and do not default it to an empty string. The existing private voice-media bucket is retained through the internal `nearerVoiceBucketName` setting; do not rename or recreate it as part of the app rebrand. If the backend is ever migrated, first deploy and verify the replacement against the same member accounts, chat data, storage and authorization rules; only then change this setting.

## Separate public destinations

Update downloads and member-facing release/invitation links are separate from the API transport host. They may remain unconfigured until a NeaRer-controlled destination is ready. Never expose the internal API hostname as an app download or website link.

Configure these independently when ready:

```bash
./gradlew :app:assembleDebug -PnearerUpdateDownloadHost=<your-nearer-download-host>
./gradlew :app:assembleDebug -PnearerReleasesUrl=https://<your-nearer-release-page>
```

## API contract

The configured existing service owns authenticated registration, login, refresh, password recovery, account, chat, media, notification and social routes. Preserve the existing service contract unless a tested, backward-compatible migration is approved. The service must authenticate every member request, authorize conversation membership, rate-limit identity and recovery routes, and return only the fields required by NeaRer.

## Media security

- Never ship a Supabase service-role key in the Android application.
- The server issues short-lived upload capabilities after checking account and conversation authorization.
- Each upload ticket returns the exact Storage bucket name, storage path, upload URL, temporary token and publishable key.
- The Android app streams voice-note bytes directly to the returned Supabase Storage TUS endpoint; it does not hard-code the project hostname.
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

1. Keep the existing API and Supabase project connected during the rebrand.
2. Verify authentication, session rotation, authorization, rate limits, and RLS against the connected production database.
3. Verify private media upload and playback with real accounts.
4. Run Android unit tests and device acceptance tests on supported Android versions.
5. Confirm the app, Play listing, password recovery and member-facing links display only NeaRer branding.
