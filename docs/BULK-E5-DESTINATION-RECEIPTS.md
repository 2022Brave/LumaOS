# Bulk E5 — explicit destination delivery receipts

## Verified baseline
- 4.4.21 candidate, draft PR #99, head 7d57880f; workflows #415 and #416 successful.
- #416: normal Lite/Ultra, keyless Google SDK previews, verify and API 28/30/35 Android runtime successful. Signed release skipped; production OTA unchanged.
- Reviewed nine actual synthetic inbox screenshots from #416 artifact IDs 18398340971 (API 28), 18398365856 (API 30), 18398855037 (API 35). All three themes retain visible Review and Dismiss controls, dock and disconnected state. API 28 wide shows inbox and connection status above dock; portrait shows more companion controls below fold. Retro uses instrument lines, Expressive tonal actions, Glass optical surfaces. Synthetic data does not establish real delivery/Google authorization.

## Implementation
The prior share activity said "Destination queued" immediately after scheduling an RFCOMM write. That is not head-unit receipt. Preserve V1 framing, paired-device trust, existing reconnect and media/OBD functionality. Advertise optional `destinationReceiptsV1` in hello. Only if both peers support it add an opaque canonical UUID `id` to the explicit `destination` frame; receiver returns `destination_receipt` with the same ID and boolean `accepted` after the main-thread inbox offer. Legacy peers send the existing query-only frame and receive no new frame type.

- One outstanding send; only a matching negotiated receipt confirms inbox acceptance. A successful legacy socket write is unconfirmed; timeout (10 seconds), interrupted write or disconnect report uncertainty. No automatic resend.
- Receiver remembers up to 64 accepted/rejected IDs for the service lifetime (including its reconnect attempts), never query text. Replays report the original outcome without replacing a newer inbox entry or reopening a dismissed destination; this is bounded deduplication, not durable exactly-once delivery.
- No new provider, permission, signing, API key, route or Google content storage. All destination state is ephemeral. A receipt is not a Google search, route, arrival or automatic guidance confirmation.
- Share activity follows existing theme/palette/day-night selection, safe drawing/IME insets and scroll. Native actions, delivery text with polite accessibility live region. Retain the draft and request ID in a non-persisted ViewModel across configuration changes. Disable repeated sends while pending; no automatic retries or background routing.

## Validation
New JVM tests exercise pending/write/receipt transition, early receipt/rejection, legacy fallback, unrelated/late IDs, timeout/disconnect and receiver cache behavior; Android test checks the six visible outcomes in all three themes. New CI and post-change visual validation pending.

Physical validation required on the actual Blaupunkt API 28 plus phone: same edition and mixed-version pairing, explicit share, verify inbox only, rotate sender, disconnect while pending, reconnect and retry manually, old-peer fallback, native Google route preview/start with signed authorized SDK, Bluetooth audio and steering controls alongside data link. No road test, Google authorization, actual Bluetooth receipt or OBD integration claim until observed on hardware. No release authorization inferred from CI.
