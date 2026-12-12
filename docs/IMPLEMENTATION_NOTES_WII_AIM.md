# Implementation notes: Wii Remote aiming and Android integration

## Confirmed upstream implementation

The current Dolphin revision already has the correct abstraction for light-gun aiming:

- `WiimoteEmu::Wiimote` creates a `ControllerEmu::Cursor` group named `IR` (UI label: Point).
- The Cursor group exposes four directional inputs plus Hide, Recenter, and Relative Input Hold.
- Absolute mode maps directional input directly to pointer position.
- Relative mode accumulates directional input over time and clamps the pointer to the valid range.
- The Wiimote also exposes an `IMUCursor` group for motion-based pointing and an IR passthrough group.
- The emulated Wiimote supports a Nunchuk attachment.
- Android already forwards physical key events, generic motion events, and supported sensor axes through `ControllerInterface` to native code.
- Android's `EmulatedController` JNI wrapper exposes `getWiimote`, `getWiimoteAttachment`, `loadProfile`, and `saveProfile`.

Relevant source files:
- `Source/Core/Core/HW/WiimoteEmu/WiimoteEmu.cpp`
- `Source/Core/Core/HW/WiimoteEmu/WiimoteEmu.h`
- `Source/Core/InputCommon/ControllerEmu/ControlGroup/Cursor.cpp`
- `Source/Core/InputCommon/ControllerEmu/ControlGroup/IMUCursor.h`
- `Source/Android/jni/Input/EmulatedController.cpp`
- `Source/Android/app/src/main/java/org/dolphinemu/dolphinemu/features/input/model/ControllerInterface.kt`
- `Source/Android/app/src/main/java/org/dolphinemu/dolphinemu/features/input/model/controlleremu/EmulatedController.kt`

## Correct integration strategy

Do not invent a separate camera protocol or try to inject fake camera points from Kotlin. The supported route is to configure the emulated Wii Remote's existing IR Cursor controls and let Dolphin produce its own emulated camera data.

For a first reliable implementation:
1. Use Wii Remote 1 with Nunchuk selected as the extension.
2. Map touch/mouse absolute position to the IR Cursor's X/Y directions.
3. Map right-stick motion to the IR Cursor in relative mode, with an adjustable speed and dead zone.
4. Keep fire/reload/action mappings in the existing Wii Remote Buttons group.
5. Map left-stick movement to the Nunchuk stick group.
6. Offer IMU pointing as an optional input mapping; retain touch and gamepad aiming as fallbacks.
7. Save/load mappings through the existing EmulatedController profile methods, using Dolphin's INI profile format. Do not treat the JSON design profile as an importable Dolphin profile.

## Important implementation detail

The native Cursor implementation already provides relative pointer accumulation, recentering, clamping, and a relative-input-hold control. The new Kotlin `UmbrellaAimMapper` is a platform-neutral math helper for a future UI bridge; it is not currently connected to JNI and should not be treated as the active aiming path until that bridge is implemented.

## Acceptance checks

- Confirm the exact game control prompts against the player's copy of the title; do not assume button names without testing.
- Verify touch aim at all four corners and center of the actual rendered viewport.
- Verify right-stick relative aim, recenter, and configurable sensitivity.
- Verify Nunchuk attachment and movement.
- Verify fire/reload buttons do not remain held after focus loss, pause, or controller disconnect.
- Verify gyro pointing is optional and gracefully falls back when sensors are unavailable.
- Test on a physical Android device and record build/test results before marking the preset as ready.
