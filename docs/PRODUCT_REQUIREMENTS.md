# Object Lock AI — Product Requirements

**Status:** Draft baseline  
**Target:** Android-first; Samsung Galaxy A16 as the first physical test device  
**Packaging:** 64-bit Android APK  
**Languages:** Persian (RTL) and English

## Product objective
Build an on-device smart camera that lets a user select and follow visible objects in a live camera preview, record media without interrupting analysis, and review searchable local evidence. Core camera functions must remain useful offline.

## Primary user workflows
1. Open the live camera and grant camera/microphone permissions only when the relevant feature is first used.
2. Tap a visible object/person to select and lock a track.
3. Continue recording while switching the selected track or enabling/disabling independent analysis engines.
4. Review recorded media and associated user-visible metadata in a local gallery.
5. Inspect uncertain recognition results and correct or dismiss them; low confidence must never silently become a definite identity.

## Functional requirements
- CameraX preview with lifecycle-safe binding and explicit permission/error states.
- Photo and video capture; audio recording only with explicit microphone permission and a clear recording indicator.
- Object detection and multi-object tracking with stable session Track IDs where technically supportable.
- Track loss/reacquisition must expose uncertainty. A returning visually similar object must not automatically inherit an identity without sufficient evidence.
- Independent engine switches. Disabling an engine stops its inference workload, not merely its overlay. Switches persist and can change during recording without stopping capture.
- General hand tracking is an optional independent engine. Sports pose, exercise analysis, repetition counting and sports-motion inference are excluded from this app and must not be exposed or executed.
- Face matching is opt-in and restricted to a user-controlled, consent-based local gallery of enrolled identities. Mask occlusion is a quality limitation, not a separate mask-detection feature. Insufficient visible evidence returns “unknown”.
- Vehicle type/color descriptors and Iranian car/motorcycle plate OCR may be developed as separate opt-in engines for user-controlled media. Show OCR alternatives/confidence and require human review; OCR is not proof of vehicle identity.
- Local gallery records media, timestamp, enabled engine results, confidence and user annotations.
- Offline-first operation. No sensitive media, face templates or plate records leave the device without explicit informed consent and a documented purpose.
- User can delete an individual record and permanently clear locally stored profiles/templates and related data.
- Persian RTL and English layouts; accessible touch targets; portrait and landscape support.

## Non-functional requirements
- 64-bit build; measured performance and thermal behavior on Galaxy A16 before release claims.
- Graceful degradation on low memory, low light, camera interruption and thermal throttling.
- Engine isolation, bounded queues and backpressure so analysis cannot block preview or recording.
- No fabricated confidence values; confidence must be calibrated or clearly labelled as model output.
- Dependency and model licenses recorded before distribution.

## Safety, privacy, and scope boundaries
- No covert recording; provide persistent, visible capture state.
- No generalized public-space face identification, covert person tracking, or non-consensual identity database.
- No police/watchlist ingestion, cross-device person/vehicle surveillance, live location sharing, patrol routing or pursuit coordination in this product baseline.
- Any future regulated organizational integration requires separate legal, privacy, security and governance review; it is not part of the MVP.
- Plate OCR is an assistive transcription feature, not an enforcement decision. Human verification is mandatory.

## MVP acceptance criteria
- Camera preview opens, closes and recovers across lifecycle changes without crash.
- Photo/video recording works on the target device while preview analysis remains responsive.
- Each exposed engine can be independently enabled/disabled; disabled engines perform no inference.
- Track selection is not disabled by recording state.
- Gallery entries survive app restart and can be deleted.
- Unit/instrumentation tests cover engine state, lifecycle, permissions, persistence and uncertainty handling.
- A release APK is not declared verified until a real Galaxy A16 install and device test is recorded.
