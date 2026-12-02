# Steam Back

Steam Back is an independent Android 13+ accessibility helper for the Steam Mobile app. The app is licensed under the [MIT License](LICENSE).

The bundled Gradle Wrapper scripts and JAR are distributed under [Apache 2.0](gradle/wrapper/LICENSE).

## Try it

1. Install the APK and open **Steam Back**.
2. Tap **Open Accessibility settings**, select **Steam Back** in the list of installed services, and turn it on.
3. Open Steam and press Android Back on a page with a working in-app Back arrow. Use Home or Recent apps to leave Steam.

If Android shows **Restricted setting**, tap **Open Steam Back app info** on the setup screen. You can also go to **Settings → Apps → Steam Back**, using **See all apps** if needed. In App info, tap **More options (⋮) → Allow restricted settings** and follow Android’s prompts. Then return to **Open Accessibility settings** to turn on Steam Back. [Android Help](https://support.google.com/android/answer/12623953)

## Behavior and limits

- The helper identifies Steam by its Android package and requires it to be the foreground app in a near-fullscreen window. It takes no action on controls belonging to any other app.
- On each press, it looks for one visible Back control in Steam’s top-left native header using an accessibility label or Back-specific resource ID.
- On Android 14 or newer, if the accessibility check finds no usable control, it also checks Steam’s window for the light, left-pointing chevron in its dark Store or profile header. It taps the detected point only if the chevron is unique and the same window is still in front. The image stays in memory and is discarded after the check.
- Missing, ambiguous, or unrecognized controls result in no navigation. The setup screen displays the result of the last check without interrupting Steam.
- Android Back interception is experimental. It uses a touch-through accessibility window that takes input focus while Steam is in front. The helper suspends that window for recognized text input, soft keyboards and focused Android system panels. Home and Recent apps are the ways to leave Steam while Back is being intercepted.
- The helper runs locally as an independent Android app.

## Build

Use Android Studio, or install JDK 17 and Android SDK Platform 35 and run `./gradlew assembleDebug`. The APK will be under `app/build/outputs/apk/debug/`.

GitHub Actions runs the detector checks and builds an unsigned release APK on pushes to `main` and on pull requests.

The checks in `tests` exercise the Back selector and the chevron detector without an Android device. From the project directory, run them with a JDK:

```sh
mkdir -p /tmp/steam-back-tests
javac -d /tmp/steam-back-tests \
  app/src/main/java/org/steamback/helper/BackControlRules.java \
  app/src/main/java/org/steamback/helper/BackChevron.java \
  tests/BackControlRulesTest.java tests/BackChevronTest.java
java -cp /tmp/steam-back-tests org.steamback.helper.BackControlRulesTest
java -cp /tmp/steam-back-tests org.steamback.helper.BackChevronTest
```

## Releases

Run `./gradlew :app:assembleRelease` with the same JDK and SDK versions as CI and sign the resulting APK with the existing release key. The signing key stays outside the repository.

Upload the signed APK as a Git blob and add a `Release-APK: <blob-sha> <apk-sha256>` line to the release commit message on `main`. The release job verifies the signed APK against the CI build and publishes it with a tag that matches the app version.
