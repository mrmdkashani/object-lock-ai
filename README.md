# Object Lock AI

Android-first smart camera foundation. The current branch contains a CameraX preview and local media capture foundation, an isolated analysis-engine switchboard, and an automated Android verification workflow.

## Current implementation
- Kotlin + Jetpack Compose application shell.
- CameraX lifecycle-bound live preview, photo capture, and video recording.
- Photo/video files are saved in app-private storage; microphone permission is requested only when recording video.
- Video can be recorded silently if microphone permission is declined.
- Independent analysis switchboard foundation for object and hand analysis.
- Unit tests for engine isolation.
- GitHub Actions workflow for unit tests and debug APK assembly.

## Build
Requirements: JDK 17 and Gradle 8.9.

```bash
gradle testDebugUnitTest
gradle assembleDebug
```

The debug APK, if the build succeeds, is produced at:
`app/build/outputs/apk/debug/app-debug.apk`

## Target device
Samsung Galaxy A16, 64-bit Android. A physical-device installation and camera validation are still required before the build can be considered device-verified.

## Scope and privacy
The initial foundation is offline-first. It does not implement face identification, watchlist matching, plate alert distribution, cross-device surveillance, or live location sharing. Any future sensitive recognition feature requires separate privacy, consent, security, and legal review.

## Development status
See [product requirements](docs/PRODUCT_REQUIREMENTS.md), [architecture](docs/ARCHITECTURE.md), and [implementation plan](docs/IMPLEMENTATION_PLAN.md). A successful source commit is not proof of a successful build; CI and device-test evidence are tracked separately.
