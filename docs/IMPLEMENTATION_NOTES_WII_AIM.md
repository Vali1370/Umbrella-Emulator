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

## Android input paths verified in this fork

The Android side already has two separate, working-by-design input routes in source:

- **Touch IR pointer:** `overlay/InputOverlay.kt` creates an `InputOverlayPointer` only while a Wii title is running and a valid emulation surface is known. It forwards the pointer's normalized X/Y values through `InputOverrider.setControlState` to `WIIMOTE_IR_X` and `WIIMOTE_IR_Y`. The pointer accounts for the emulated game's aspect ratio and letterbox/pillarbox bars. Its modes are disabled, follow, and drag.
- **Motion sensors:** `features/input/model/DolphinSensorEventListener.kt` registers the Android gyroscope and rotation-vector sensors, rotates device-coordinate axes for screen orientation, and forwards sensor values through `ControllerInterface.dispatchSensorEvent` to native input. This is Dolphin's generic sensor-input path; it is not yet a custom Umbrella-only camera mapper. The Android Wii Remote defaults already bind the Android gyroscope axes to the native IMU gyroscope group, but the IMU cursor group itself defaults to disabled on Android so that touch pointing remains usable. `UmbrellaWiimoteSetup.configureMotionAimingAndSave(...)` now provides an opt-in way to enable or disable that native motion cursor and persist the choice in the regular Dolphin INI profile; it is not enabled automatically.
- **Physical gamepads/mice:** `EmulationActivity.dispatchGenericMotionEvent` forwards generic motion events to `ControllerInterface.dispatchGenericMotionEvent` when the menu is closed. Their actual behavior depends on Dolphin's native device mappings; this does not establish an absolute mouse-to-IR bridge by itself.
  
  Android's native input backend enumerates each `InputDevice` motion range and creates positive/negative axis controls. Generic motion events update matching controls by source and axis. The backend distinguishes `AINPUT_SOURCE_MOUSE` (shown with the `Cursor` axis prefix) from `AINPUT_SOURCE_MOUSE_RELATIVE` (shown with the `Mouse` prefix). The existing advanced mapping dialog can therefore bind a supported relative-mouse X/Y axis to the four Wii Cursor directions, just as it can bind a gamepad stick. Use the relative-mouse device/axes when Android exposes them; ordinary absolute cursor X/Y values are not automatically transformed into relative deltas and should not be assumed to behave correctly with relative Cursor mode.

### Relative mouse aiming

The Wii Remote profile dialog's binding action is labeled "Bind Stick / Relative Mouse". It reuses Dolphin's standard advanced mapping dialog, so users choose the actual device and axis expressions; the application does not hardcode axis IDs that vary between Android devices. For a relative mouse, bind positive/negative X and Y directions to the Cursor group's right/left and up/down controls. Verify in practice that Android exposes a relative-mouse source and that its axes update while moving the mouse. If only absolute `Cursor X/Y` axes are exposed, do not claim relative mouse aiming until a separate absolute-position-to-IR path has been implemented and tested.

- **Right stick:** the Umbrella setup UI maps the selected four directional expressions onto the existing Wii Remote Cursor controls. With Cursor relative input enabled, Dolphin performs pointer accumulation natively.

### Integration decision

Do not wire `UmbrellaAimMapper` into the current touch or sensor path as a second source of IR state. The touch pointer already writes the native IR controls, and the sensor listener already feeds Dolphin's sensor devices. A parallel mapper would risk competing writes and mismatched coordinate conventions.

The next implementation step for motion aiming is to expose and validate a Dolphin input profile mapping from the Android gyro/rotation-vector device to the Wii Remote's existing `IMUCursor`/motion-pointing controls. Keep touch IR and right-stick Cursor as independent fallbacks. Only add a custom mapper if testing proves the native motion-pointing route cannot provide the required behavior.

## Correct integration strategy

Do not invent a separate camera protocol or try to inject fake camera points from Kotlin. The supported route is to configure the emulated Wii Remote's existing IR Cursor controls and let Dolphin produce its own emulated camera data.

For a first reliable implementation:
1. Use Wii Remote 1 with Nunchuk selected as the extension.
2. Keep Android's existing touch IR pointer for touchscreen aiming; validate mouse separately before claiming absolute mouse-to-IR support.
3. Map right-stick motion to the IR Cursor in relative mode, with an adjustable speed and dead zone.
4. Keep fire/reload/action mappings in the existing Wii Remote Buttons group.
5. Map left-stick movement to the Nunchuk stick group.
6. Offer the existing Android sensor devices as optional mappings to Dolphin's IMU pointing controls; retain touch and right-stick aiming as fallbacks.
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
