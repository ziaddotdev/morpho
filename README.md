# morpho

An Android media converter: video, audio and images, subtitles burned into the video in the
font you choose, and Arabic and right-to-left text handled properly rather than approximately.
Everything runs on the phone. No network, no account, no upload.

**Current release:** [0.3.0](https://github.com/ziaddotdev/morpho/releases) · Android 7.0
(API 24) and up · GPL-3.0.

## What it converts

| Kind | In | Out |
|---|---|---|
| Video | MP4, MKV, WebM, MOV, AVI, FLV, TS, MPG, 3GP, WMV | MP4, MKV, WebM, MOV, AVI, FLV, TS, MPG, 3GP, WMV |
| Audio | MP3, M4A, WAV, FLAC, OGG, AAC, AC3, WMA | MP3, M4A, WAV, FLAC, OGG, AAC, AC3 |
| Images | JPG, PNG, BMP, TIFF, GIF, WebP | JPG, PNG, BMP, TIFF, GIF, WebP |

The exact list lives in [`Catalog.kt`](app/src/main/java/com/ziadev/morpho/core/Catalog.kt) and
the counts on the About screen are computed from it, so the app cannot claim more than the
build can do.

## What it does

- **Subtitles burned in** — SRT, VTT, SSA and ASS rendered with libass, in one of the bundled
  Arabic faces or a font downloaded from Google Fonts on request. Position and direction are
  chosen in the app.
- **Frame timing kept** — `-fps_mode passthrough` by default, so a variable frame rate source
  keeps its frames and timestamps. Picking a rate makes the output constant frame rate, and
  the UI says so.
- **Trimming that lands where you cut** — output-side seek on re-encode, so the cut is on the
  frame you saw, not the nearest keyframe.
- **Images** — quality, size as a share of the original, and the alpha channel kept for PNG
  and WebP.
- **A player** — finished files open in an in-app player with subtitles, speed, tracks,
  picture-in-picture and an orientation lock.
- **Arabic first** — the interface is Arabic or English by choice, laid out right to left, with
  IBM Plex Sans Arabic and isolated numbers and file names so nothing reorders.

## What it does not do

- No hardware encoding: the FFmpeg build has no MediaCodec and no hwaccel, so every codec is
  CPU in, CPU out.
- No HEIC input and no AV1 encoding. HEIC needs libheif, which is not in the build; AV1 decodes
  but there is no encoder for it.
- HEVC is decode-only: the build has no x265.

## Install

Download the APK from [Releases](https://github.com/ziaddotdev/morpho/releases) and open it.
Android will ask you to allow installing from this source. Updates install over the previous
version as long as it was signed with the same key.

Each release ships the APK, its SHA-256 in `SHA256SUMS`, and the corresponding source archive,
as GPL-3.0 requires.

## Build

```bash
git clone https://github.com/ziaddotdev/morpho
cd morpho
./scripts/build-ffmpeg.sh          # cross-compiles FFmpeg 9.1 for arm64 and armv7
gradle :app:assembleRelease        # needs JDK 17, the Android SDK, NDK r27c
```

The release build needs a keystore in `MORPHO_KEYSTORE_PATH` with `MORPHO_KEYSTORE_PASSWORD`,
`MORPHO_KEY_ALIAS` and `MORPHO_KEY_PASSWORD`; without it the release variant is unsigned. CI
does the same in [`.github/workflows/android.yml`](.github/workflows/android.yml).

## Licence and credits

morpho is GPL-3.0. It ships FFmpeg built with `--enable-gpl --enable-version3`, and the
corresponding source for each release is attached to that release.

The in-app player is LOADERS' player, used with its author's permission; LOADERS is credited
under the player's controls.
