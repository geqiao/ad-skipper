# Ad Skipper

![The app icon, a yellow arrow jumping over a video screen with a yellow "AD" label and an ad at the start of its progress bar, in a round and a rounded-square launcher, at three sizes, and in one colour for themed icons](docs/icon.png)

Ad Skipper is a small Android app that taps the skip button in YouTube ads as soon as YouTube shows
it, so you don't have to.

- It skips about a quarter of a second after the skip button appears.
- It doesn't skip earlier than YouTube allows, and it doesn't block ads. Ads that can't be skipped
  still play to the end.
- It works in the official YouTube app, also in picture-in-picture and split screen.
- It counts the ads it skipped, so you can see that it works.

## Privacy

Ad Skipper runs as an Android accessibility service. That is the only way an app can see and tap
another app's screen, and Android warns about it when you turn the service on. Ad Skipper:

- listens only to the YouTube app (`com.google.android.youtube`) and looks for the skip button
  only inside its video player;
- writes YouTube's screen to the phone's log only when you ask for it over USB, to find renamed
  buttons (see below);
- has no internet permission, so it can't send anything it sees anywhere;
- stores nothing but the number of skipped ads.

## Requirements

- Android 10 or newer.
- The official YouTube app. Tested with YouTube 21.49 on Android 17.

There are no ready-made downloads yet: build the app from source as described below.

## Build

You need a JDK 17 or newer and the Android SDK with platform 36. The simplest way to get both is
[Android Studio](https://developer.android.com/studio): open the project there and run it.

On the command line, point Gradle at the SDK with the `ANDROID_HOME` environment variable or a
`local.properties` file in the project folder (it is not committed):

```properties
sdk.dir=/path/to/Android/Sdk
```

Then build:

```sh
./gradlew assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/app-debug.apk`. It is signed with your local debug
key, which is fine for installing it on your own phone.

## Install

Either way works:

- **USB:** turn on USB debugging on the phone (Settings → About phone → tap "Build number" seven
  times, then Developer options → USB debugging), plug it in and run
  `adb install -r app/build/outputs/apk/debug/app-debug.apk`. `adb` comes with the Android SDK, in
  `platform-tools`.
- **File:** copy the APK to the phone and open it there. Android asks you to allow installs from
  the app you opened it with.

Then open Ad Skipper, tap "Turn on or off in Android settings", choose Ad Skipper and turn it on.
Android only lets you switch accessibility apps there, not from inside the app.

If you installed it from a file, the switch may be greyed out. Open Settings → Apps → Ad Skipper,
tap ⋮, choose "Allow restricted settings" and try again. Installs over USB don't have this
restriction.

Some phone makers, such as OPPO, OnePlus, Xiaomi and Huawei, close apps in the background
aggressively. If skipping stops after a while, allow Ad Skipper to run in the background in the
app's battery settings.

## How it works

Whenever YouTube's screen changes, Ad Skipper waits a quarter of a second for the changes to settle
and then looks inside YouTube's video player for the skip button: first by its view ID, which is
the same in every language, then by its exact label ("Skip", "跳过", "Überspringen" and a few more).
It clicks the button the way a screen reader does, and a second later checks that the button is
gone before it counts a skip.

When YouTube isn't on screen, Ad Skipper does nothing. While YouTube's screen keeps changing, it
uses about 3% of one processor core. On the tested phone it made no measurable difference to how
smoothly YouTube scrolls.

## When skipping stops working

First open Ad Skipper. If it says skipping is off, or if you just installed a new version, turn
it off and on again in the accessibility settings: after an update Android can keep the service
listed as on while it no longer sees YouTube.

YouTube also renames its buttons now and then. Look up the current skip button while an ad is
playing and the button is visible. Ad Skipper writes every element of YouTube's screen to the log
when asked:

```sh
adb logcat -c
adb shell am broadcast -a io.github.geqiao.adskipper.DUMP
adb logcat -d -s AdSkipperDump | grep -i -E 'skip|überspringen|跳过|略過'
```

Each line shows an element's type, `id`, `text`, `desc` and position, indented by depth. Drop the
`grep` to see the whole screen. Add the button's `id` to `SKIP_BUTTON_IDS` in
[SkipAdService.kt](app/src/main/java/io/github/geqiao/adskipper/SkipAdService.kt), prefixed with
`com.google.android.youtube:id/`. If the button has no ID, add its exact `text` or `desc` to
`SKIP_BUTTON_LABELS` instead; labels depend on the language YouTube shows. Ad Skipper only looks
inside the video player, so if the dump shows no element with `id=watch_player`, find the player's
new ID (its `desc` is "Video player" in the phone's language) and put it in `PLAYER_ID`. Then build
and install again.

`adb shell uiautomator dump` shows the same, but it usually fails with "could not get idle state"
while a video plays.

To see what the service does while you watch:

```sh
adb logcat -s AdSkipper
```

Pull requests with skip button labels in more languages are welcome.

## Disclaimer

Ad Skipper is not affiliated with, endorsed by or sponsored by YouTube or Google. YouTube is a
trademark of Google LLC.

Automating taps in the YouTube app may go against YouTube's Terms of Service. Use Ad Skipper at
your own risk. Ads pay the people who make the videos you watch; YouTube Premium is the way to go
without them and still support creators.

## License

[MIT](LICENSE)
