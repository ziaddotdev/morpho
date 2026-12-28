# Morpho

An Android media converter: video, audio and images, with subtitles burned into the
video in a font you choose, and Arabic handled properly rather than approximately.

**Status: not compiled yet.** Every file here was written against the APIs and the
FFmpeg CLI contract, not against a build. The first CI run will find things. Treat
nothing as proven until the workflow is green and the APK runs on a phone.

## What it does

- Converts between the containers and codecs listed in
  `app/src/main/java/com/ziadev/morpho/core/Catalog.kt`: 53 entries, 44 usable in both
  directions, 5 read-only, 4 write-only. The counts on the About screen are computed
  from that file, so the UI cannot claim more than the build can do.
- Burns SRT, VTT, SSA and ASS subtitles into the video with libass, in a font the user
  picks from 10 bundled Arabic faces or downloads from Google Fonts on request.
- Passes frame timing through by default (`-fps_mode passthrough`), so a variable frame
  rate source keeps its frame count and timestamps. A chosen frame rate is CFR and will
  duplicate or drop frames; the UI says so.
- Trims with output-side seek on re-encode, so the cut lands on the frame shown rather
  than the nearest keyframe.

## What it does not do

- No hardware encoding. The FFmpeg build has no MediaCodec and no hwaccel: every codec
  is CPU in, CPU out.
- No HEIC. It needs libheif, which is not in the build.
- No AV1 encoding. AV1 decodes; AVIF output is listed as write-only and is not
  implemented.
- No network except a font the user taps to download.

## Building

The app needs two binaries that are built from source, not checked in.

```sh
# 1. native (needs the NDK; see scripts/build-ffmpeg.sh for pinned versions)
export ANDROID_NDK_HOME=$ANDROID_SDK_ROOT/ndk/27.2.12479018
./scripts/build-ffmpeg.sh          # writes app/src/main/jniLibs/<abi>/lib{ffmpeg,ffprobe}.so

# 2. the app
gradle :app:assembleDebug
```

`.github/workflows/android.yml` does both on a runner, uploads the APKs, the native
binaries and the per-component sizes, and archives the source for the GPL obligation.

The Gradle wrapper is not committed (no wrapper jar in this tree). Use Android Studio,
which generates it, or `gradle` 8.9+ from the command line as the workflow does.

## Fonts

Ten OFL families ship inside the APK: Noto Naskh Arabic, Amiri, Cairo, Tajawal, Almarai,
Changa, Readex Pro, IBM Plex Sans Arabic, Rubik, Noto Kufi Arabic. Each one was checked
for Arabic coverage (cmap plus a GSUB `arab` script with `init`/`medi`/`fina`) and then
checked by burning a line of Arabic with it and reading libass's own `fontselect` line.

That last check earned its keep: the Rubik variable font exposes its default instance as
`Rubik Light`, so asking libass for `Rubik` silently falls back to DejaVu. The bundled
manifest therefore stores the display name and the family name separately.

A further 27 Arabic families are listed in `assets/fonts/catalogue.json`, generated from
the `google/fonts` repository and verified the same way. They download only when the user
taps one; nothing is prefetched. Bundled fonts and every conversion work with the network
off.

## Licences

GPL-3.0 for the app, because the FFmpeg build enables x264 and x265. See `NOTICE.md` for
every component, and `assets/fonts/ofl/` for the font licences.

## Measured, not assumed

- Arabic burn, libass 0.17.5 with HarfBuzz: correct word order and punctuation with
  `shaping=complex`; `shaping=simple` floats tashkeel 3 px above the line (bounding box
  29 px vs 32 px, 1,239 differing pixels).
- Frame timing, 296-frame VFR source: passthrough keeps 296 frames with a 0.3 ms maximum
  timestamp error; forcing 30 fps gives 300 frames and a 133.7 ms maximum error.
- Format matrix: enumerated from `ffmpeg -muxers/-demuxers/-encoders/-decoders` on a build
  with the same external libraries.
