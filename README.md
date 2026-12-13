# Ad Skipper

![The app icon, a yellow arrow jumping over a video screen with a yellow "AD" label and an ad at the start of its progress bar, in a round and a rounded-square launcher, at three sizes, and in one colour for themed icons](docs/icon.png)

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

Then open Ad Skipper and tap "Turn on or off in Android settings", choose Ad Skipper and turn it
on. Android only lets you switch accessibility apps there, not from inside the app. Android warns
that the app can see and control the screen; that is how it finds and taps the button.

If you installed it from a file, the switch may be greyed out. Open Settings → Apps → Ad Skipper,
tap ⋮, choose "Allow restricted settings" and try again. Installs over USB don't have this
restriction, so the menu entry doesn't appear for them.

## When skipping stops working

First open Ad Skipper. If it says skipping is off, or if you just installed a new version, turn
it off and on again in the accessibility settings: after an update Android can keep the service
listed as on while it no longer sees YouTube.

YouTube also renames its buttons now and then. Look up the current skip button while an ad is
playing and the button is visible. Ad Skipper writes every element of YouTube's screen to the log
when asked:

```sh
adb logcat -c
adb shell am broadcast -a app.adskipper.DUMP
adb logcat -d -s AdSkipperDump | grep -i -E 'skip|überspringen|跳过|略過'
```

Each line shows an element's type, `id`, `text`, `desc` and position, indented by depth. Drop the
`grep` to see the whole screen. Add the button's `id` to `SKIP_BUTTON_IDS` in
[SkipAdService.kt](app/src/main/java/app/adskipper/SkipAdService.kt), prefixed with
`com.google.android.youtube:id/`; it is the same in every language. If the button has no ID, add its
exact `text` or `desc` to `SKIP_BUTTON_LABELS` instead. Labels depend on the language YouTube shows.
Ad Skipper only looks inside the video player, so if the dump shows no element with
`id=watch_player`, find the player's new ID (its `desc` is "Video player" in the phone's language)
and put it in `PLAYER_ID`. Then build and install again.

`adb shell uiautomator dump` shows the same, but it usually fails with "could not get idle state"
while a video plays.

To see what the service does while you watch:

```sh
adb logcat -s AdSkipper
```

The app's screen also counts the ads it skipped.
