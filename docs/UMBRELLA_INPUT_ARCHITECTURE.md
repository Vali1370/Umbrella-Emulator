# Umbrella Emulator: Universal Input Layer

This document records the first project-specific implementation plan for the Android fork.

## Repository baseline

- Upstream-derived repository: `Vali1370/Umbrella-Emulator`
- Android Gradle module: `Source/Android/app`
- Android application ID currently inherited from Dolphin: `org.dolphinemu.dolphinemu`
- Android module uses Kotlin, Jetpack Compose, and CMake for the native core.
- The Android build currently targets Android API 24+ and officially configures `arm64-v8a` and `x86_64`.

Do not change the package ID, branding, native input APIs, or build configuration until the corresponding application entry points and native interfaces have been inspected.

## Product goal

Provide configurable controls for light-gun-style Wii games, especially Resident Evil: The Umbrella Chronicles, without requiring a physical Wii Remote.

## Input architecture

All input sources should feed a single logical Wii Remote representation rather than implementing game-specific aim logic independently.

1. **Touch input** — screen-space pointer, configurable fire/reload/action buttons, dead zones, and per-game layouts.
2. **Mouse input** — pointer position and mouse buttons, with optional pointer capture.
3. **Gamepad input** — configurable axes and buttons, including trigger-to-fire mapping.
4. **Motion input** — gyroscope/accelerometer-assisted pointer movement, calibration, recentering, sensitivity, smoothing, and drift correction.
5. **Input profile** — versioned per-game configuration for mappings, sensitivity, inversion, layout, and calibration.
6. **Wii Remote adapter** — translates the unified logical state into Dolphin's existing emulated Wii Remote input path.

## Important implementation constraint

Dolphin already contains emulated Wii Remote and platform input implementations. The preferred approach is to integrate with those existing paths. Do not create a parallel Wii Remote protocol implementation or guess JNI method names. Before wiring the adapter, trace the current Android input flow from the Kotlin UI/activity layer through JNI to the native emulated-controller code and use the exact APIs present in this revision.

## Suggested delivery sequence

- [ ] Trace Android activity/view/Compose entry points and current controller configuration flow.
- [ ] Trace native emulated Wii Remote input APIs and Android JNI boundary.
- [ ] Add a platform-neutral Kotlin input state and source router with unit tests.
- [ ] Add touch and mouse sources, then gamepad mappings.
- [ ] Add motion sensor source with calibration and recentering.
- [ ] Connect the router to the existing emulated Wii Remote API.
- [ ] Add an in-app profile editor and per-game profile persistence.
- [ ] Test with Umbrella Chronicles and other emulated Wii Remote titles.

## Licensing and distribution

This project is derived from Dolphin. Preserve upstream copyright and license notices, comply with the repository's GPL-2.0-or-later licensing terms, and publish corresponding source for distributed derivative builds as required by the license.
