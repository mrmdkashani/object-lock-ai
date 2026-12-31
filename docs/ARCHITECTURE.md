# Architecture — Android Camera Foundation

**Status:** Proposed baseline for implementation  
**Platform:** Kotlin, Jetpack Compose, CameraX; Android-first.

## Layering
- **app:** navigation, dependency composition, permissions and application lifecycle.
- **feature-camera:** preview, capture controls, recording state and camera error presentation.
- **core-camera:** CameraX provider/session binding and lifecycle-safe use-case management.
- **core-analysis:** frame ownership, bounded analysis pipeline, timestamps and backpressure.
- **core-tracking:** session Track IDs, selected-track state, lost/reacquired/uncertain states.
- **feature-engines:** independently controlled engine adapters and their UI status.
- **feature-gallery:** local media index, metadata and deletion.
- **core-storage:** local database, media files and encryption boundary for sensitive templates.
- **core-designsystem:** Persian/English typography, RTL-aware components, colors and accessible controls.

## Camera and analysis pipeline
CameraX owns preview and capture. Analysis receives frames through a bounded, non-blocking path. Frames are closed deterministically; inference must never retain camera buffers indefinitely. Each engine has its own enabled state and resource lifecycle. The coordinator dispatches only to enabled engines and applies backpressure/drop policy rather than allowing an unbounded queue.

Recording and analysis are orthogonal state machines. Starting/stopping recording must not implicitly toggle engines. Engine changes must not rebind or stop recording unless a documented hardware limitation makes that unavoidable; such limitations must be surfaced and tested.

## Engine contract
Each engine adapter exposes:
- stable engine identifier and capability metadata;
- explicit enable, disable, and close lifecycle;
- observable state: unavailable, disabled, initializing, running, degraded, failed;
- frame/result timestamps and typed results;
- resource accounting and deterministic cancellation.

An engine disabled by the user must receive no new frames and release model/session resources where supported. Sports-motion functionality is not registered in the app dependency graph and has no UI toggle.

## Tracking model
Track IDs are scoped to a camera session. Track states include VISIBLE, TEMPORARILY_LOST, REACQUIRED, and UNCERTAIN. Re-identification is probabilistic and must not silently assert continuity when evidence is weak. User selection is independent from recording and from engine toggles.

## Face and plate data boundaries
Face enrollment is explicit, local and consent-based. Store the minimum required template data, protect it at rest, and provide complete deletion. Face matching returns an unknown/uncertain state when occlusion or image quality is inadequate.

Plate OCR operates on user-controlled frames/media. Results include raw OCR candidates, confidence and a manual correction path. Plate text is treated as sensitive data and is not uploaded or broadcast by default.

## Storage
Use app-private storage. Keep media files separate from indexed metadata. Use transactional writes and recoverable cleanup so deleting a record removes its media and associated metadata. Encryption keys must be held using Android Keystore-backed mechanisms; do not hardcode secrets.

## Performance and reliability
- Separate camera and inference executors.
- Bound per-engine work and avoid main-thread inference or disk I/O.
- Observe thermal/memory pressure and degrade analysis quality before compromising capture.
- Instrument frame latency, dropped frames, engine runtime, memory and crash causes without collecting unnecessary personal content.

## Testing seams
Use interfaces around CameraX, clock, frame source, engine adapters, repositories and storage. Unit-test state machines with fakes; add Android instrumentation tests for permissions, lifecycle, capture and persistence. Hardware acceptance requires Galaxy A16 testing.

## Deferred / excluded
Cloud identity services, cross-device watchlists, public-space identity search, live location distribution and operational dispatch are excluded. A future enterprise proposal would require independent threat modelling, legal basis, access governance, auditability and privacy review before any implementation.
