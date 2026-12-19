# Touch Line (Android)

Standalone Android project stored in this repository under `TouchLine/`.

## Intended interaction
- Start the overlay from the app.
- First touch establishes the fixed anchor.
- A second touch establishes the movable endpoint; moving that finger moves only the endpoint.
- Releasing the finger leaves the line at its last position.
- Double-tap clears the line.
- The app contains a thickness slider.

## Permissions and platform constraints
The app needs Android's Display over other apps permission and an Accessibility Service. The overlay is deliberately non-touchable so it does not consume taps intended for the app underneath. Touch capture uses the Android 14+ AccessibilityService motion-event API. Android may require Touch exploration to be enabled for raw motion events to be delivered; this can change normal accessibility touch behavior and varies by device/vendor. If the device does not deliver raw motion events, the app cannot reliably observe arbitrary global multi-touch without intercepting the underlying app's touches. This is a platform restriction, not a missing setting.

Minimum Android version: Android 14 (API 34). The initial code is a prototype and must be validated on the target phone before treating the APK as complete.
