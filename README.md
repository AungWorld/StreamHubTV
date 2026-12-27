# StreamHub TV

[![Latest release](https://img.shields.io/github/v/release/AungWorld/StreamHubTV?color=2ea043&label=release)](https://github.com/AungWorld/StreamHubTV/releases/latest)
[![Licence: MIT](https://img.shields.io/badge/licence-MIT-blue.svg)](LICENSE)
[![Android 5+](https://img.shields.io/badge/Android-5.0%2B%20(API%2021%2B)-3ddc84.svg?logo=android&logoColor=white)](#build-from-source)

A free-content Android TV app for 10-foot screens: public-domain movies, classic
TV episodes and free-to-air live channels. No subscriptions, logins or locked
premium sections.

![Home screen](docs/home.png)

**Download:** [`streamhub-tv-1.0.0.apk`](https://github.com/AungWorld/StreamHubTV/releases/download/v1.0.0/streamhub-tv-1.0.0.apk)
from the [latest release](https://github.com/AungWorld/StreamHubTV/releases/latest), or use the copy in
[`dist/`](dist/streamhub-tv-1.0.0.apk).

## What's inside

- **Home** — featured film, Live TV / Popular movies / Classic TV shelves, and
  shortcuts for Movies, TV Shows, Live TV, Search and Favourites.
- **Movies** — public-domain films from the Internet Archive's `feature_films`
  collection, sorted by popularity. Infinite scrolling grid.
- **TV Shows** — `classic_tv` collection, including multi-episode series such as
  Bonanza. Series pages list every episode with its own resume position.
- **Live TV** — 16 verified free HLS streams from India, Australia and around
  the world. Every URL returns a valid `#EXTM3U` playlist with no login.
- **Search** — searches Archive.org titles and only shows items that actually
  contain an MP4/H.264 file, so results are always playable.
- **Favourites** — saved on the TV in SharedPreferences; hold **OK** on a card
  in Favourites to remove it.
- **Player** — Media3/ExoPlayer with HLS, automatic resume (saved every 5 s and
  on exit), and side-loaded SRT/VTT subtitles that switch on automatically.
- **Remote-first UI** — everything is reachable with the D-pad; no touch needed.

| Detail | Live TV |
| --- | --- |
| ![Detail screen](docs/detail.png) | ![Live TV grid](docs/live.png) |

![Playback with subtitles](docs/player.png)

## Live channels

**India (7)** — DD News, DD National, NDTV 24x7, ABP News, Aaj Tak,
CNN-News18, India Today.

**Australia (4)** — ABC News, ABC TV, Sky News Australia, Cricket Gold.

**Worldwide (5)** — NASA TV, Al Jazeera English, TRT World, Bloomberg TV, CNA.

France 24 and TRT Arabi are deliberately **not** included.

Streams are broadcaster-hosted HLS playlists and may occasionally be
geo-restricted or taken offline by the broadcaster. The player shows a clear
error message and a BACK hint instead of hanging if a stream fails.

## Install on the TV

Download the signed build [`streamhub-tv-1.0.0.apk`](https://github.com/AungWorld/StreamHubTV/releases/download/v1.0.0/streamhub-tv-1.0.0.apk)
from the [v1.0.0 release](https://github.com/AungWorld/StreamHubTV/releases/tag/v1.0.0)
(package `com.streamhub.tv`, version `1.0.0`). The same file is kept in
`dist/streamhub-tv-1.0.0.apk`.

### Option A — ADB over the network

On the TV: **Settings → System → About → Build** (press 7 times) to unlock
Developer options, then **Settings → System → Developer options → USB
debugging / Wireless debugging** and note the TV's IP address.

```bash
adb connect <tv-ip>:5555
adb install -r dist/streamhub-tv-1.0.0.apk
```

If port 5555 is closed, use Android TV's **Wireless debugging** pairing flow
(`adb pair <tv-ip>:<pair-port>`) or a USB cable.

### Option B — Downloader / file manager

Serve the APK from your computer and open the URL in the TV's **Downloader** app:

```bash
cd dist
python3 -m http.server 8080
# then on the TV: http://<computer-ip>:8080/streamhub-tv-1.0.0.apk
```

Or copy the APK to a USB stick and open it with a file manager.

After install, **StreamHub TV** appears in the Android TV launcher with its
320×180 banner.

## Controls

| Action | Remote |
| --- | --- |
| Move between cards / buttons | D-pad |
| Open / play | OK |
| Scroll a row | D-pad left/right |
| Remove a favourite | Hold OK on a card in Favourites |
| Play / pause | OK (controller) or Play/Pause key |
| Seek ±10 s | Rewind / Fast-forward, or left/right while controls are hidden |
| Show player controls | OK, or any D-pad key |
| Back one screen | BACK |

## Build from source

Requirements: JDK 17, Android SDK 35 with build-tools 35.0.0, Gradle 8.10.2
(the wrapper downloads Gradle automatically).

```bash
export JAVA_HOME=<jdk-17>
export ANDROID_HOME=<android-sdk>
./gradlew assembleRelease
```

The release build is signed automatically when a keystore and
`keystore.properties` are present in the project root; both are git-ignored and
are not included in this repository. Without them Gradle still builds an
unsigned release APK.

If you are publishing your own signed builds, create `keystore.properties` in
the project root (never commit it):

```properties
storeFile=keystore/your-release.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

**Back up your keystore and passwords** — future updates must be signed with the
same key or Android will refuse to install them over an existing version.

Build output: `app/build/outputs/apk/release/app-release.apk` (rename or copy it
to `dist/streamhub-tv-1.0.0.apk` for the current version).

The banner and launcher icons are generated with:

```bash
python3 tools/make_assets.py
```

## Technical notes

- `minSdk 21`, `targetSdk 34`, `compileSdk 35`; Kotlin + classic Views,
  RecyclerView, Media3 1.4.1 (ExoPlayer HLS) and Coil.
- Archive.org artwork is only 180×124, so cards use 16:9 crops with dark scrims
  and a 230 dp default width.
- Search adds `format:(MPEG4 OR h.264)` so no result opens to a "No video"
  dead end.
- Titles with several encodings of the same film are de-duplicated by filename
  and the largest MP4 is used.
- Resume positions and favourites never leave the TV; there is no account or
  analytics code.

## Known limitations

- Archive.org throughput varies; a feature film can take a few seconds to start.
- Live streams are free but not guaranteed: broadcasters change URLs and may
  apply regional blocks.
- Some Archive items have sparse metadata, so descriptions can be short.
- The UI is English-only for now.

## Licence

MIT — see [LICENSE](LICENSE).
