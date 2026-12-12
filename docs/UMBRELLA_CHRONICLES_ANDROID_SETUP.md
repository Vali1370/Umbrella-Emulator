# Umbrella Chronicles — Android control setup

## What the current fork already provides

The Android emulation activity forwards physical key events and generic motion events to the existing native ControllerInterface. The input subsystem also exposes device discovery/hotplug and sensor event dispatch. The Android input feature already contains a sensor listener, and the emulation activity already supports the existing touch overlay.

Relevant existing source:
- `Source/Android/app/src/main/java/org/dolphinemu/dolphinemu/activities/EmulationActivity.kt`
- `Source/Android/app/src/main/java/org/dolphinemu/dolphinemu/features/input/model/ControllerInterface.kt`
- `Source/Android/app/src/main/java/org/dolphinemu/dolphinemu/features/input/model/DolphinSensorEventListener.kt`
- `Source/Core/Core/HW/WiimoteEmu/DesiredWiimoteState.h`
- `Source/Core/Core/HW/WiimoteEmu/Camera.h`

This means standard Android gamepads, keyboard-like controllers, mouse-class devices, touchscreen controls, and supported device sensors can use Dolphin's existing input stack. Actual availability depends on the Android device, controller firmware, OS routing, and the selected Dolphin mapping.

## Recommended game configuration

Use a Wii Remote with Nunchuk emulation for the title. Configure the emulated Wii Remote's IR pointer for aiming and expose these logical actions:

| Game action | Touch | Mouse | Gamepad |
|---|---|---|---|
| Aim | Drag on game viewport | Move pointer | Right stick |
| Fire | Large on-screen button | Left click | Right trigger or south face button |
| Reload | Dedicated on-screen button | Right click | West face button |
| Context / secondary | Dedicated button | Middle click or configurable button | East/north face button |
| Nunchuk movement | Optional left virtual stick | Optional WASD/keys | Left stick |
| Pause | Pause overlay / Android Back | Escape | Start/Menu |

These are suggested defaults, not verified in-game bindings. The game's actual button prompts and the Dolphin controller mapping must be checked together.

## Aim behavior requirements

- Use the active game viewport, not the full device screen, as the pointer coordinate space.
- Keep the pointer clamped to the viewport and account for letterboxing, cutouts, and display rotation.
- Mouse and touch should be absolute pointer sources.
- The right stick should act as a relative pointer with configurable speed, acceleration, and dead zone.
- Motion aiming should be optional, calibrated on demand, and have a one-action recenter command.
- When a motion sensor is absent or suspended, preserve touch/gamepad aiming without losing button input.
- Never let a held fire/reload action remain stuck after focus loss, device disconnect, pause, or activity recreation.

## Build and verification gate

Before claiming the profile is ready:
1. Build the Android app for `arm64-v8a` using the repository's documented toolchain.
2. Install on a physical Android device and verify touch-only gameplay.
3. Verify a USB and a Bluetooth gamepad, including disconnect/reconnect while emulating.
4. Verify a mouse and check pointer alignment in landscape and with any letterboxing.
5. Verify gyro calibration, recentering, pause/resume, and sensor-unavailable fallback.
6. Play through a representative section of Umbrella Chronicles and check aim accuracy, firing, reload, context actions, and Nunchuk movement.
7. Check logs for JNI exceptions, input latency, dropped input, and stuck buttons.

## Current implementation status

This document records the intended game preset and acceptance criteria. The JSON next to this document is a logical mapping specification only; it is not yet wired into Dolphin's profile loader. No claim is made that an APK has been built or that the game has passed device testing.
