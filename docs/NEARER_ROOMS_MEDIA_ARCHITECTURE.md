# NeaRer Rooms — media architecture research

Research date: 14 December 2026  
Scope: Android/Kotlin open-audio communities, verified-organisation video broadcasts, Nigerian low-data use, and a staged cost model.

## Executive recommendation

Use separate media paths for two different workloads:

1. **Public community audio:** a WebRTC SFU, with audio-only publishing by default. LiveKit is the leading prototype candidate because it has a native Android/Kotlin SDK and can be cloud-hosted or self-hosted.
2. **Official church/brand broadcasts:** ingest an organisation's live stream through RTMP/WHIP, then distribute a viewer-friendly HLS stream through a CDN. Use a separate small WebRTC interaction stage for moderated programme Q&A. Do not send every passive viewer a full mesh/WebRTC stream.

The room record, chat, membership and schedule remain in Supabase. Supabase Realtime is not the media transport.

## Evidence reviewed

### LiveKit

- Native Android SDK supports realtime audio, video and data; current Android reference surfaced version 2.32.0: https://docs.livekit.io/reference/client-sdk-android/
- Android setup documentation: https://docs.livekit.io/transport/sdk-platforms/android/
- LiveKit is an open-source WebRTC SFU; it forwards encoded media rather than decoding/transcoding every participant stream: https://docs.livekit.io/intro/about/ and https://docs.livekit.io/reference/internals/livekit-sfu/
- LiveKit Egress can export a room to MP4, HLS segments or RTMP destinations: https://docs.livekit.io/transport/media/ingress-egress/egress/
- LiveKit Ingress accepts RTMP/RTMPS and WHIP sources and publishes the incoming stream into a LiveKit room: https://docs.livekit.io/transport/media/ingress-egress/ingress/
- Self-hosted deployments require domain/TLS and network configuration for WebRTC and TURN; production setup uses UDP/TCP media ports and recommends compute/bandwidth capacity: https://docs.livekit.io/transport/self-hosting/deployment/
- Self-hosted distributed deployments use Redis. A room remains hosted on one node; the official self-hosting comparison currently describes a single-home SFU model and an approximate per-room ceiling, which must not be treated as a NeaRer capacity promise: https://docs.livekit.io/transport/self-hosting/ and https://docs.livekit.io/transport/self-hosting/distributed/

### Cost evidence

LiveKit's current public pricing page lists a free Build tier with 5,000 WebRTC participant minutes, 100 concurrent connections and 50 GB downstream transfer; the Ship tier starts at $50/month and lists 150,000 participant minutes, 1,000 concurrent connections and 250 GB downstream transfer, with usage-based overages. The Scale tier starts at $500/month. These are provider prices, can change, and exclude NeaRer's own engineering, storage, support and tax costs: https://livekit.com/pricing

For self-hosting, the software license cost is not the total cost. NeaRer would still pay for compute, public IPs, bandwidth, TURN traffic, load balancing, monitoring, backups, security patching and on-call operations. Ingress and Egress are separate services in self-hosted deployments. LiveKit's ingress documentation recommends at least 4 CPUs and 4 GB RAM per ingress worker for its workloads; composite egress can also require multiple CPUs: https://docs.livekit.io/transport/self-hosting/ingress/ and https://docs.livekit.io/transport/self-hosting/egress/

### Alternative: mediasoup

mediasoup is an open-source, signaling-agnostic SFU. Its design is flexible and efficient, but it is a lower-level Node.js/C++ media layer; NeaRer would own more of the signalling, room lifecycle, scaling, operations and client integration: https://mediasoup.org/documentation/overview/ and https://mediasoup.org/documentation/v3/scalability/

## Product architecture

### A. Ordinary public rooms

- Audio-only by default; no video tiles in ordinary rooms.
- All active room members can publish audio immediately after joining; no host speaking-approval queue.
- Personal mute, per-speaker volume, block, report and leave controls.
- Opus audio, adaptive bitrate, noise/echo handling and reconnect.
- Low-data mode, clear data-use estimate, and no background media when the user leaves.
- Supabase stores room metadata, membership, text chat and reports; the SFU carries live media.
- Do not automatically record conversations.

### B. Official church and brand broadcasts

- Verified organisation administrators schedule the broadcast.
- The broadcaster can use a phone camera or a professional RTMP/WHIP source.
- Broadcast video/audio is distributed to viewers through HLS/CDN where scale and data efficiency matter.
- The room's text chat, reactions and programme information remain on NeaRer.
- A small interactive Q&A stage can use WebRTC; the main broadcast remains separate.
- Replays are opt-in, rights-cleared and visibly disclosed. Never record by default.
- Video quality adapts to connection; viewers can switch to audio-only.

## Rollout gates

1. **No provider dependency in the first schema/API foundation.** This is already reflected by the current function returning `LIVE_MEDIA_PROVIDER_NOT_CONFIGURED`.
2. Prototype a single audio room on a controlled test environment with a small cohort and Android 7/8+ compatibility checks.
3. Measure real participant minutes, upstream/downstream bitrate, reconnect success, CPU, packet loss and TURN relay share on Nigerian mobile networks.
4. Compare LiveKit Cloud pilot costs against a self-hosted node with real bandwidth bills. Do not choose based only on software being open source.
5. Load-test before increasing room size or concurrent-room promises.
6. Add official video broadcast only after a separate HLS/CDN cost and rights review.

## Current decision

**LiveKit is the recommended prototype candidate, not an approved production commitment.** It is the strongest fit for a fast native Android proof of concept, while the HLS/CDN broadcast path must be costed separately. No LiveKit SDK, media server, cloud plan or recurring spend has been activated. The user must approve any paid media infrastructure before it is enabled.
