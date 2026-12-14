# NeaRer Rooms — implementation status

Updated: 14 December 2026

## Current workstream

- Branch: `feature/nearer-rooms-foundation-2026-12-14`
- Pull request: https://github.com/giftrush30-hub/Nearer/pull/775
- Latest app commit: `cb63566d82b12eaadac6f6961b1f2dd8c7330f17`
- Main remains unchanged.

## Delivered in this workstream

- Full Rooms product and architecture blueprint.
- Pure Kotlin room policy/domain model and JVM tests.
- 24 additive Supabase Rooms tables with RLS and read-only client access.
- Private separation for organisation legal identity, campaign spend, live-provider references and verification review notes.
- Initial Lagos location seed: Nigeria, Lagos, all 20 LGAs and Ikotun under Alimosho.
- Room product/entitlement catalogue (all products inactive pending pricing approval).
- Membership-count trigger.
- Idempotent server-only payment completion RPC.
- Authenticated `nearer-rooms` Edge Function.
- Existing Paystack webhook extended to process Rooms references without changing the existing GiftRush subscription branch.
- Android Home entry, premium Rooms discovery screen, authenticated function client, directory/Places/organisation/live/events/opportunities/My Rooms reads, join, text messaging and cross-links to Chats/Share/Games.

## Deliberately not enabled yet

- No live voice/video media provider; LiveKit is still under cost/latency evaluation.
- No room creator/official registration/promotion/Stars product is active; prices remain zero and inactive.
- No public official church/brand identity until documents are submitted, reviewed and payment verified.
- No creator cash withdrawal.
- No APK/AAB build and no merge to main.

## Quality gates still in progress

- GitHub JVM/manifest tests and repository checks.
- Fix any compile/test issues before merging.
- Add complete location datasets, document upload UI and review console.
- Complete media SFU architecture and physical-device low-data tests.
- Add payment and webhook replay tests.
