# NeaRer Classic Ludo — multiplayer test plan

## What is implemented

- Nearby private rooms using the existing NeaRer peer connection.
- One host-authoritative game state; guests send turn actions and receive versioned snapshots.
- Two to four human players, game chat, rematch, leave-match handling and reconnect synchronisation.
- Offline solo play against three computer players and same-phone pass-and-play.
- Stable peer-ID checks where the transport provides a peer ID, with a restricted legacy name fallback.

Nearby Connections is designed for offline peer-to-peer communication and explicitly lists local multiplayer gaming as a use case. It still requires both devices to accept a connection and the app to handle connection lifecycle events.

## Automated checks in this change

- Validate two-, three- and four-player network snapshots.
- Reject invalid player counts, duplicate colours, invalid turn indexes, malformed dice counters, blank player names and impossible winner states.
- Treat malformed incoming snapshots as rejected data instead of allowing parsing exceptions to escape the packet handler.
- Existing Ludo rules, peer authorisation and room protocol tests remain in place.

## Physical-device acceptance — required before calling multiplayer fully verified

Use two, then three and four Android phones with NeaRer installed. Keep mobile data off for the first pass. Enable the required nearby radios and permissions on each phone.

1. **Room invite:** Host opens Ludo and invites one nearby player. Guest sees the correct sender and can accept or decline.
2. **Start sync:** Both phones show the same two-player board, player colours and first turn.
3. **Turns:** Roll on the active phone, move a legal token, and confirm the other phone updates once. Try an illegal token tap and confirm no move is applied.
4. **Turn ownership:** Confirm the waiting player cannot roll or move out of turn.
5. **More players:** Before the first roll, host invites a third and fourth phone. Confirm all connected players see the same roster and turn order.
6. **Game chat:** Send short messages from each phone and confirm they appear once in the match.
7. **Disconnect/reconnect:** Briefly disable a radio or leave range, reconnect the same phone, and confirm the host's latest board is restored without rolling back a completed move.
8. **Rematch:** Finish a match, request a rematch from a guest, and confirm all players start from a clean board.
9. **Leave:** Leave from a guest and from the host; confirm the remaining devices receive a clear result and cannot keep sending actions to a closed room.
10. **Device variety:** Repeat on the Tecno test phone and at least one other Android model; include Android 10/12 or later if available.

## Pass criteria

- No app crash or frozen board.
- No duplicate, skipped or out-of-turn move.
- All connected players converge on the same board after each accepted action.
- Reconnection restores the host's latest authoritative state.
- No internet or mobile data is required for the nearby match.
- Any failed invite, send or reconnect produces a clear message and remains recoverable.

## Scope

This batch does not add online matchmaking, public rooms, rankings, betting, voice calls or a new game. It preserves Classic Ludo and its current look and feel. Automated tests do not replace the physical-device acceptance above.
