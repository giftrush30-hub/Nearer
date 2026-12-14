# NeaRer member account access

NeaRer members must be able to create an online account and return to sign in whenever they need to.

## Registration
- Use the existing authenticated online service registration route: `POST /api/auth/register`.
- Preserve the existing member fields and validation: full name, username, email, optional phone, country, password, terms acceptance and age confirmation.
- Respect the existing email-verification response. Do not report a member as logged in until a usable login session is returned.
- If registration does not require email verification, sign in through the existing login route and save the returned session.

## Sign-in
- Use `POST /api/auth/login` with the member's email address or username and password.
- The established service contract returns a member and may return an access token; it does not promise a refresh token. A missing refresh token must never cause a valid login to be rejected.
- Accept the established `token` field and the compatible `accessToken` spelling. A usable access token and member ID are required.
- Never store a member's password.

## Returning sessions
- Store access and optional refresh tokens encrypted with Android Keystore AES-GCM.
- Restore the saved session when the member returns to the app.
- If internet is unavailable, keep the saved account session; do not treat temporary connectivity loss as a logout.
- When the existing service supplies a refresh token, persist rotations atomically. Do not assume a refresh token or refresh route exists unless the service contract confirms it.
- If a saved access token has expired and cannot be refreshed, show Log in and allow the member to sign in again with their credentials.

## Sign-out
- Log out locally even when offline, clearing the encrypted local session.
- When online and a token exists, call the existing `POST /api/auth/logout` endpoint before clearing local state.
- Never block a member from using Log in again after logging out.

## Backend boundary
- Keep the configured existing online API and connected Supabase project. Do not create a second member database or put a Supabase service-role key in the Android app.
- The API host is an internal transport setting only; it must not be shown as a NeaRer website, download link or invitation URL.
