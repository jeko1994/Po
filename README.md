# JEKO — Android screen companion

Native Android source project for the surprise overlay concept.

## Behaviour in this starter build
- The app's main screen does not reveal the character.
- **Start** requests Android's "Display over other apps" permission and starts an animated foreground service.
- The supplied character WEBP is displayed as a floating overlay above ordinary apps.
- The character walks across the display with very small, discreet fading paw-like footprints, pauses briefly near the far edge, makes a small friendly body-sway gesture, then exits fully.
- After the selected interval, the character peeks from that edge, then hides.
- After another interval, it peeks from the opposite edge, then hides.
- After another interval, it walks back across the display and repeats.
- The interval is adjustable from 10 to 300 seconds (default 30 seconds); **Stop** ends the service.

## Original artwork (required runtime asset)
The character image is intentionally kept as a binary image rather than converted to text. Add the exact original transparent image, without editing it, at:

`app/src/main/assets/jeko_original.webp`

A placeholder note is present in that folder. The overlay service reads this exact asset filename at runtime.

## Build
Open the repository in Android Studio with JDK 17 and Android SDK Platform 35. Allow Gradle sync, then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

GitHub Actions also runs `gradle :app:assembleDebug` on pushes and pull requests to `main`, then uploads `app-debug.apk` as the `JEKO-debug-apk` workflow artifact. The APK workflow verifies that the source compiles; the character asset still needs to be added for the overlay to display the supplied character.

## Animation and Android limitations
The uploaded artwork is one flattened image. This starter moves and gently bobs the complete cutout and uses a crop of that same image for edge peeking. It does not independently articulate the legs or wave a separately rigged hand; true lifelike limb animation requires layered artwork or a sprite sheet.

Android may restrict overlays above secure/system screens (for example some banking screens and permission dialogs). Battery optimisation and manufacturer background limits can also affect long-running foreground services.
