<p align="center">
  <img src="art/banner.svg" alt="SingFin TV: a jellyfish singing into a microphone" width="480">
</p>

# SingFin TV

An Android app that turns a projector, TV box or tablet into the big screen for
[Karaoke For Jellyfin](https://github.com/johnpc/karaoke-for-jellyfin). It shows the
server's `/tv` page full screen and lets you control it with a remote.

It works with the original project and with
[my fork](https://github.com/localzuk/karaoke-for-jellyfin), which adds a jukebox mode with
playlists, and music quiz games.

## Features

- **Simple setup**: asks for the server's address the first time, with an on-screen keypad that
  works from a remote. You can change it later from the menu
- **Full screen**, and the screen stays on
- **Plays by itself**: songs start from the queue without a tap
- **Background music**: with the fork's Jukebox mode, a playlist keeps playing between requests
- **Ready for games**: shows the fork's music quizzes, with their music, on the big screen
- **Remote, touch or keyboard** control
- **Reconnects by itself** if the server or Wi-Fi drops out
- **Pauses when you leave** the app and resumes when you return
- **Fits small projectors**: the page is always laid out as if for a 1280-pixel-wide screen

## What you need

- Android 8.0 or newer. Android System WebView must be version 111 or newer; the app warns you if
  it's older
- A running Karaoke For Jellyfin server on the same network

## Install

The app isn't in an app store, so you sideload it:

1. Download `SingFinTV.apk` from the
   [latest release](https://github.com/localzuk/singfin-tv/releases/latest)
2. Open it on the device, for example from a USB stick with a file manager, and allow installing
   from unknown sources if asked. Or install it from a computer:

   ```bash
   adb install SingFinTV.apk
   ```

Then open SingFin TV and enter the server's address, such as `192.168.1.50`. Port 3967 is added
unless you enter another one.

## Controls

| Remote or keyboard    | Action                  |
| --------------------- | ----------------------- |
| OK, Enter, Play/Pause | Play or pause           |
| Next track            | Skip the song           |
| Back, Menu            | Open the menu           |

The menu can also show the queue, reload the page, change the server address and close the app.

## Build

You need the Android SDK (platform 36) and a full JDK, version 17 or newer. The one that comes
with Android Studio works; point `JAVA_HOME` at it if Gradle can't find a compiler. Either open
the project in Android Studio once, or set `ANDROID_HOME` to your SDK, then run:

```bash
./gradlew testDebugUnitTest assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`.

**Signing:** release builds are signed with your own computer's Android debug key. That's fine for
sideloading, but Android only installs an update over an app signed with the same key. To update a
device from another computer, copy `~/.android/debug.keystore` across or uninstall the app first.
The same goes for switching between the released APK and one you built yourself.
Raise `versionCode` in `app/build.gradle.kts` for each update.

**Icon:** `art/make_icon.py` draws the icon and banner. Run it after changing the drawing; it needs
Python 3 and either `rsvg-convert` or ImageMagick.

## Jukebox playlists

With [my fork](https://github.com/localzuk/karaoke-for-jellyfin) of the server in Jukebox mode, the
host can pick a Jellyfin playlist on the admin page. It plays on the big screen whenever nobody has
queued a song, in order or shuffled, once or forever, so the music never stops. Songs added from
phones still play first.

The app needs no setting for this: it plays the songs as they come, without a tap, and if the
server or Wi-Fi drops out it reconnects and carries on.

## Games

With [my fork](https://github.com/localzuk/karaoke-for-jellyfin) of the server, the host can switch
to Games mode from the admin page. The big screen then runs a music quiz that everyone plays on
their phones:

- **Name that intro**: the screen plays the first ten seconds of a song
- **Name that lyric**: the screen shows a line from a song

Each round, players pick the song from eight on their phones; faster right answers score more.
The screen shows a large QR code to join with, a countdown before each round, the answer with
its album cover, the scores after each round and the winners at the end.

Nothing needs setting up in the app: the game's music plays without a tap, just like songs. The
host starts and stops games, and chooses which music can come up, from the admin page on a phone,
so the remote isn't needed during a game.

## Good to know

- The app allows plain `http`, because karaoke servers on a home network rarely have `https`
- It controls the page through its keyboard shortcuts, so a future version of the server that
  changes those could affect the remote
- Tested on an Android 14 emulator

## License

MIT. See [LICENSE](LICENSE).

This is an unofficial companion app. It isn't affiliated with the Jellyfin project or with the
authors of Karaoke For Jellyfin.
