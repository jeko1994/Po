# JEKO — Android screen companion

Native Android source project for the surprise overlay character.

## Behaviour
- The home screen shows controls only; the character is hidden.
- Start requests Android's Display over other apps permission and starts a foreground service.
- The supplied transparent Po/Jeko artwork is displayed as an overlay.
- The character walks across the screen, pauses near the far edge for a friendly gesture, and exits.
- After the chosen interval it peeks from the exit edge, hides, then peeks from the opposite edge after another interval.
- After another interval it walks back across the display and repeats.
- Adjustable interval: 10–300 seconds, default 30 seconds. Stop ends the service.

## Build
Open in Android Studio with JDK 17 and Android SDK Platform 35. Gradle sync, then Build > Build Bundle(s) / APK(s) > Build APK(s). A GitHub Actions workflow builds a debug APK on each push and uploads it as an artifact.

## Animation limitation
The uploaded character is one flattened image. This version animates the whole cutout and uses a crop of that same image for peeking; independently articulated legs and a separately rigged waving hand require layered artwork or a sprite sheet.

Android may restrict overlays on secure/system screens and background services under battery optimisation.