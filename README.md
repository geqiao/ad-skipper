# Ad Skipper

![The app icon, a yellow arrow jumping over a video screen with a yellow "AD" label and an ad at the start of its progress bar, in a round and a rounded-square launcher, at three sizes, and in one colour for themed icons](docs/icon.png)

Ad Skipper is a small Android app that taps the skip button in YouTube ads as soon as YouTube shows
it, so you don't have to.

- It skips about a quarter of a second after the skip button appears.
- It doesn't skip earlier than YouTube allows, and it doesn't block ads. Ads that can't be skipped
  still play to the end.
- It works in the official YouTube app, also in picture-in-picture and split screen.
- It counts the ads it skipped and shows when it skipped the last one, so you can see that it works.
- It notifies you when the phone has stopped it, so skipping doesn't quietly end.

## Privacy

Ad Skipper runs as an Android accessibility service. That is the only way an app can see and tap
another app's screen, and Android warns about it when you turn the service on. Ad Skipper:

- listens only to the YouTube app (`com.google.android.youtube`) and only taps its skip button;
- writes YouTube's screen to the phone's log only when you ask for it over USB, to find renamed
  buttons (see below);
- has no internet permission, so it can't send anything it sees anywhere;
- stores nothing but the number of skipped ads and the time of the last skip.

## Requirements

- Android 10 or newer.
- The official YouTube app. Tested with YouTube 21.49 on Android 17.

## Install

Download `ad-skipper-<version>.apk` from the latest of this repository's
[releases](../../releases) and open it on the phone. Android asks you to allow installs from the app
you opened it with.

To get new versions automatically, install [Obtainium](https://github.com/ImranR98/Obtainium), add
an app with this repository's address, and install Ad Skipper from there. Obtainium checks for new
releases and installs them; Ad Skipper itself stays without internet access.

## Turn it on

Open Ad Skipper, tap "Turn on or off in Android settings", choose Ad Skipper and turn it on.
Android only lets you switch accessibility apps there, not from inside the app.

If the switch is greyed out, open Settings → Apps → Ad Skipper, tap ⋮, choose "Allow restricted
settings" and try again. Android does this for apps installed from a file; installs over USB don't
have this restriction.

After an update, Android sometimes keeps Ad Skipper switched on without running it. The app's
screen then says so: turn it off and on again.

Some phone makers, such as OPPO, OnePlus, Xiaomi and Huawei, close apps in the background
aggressively, and closing Ad Skipper also switches its accessibility service off. Allow Ad Skipper
to run in the background in the app's battery settings. If the phone stops it anyway, Ad Skipper
notices within about 15 minutes and posts a notification ("Ad Skipper was stopped"); tap it and
turn Ad Skipper back on. For that, allow its notifications when it asks the first time.

## Build from source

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

The APK ends up in `app/build/outputs/apk/debug/app-debug.apk`, signed with your local debug key.
To install it, turn on USB debugging on the phone (Settings → About phone → tap "Build number" seven
times, then Developer options → USB debugging), plug it in and run
`adb install -r app/build/outputs/apk/debug/app-debug.apk`. `adb` comes with the Android SDK, in
`platform-tools`. A debug build can't update a release build or the other way round, because their
keys differ: uninstall the other one first.

## How it works

Whenever YouTube's screen changes, Ad Skipper waits a quarter of a second for the changes to settle
and then looks for the skip button: first by its view ID, which is the same in every language, then
by its exact label ("Skip", "跳过", "Überspringen" and a few more) inside the area where the video
plays.
It clicks the button the way a screen reader does, and a second later checks that the button is
gone before it counts a skip.

When YouTube isn't on screen, Ad Skipper does nothing. While YouTube's screen keeps changing, it
uses about 3% of one processor core. On the tested phone it made no measurable difference to how
smoothly YouTube scrolls.

## When skipping stops working

First open Ad Skipper. If it says skipping is off or isn't running, turn it off and on again in
the accessibility settings.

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
`SKIP_BUTTON_LABELS` instead; labels depend on the language YouTube shows. Labels only count inside
the video's area, which Ad Skipper takes from `id=watch_player` (phones) or
`id=watch_while_time_bar_view_overlay` (tablets); if the dump shows neither, add the ID of a view
that covers exactly the video to `PLAYER_AREA_IDS`. Then build and install again.

`adb shell uiautomator dump` shows the same, but it usually fails with "could not get idle state"
while a video plays.

To see what the service does while you watch:

```sh
adb logcat -s AdSkipper
```

Pull requests with skip button labels in more languages are welcome.

## Releases

Releases are made by [release-please](https://github.com/googleapis/release-please) from the commit
messages, which follow [Conventional Commits](https://www.conventionalcommits.org/):

1. Every push to `main` updates a pull request named "chore(main): release x.y.z" with the next
   version and its changelog. A `fix:` raises the patch version, a `feat:` the minor version, and a
   `feat!:` the major version. Other types, such as `docs:` or `build:`, don't make a release.
2. Merging that pull request tags the release, publishes it on GitHub and updates
   [CHANGELOG.md](CHANGELOG.md) and `version.txt`. The release workflow then builds the APK, signs
   it and attaches it to the release.

The release key lives in four repository secrets: `KEYSTORE_BASE64` (the key file, base64-encoded),
`RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD`. Keep a backup of the key
outside GitHub: without it, nobody can update to a new release without uninstalling first. The
repository must also allow GitHub Actions to create pull requests (Settings → Actions → General).

To build and attach the APK to an existing release again, run the Release workflow by hand with the
release's tag. To build a signed release on a laptop, set the same values as environment variables,
with `RELEASE_KEYSTORE` pointing at the key file, and run `./gradlew assembleRelease`.

## Disclaimer

Ad Skipper is not affiliated with, endorsed by or sponsored by YouTube or Google. YouTube is a
trademark of Google LLC.

Automating taps in the YouTube app may go against YouTube's Terms of Service. Use Ad Skipper at
your own risk. Ads pay the people who make the videos you watch; YouTube Premium is the way to go
without them and still support creators.

## License

[MIT](LICENSE)
