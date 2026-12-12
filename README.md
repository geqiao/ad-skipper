# Ad Skipper

An Android app for personal use that taps the skip button in YouTube ads as soon as YouTube shows it.
It runs as an accessibility service and only listens to the YouTube app. It has no internet
permission, so it can't send anything it sees.

It doesn't skip earlier than YouTube allows. Ads that can't be skipped still play to the end.

## Build

You need a JDK 17 or newer and the Android SDK. On this machine both live in `~/Android`, and
`local.properties` (not committed) points Gradle at the SDK:

```properties
sdk.dir=/home/<you>/Android/Sdk
```

Then build:

```sh
JAVA_HOME=~/Android/jdk-21 ./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/app-debug.apk`.

## Install on the phone

`adb` is in `~/Android/Sdk/platform-tools`, which is not on the `PATH`. Add it in the shell you
use for the `adb` commands in this README:

```sh
export PATH="$PATH:$HOME/Android/Sdk/platform-tools"
```

Either way works:

- **USB:** turn on USB debugging on the phone (Settings → About phone → tap "Build number" seven
  times, then Developer options → USB debugging), plug it in and run
  `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
- **File:** copy the APK to the phone and open it there. Android asks you to allow installs from
  the app you opened it with.

Then open Ad Skipper and tap "Open accessibility settings", choose Ad Skipper and turn it on.
Android warns that the app can see and control the screen; that is how it finds and taps the
button.

If you installed it from a file, the switch may be greyed out. Open Settings → Apps → Ad Skipper,
tap ⋮, choose "Allow restricted settings" and try again.

## When skipping stops working

YouTube renames its buttons now and then. Look up the current skip button while an ad is playing
and the button is visible:

```sh
adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml
grep -o '<node[^>]*>' ui.xml | grep -i -E 'skip|überspringen|跳过|略過'
```

If the dump fails with "could not get idle state", the playing video keeps the screen busy. Pause
the ad (the skip button stays on screen) and run it again.

Each node shows a `resource-id`, a `text` and a `content-desc`. Add the button's `resource-id` to
`SKIP_BUTTON_IDS` in [SkipAdService.kt](app/src/main/java/app/adskipper/SkipAdService.kt); it is
the same in every language. If the button has no ID, add its exact `text` or `content-desc` to
`SKIP_BUTTON_LABELS` instead. Labels depend on the language YouTube shows. Then build and install
again.

To see what the service does while you watch:

```sh
adb logcat -s AdSkipper
```

The app's screen also counts the ads it skipped.
