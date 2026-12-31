# Implementation and Verification Plan

## Stage 0 — Repository and build baseline
- [ ] Confirm repository structure, default branch and CI constraints.
- [ ] Create Android Gradle project with Kotlin, Compose and version catalog.
- [ ] Pin stable dependency versions and document minimum/target SDK decisions.
- [ ] Add formatting, static analysis and CI build workflow.
- [ ] Record license inventory for every code/model dependency.

**Gate:** clean debug build from a fresh checkout.

## Stage 1 — Camera foundation
- [ ] Permission flow for camera and microphone (microphone only when audio capture is requested).
- [ ] CameraX preview with lifecycle-safe start/stop/recovery.
- [ ] Photo and video capture with clear recording indicator.
- [ ] Camera interruption, permission denial and rotation handling.

**Tests:** permission state tests; lifecycle tests; capture instrumentation tests.

## Stage 2 — Analysis and engine controls
- [ ] Bounded frame-analysis abstraction and deterministic frame closing.
- [ ] Engine registry and independent persistent settings.
- [ ] Verify disabled engine receives no frames and releases resources.
- [ ] General hand-tracking adapter behind its own switch.
- [ ] Ensure sports-motion engine is absent from runtime registration and UI.

**Tests:** write failing tests first for state transitions and disabled-engine frame counts; implement to pass; refactor; benchmark.

## Stage 3 — Object selection and tracking
- [ ] Object detector adapter and multi-object tracker interface.
- [ ] Touch-to-track selection independent of recording state.
- [ ] Lost/reacquired/uncertain states and conservative identity continuity.
- [ ] Overlay and track metadata.

**Tests:** synthetic sequences for crossing, occlusion, exit/re-entry and similar-object ambiguity.

## Stage 4 — Local gallery and privacy
- [ ] Local media index and metadata schema.
- [ ] Playback, filtering and deletion.
- [ ] App-private storage and Keystore-backed protection for sensitive records.
- [ ] Export only through an explicit user action.

**Tests:** restart persistence, deletion completeness and storage failure recovery.

## Stage 5 — Optional recognition engines
- [ ] Consent-based local face enrollment and matching, with unknown fallback.
- [ ] Vehicle type/color descriptors.
- [ ] Iranian car plate OCR and motorcycle plate OCR as separate switches/profiles.
- [ ] OCR candidate list, confidence, manual correction and audit of user edits.

**Tests:** representative licensed datasets, low-light/blur/angle/occlusion tests, false-match analysis and on-device performance.

## Stage 6 — Device verification and release
- [ ] Build 64-bit APK.
- [ ] Install and test on physical Samsung Galaxy A16.
- [ ] Measure sustained frame rate, thermal behavior, battery and memory.
- [ ] Verify offline behavior and absence of unauthorized network transfers.
- [ ] Publish known limitations and reproducible build instructions.

## Definition of done
A task is complete only when acceptance criteria, automated tests and relevant device checks pass, code is reviewed, and evidence (CI run, test output or device record) is linked. A successful file upload or commit is not a successful build.
