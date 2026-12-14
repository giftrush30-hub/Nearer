# NeaRer Rooms — live audio and video architecture research

Updated: 14 December 2026

## Executive recommendation

Use separate systems for room identity, real-time coordination, interactive voice and large-audience broadcasts:

1. **Supabase/Postgres** remains the source of truth for permanent room records, memberships, public directory, messages, events, moderation, entitlements, payment records and audit history.
2. **Supabase Realtime Broadcast/Presence** handles lightweight room events and presence: who is online, join/leave state, text updates, reactions, typing and room activity. It is not the audio/video media transport.
3. **A WebRTC Selective Forwarding Unit (SFU)** handles interactive room audio. LiveKit is the first prototype candidate because a maintained native Android/Kotlin SDK is available; mediasoup is the lower-level alternative when the team is ready to own more of the media/signalling infrastructure.
4. **Official large-audience video broadcasts** use a separate ingest/transcode/CDN path (RTMP or WHIP ingest → adaptive HLS/Low-Latency HLS delivery). A small interactive SFU stage can be used for presenters and Q&A. Ordinary audience members watch and use text reactions; they do not all publish video.
5. A permanent room is not the same thing as a live session. The room record persists. A live session is created when a programme begins and is closed after the broadcast/voice session ends.

No media vendor has been selected or activated. This is an architecture recommendation, not a production deployment approval.

## Why a full-mesh WebRTC room is not the answer

In a full mesh, each participant sends media directly to every other participant. Upload and connection load grow rapidly as people join. That is a poor fit for public rooms where a large number of people may join from mobile networks.

An SFU receives each participant's media and forwards selected streams to other participants. It avoids making every phone upload a separate copy to every other phone. The SFU can selectively forward streams and quality layers, while the app controls what each participant subscribes to.

The mediasoup project describes this SFU model and its WebRTC/RTP support in its official overview: https://mediasoup.org/documentation/overview/

## Provider comparison

### LiveKit — first prototype candidate

Strengths:
- Native Android/Kotlin SDK and documented room lifecycle.
- Server-issued access tokens allow NeaRer to decide which authenticated user may connect to which room.
- Managed cloud and self-hosted deployment paths can be evaluated separately.
- Useful for getting a native Android voice-room proof of concept running without writing a complete SFU/signalling stack.

Risks and work:
- Managed service and egress have recurring costs.
- Self-hosting requires region planning, TURN, load balancing, observability, autoscaling, security updates and on-call operations.
- The team still needs to implement NeaRer-specific room policy, moderation, membership, token issuance and low-data UX.

Official references:
- Android quickstart: https://docs.livekit.io/transport/sdk-platforms/android/
- Android SDK reference: https://docs.livekit.io/reference/client-sdk-android/
- Android SDK repository and Apache-2.0 licence: https://github.com/livekit/client-sdk-android

### mediasoup — flexible alternative

Strengths:
- SFU designed for WebRTC and plain RTP.
- Signalling-agnostic and intentionally low-level, giving the team extensive control.
- Suitable for group conferencing and one-to-many/few-to-many real-time broadcasting.

Risks and work:
- It is a lower-level media layer, not a complete ready-made NeaRer room product.
- NeaRer would own more signalling, orchestration, Android client integration, scaling, monitoring and operational maintenance.
- This is a better option if the engineering team later needs deeper control and has the resources to operate it.

Official references:
- Overview: https://mediasoup.org/documentation/overview/
- Documentation: https://mediasoup.org/documentation/

### Decision

Prototype LiveKit first, but do not add its Android dependency to the production app until:
- a small native proof of concept works on the supported Android range;
- audio-only reconnect and network adaptation are tested on real Nigerian mobile networks;
- concurrency and egress costs are measured;
- the team compares managed service costs with self-hosting;
- token issuance, membership checks and moderation have passed security review.

Keep the provider behind a NeaRer media interface so a later switch does not require redesigning room records, memberships or the UI.

## Why church and brand video needs a separate broadcast path

Interactive WebRTC is excellent for a conversation where participants need low latency. It is not automatically the cheapest or simplest way to deliver the same live video to thousands of passive viewers.

For a church service, convention, brand launch or large public programme:
- the organisation's encoder sends one contribution stream to an ingest service;
- the stream is transcoded into multiple quality levels;
- a CDN delivers HLS or Low-Latency HLS segments to viewers;
- the NeaRer app selects a quality appropriate for the current network;
- audio-only fallback remains available;
- a separate SFU stage can host a small number of presenters or Q&A participants.

Apple's HLS documentation describes adaptive delivery over ordinary web servers/CDNs and switching quality based on network conditions. Low-Latency HLS adds mechanisms for reducing latency while retaining a scalable delivery model:
- https://developer.apple.com/streaming/
- https://developer.apple.com/documentation/HTTP-Live-Streaming/enabling-low-latency-http-live-streaming-hls

This makes HLS a strong candidate for one-to-many official broadcasts. It is not a replacement for the interactive voice SFU.

## What Supabase should and should not do

Supabase Realtime is useful for:
- online presence and who-is-around state;
- join/leave events;
- text messages and lightweight room activity;
- reactions, event updates and notifications;
- reconnect catch-up for recent room messages.

Supabase Realtime is not the transport for continuous microphone or camera media. Audio/video packets should flow through the media infrastructure, not through Postgres changes or Realtime Broadcast.

### NeaRer room channel contract

- Use one private topic per room: `nearer-room:<room-uuid>`. A client must join with a private channel configuration; public topic access must be disabled in the Supabase Realtime project settings before launch.
- Authorize subscription with RLS on `realtime.messages`: only active or muted members of the matching room may receive its Broadcast/Presence events. Only active members may publish approved transient events; banned/left users are denied.
- Keep persistent text messages in `nearer_room_messages` as the source of truth. A database Broadcast trigger should publish a minimal `message_created` payload after the message transaction, never expose private verification/payment metadata, and never accept client-forged persistent-message events.
- Client Broadcast event names should be allowlisted (for example `typing`, `speaker_state`, and lightweight reactions). The database remains authoritative for message content and membership.
- Presence should update only on join/leave and meaningful state changes. Do not send mic-level or animation updates through Presence. Supabase currently documents a per-client limit of five Presence calls per 30 seconds; use Broadcast for transient higher-frequency state and throttle it.
- Reconnect with exponential backoff and re-fetch recent persisted messages after reconnect. Do not assume Broadcast alone is durable. Realtime Replay currently retains Broadcast messages for up to 72 hours with a maximum of 100 replayed messages per join; it is a catch-up aid, not the canonical message store.

Implementation status: feature-branch migrations add private-topic membership RLS policies, a minimal database message Broadcast trigger and atomic room creation. An Android private-channel client is now added to the feature branch: it uses the authenticated member JWT, private topic join, Phoenix heartbeats, bounded reconnect backoff, message de-duplication and foreground-only connection lifecycle. These migrations are not applied to production. The project-level public-channel setting, latest CI and physical-device/network validation remain release gates; do not claim the live service is production-ready until those pass.


Official documentation:
- Realtime overview: https://supabase.com/docs/guides/realtime
- Broadcast and database triggers: https://supabase.com/docs/guides/realtime/broadcast
- Realtime authorization/RLS: https://supabase.com/docs/guides/realtime/authorization
- Presence: https://supabase.com/docs/guides/realtime/presence
- Current Realtime limits and replay limits: https://supabase.com/docs/guides/realtime/limits

Presence should represent slowly changing state (online, listening, speaking, current room), not rapid microphone-level or animation updates. Broadcast is suitable for lightweight events.

## Product behaviour to preserve

### Public voice rooms
- A member can join and speak without host approval or a raised-hand queue.
- The member controls their own microphone and local mute/block settings.
- A room owner or moderator can remove abusive accounts under published safety rules, but does not own the public conversation or gain access to private Chats.
- The UI must not imply that someone is speaking when the microphone is not publishing audio.
- No default recording of open conversations.

### Official church and brand programmes
- Verified organisations can schedule and start authorised live broadcasts.
- Audience members can watch, use live chat and reactions, and join optional moderated Q&A sessions.
- The broadcast operator controls the programme feed; this does not turn ordinary public rooms into host-controlled speaking queues.
- Replays are opt-in, rights-cleared and clearly labelled. Do not record automatically.

### Nigerian data-conscious operation
- Audio-only is the default for ordinary rooms.
- Video never autoplays merely because a user opened Rooms.
- Provide a visible low-data mode, manual video quality, audio-only fallback and a clear data-use indicator.
- Use adaptive media quality, reconnect/backoff and graceful text-only degradation.
- Avoid background downloads and background microphone capture when a user has left a room.
- Test on congested mobile networks and older supported Android devices, not only office Wi-Fi.

## Capacity, cost and launch gates

The main cost drivers are concurrent publishers/listeners, average session duration, audio/video bitrate, TURN relay traffic, CDN egress, transcoding, recording and peak concurrency.

Before any public scale claim:
- load-test increasing audience sizes and multiple simultaneous rooms;
- test audio quality with several simultaneous speakers;
- measure TURN usage and regional routing;
- measure HLS/CDN egress at each quality level;
- set per-organisation broadcast limits until reliability and budget are known;
- build dashboards for active sessions, reconnects, packet loss, jitter, dropped frames, egress and provider spend;
- model cost per active listener-hour and cost per broadcast-hour.

Do not advertise guaranteed millions of live viewers until the selected provider/CDN, operational capacity and costs have been demonstrated in load tests. A promoted room can buy discovery exposure, but paid promotion must not be sold as a guaranteed audience count.

## Delivery phases

1. **Foundation:** permanent room records, public join, text, location browsing, roles, safety reports, official-organisation verification.
2. **Voice prototype:** audio-only SFU proof of concept, server-issued tokens, room membership checks, local mute/block, reconnect, low-data controls.
3. **Public voice launch:** staged concurrency limits, load tests, monitoring, abuse-response operations and cost controls.
4. **Official video pilot:** one verified organisation, ingest, adaptive HLS, audio-only fallback, live chat and optional Q&A.
5. **Scale:** multi-region media, CDN optimisation, organisation analytics, scheduled broadcasts and replay workflows.

No phase should delay or break the existing Home, Chats, Share or Games experience.
