#!/usr/bin/env bash
# Cross-compile FFmpeg 9.1 (GPL) for Android with libass, HarfBuzz, FriBidi,
# FreeType, fontconfig and x264, and emit the ffmpeg/ffprobe binaries as
# lib*.so files ready for app/src/main/jniLibs.
#
# x265 is deliberately absent. Its arm assembly never assembled (clang reads
# x265 4.1's -mcpu=armv8-a as a CPU name and rejects it), and with assembly off
# it is the portable C path, which encodes HEVC far slower than H.264 on a
# phone. A slow encoder is not worth shipping, so HEVC is decode-only here:
# FFmpeg's native HEVC decoder needs no external library.
#
# Run on Linux (CI runner or a workstation) with the Android NDK installed.
#   ANDROID_NDK_HOME=/path/to/android-ndk-r27c ./scripts/build-ffmpeg.sh
#
# Output:
#   app/src/main/jniLibs/<abi>/libffmpeg.so
#   app/src/main/jniLibs/<abi>/libffprobe.so
#   build/sizes.txt      (stripped bytes per component per ABI)
set -euo pipefail

# ---------------------------------------------------------------- pinned versions
FFMPEG_VERSION=${FFMPEG_VERSION:-9.1}          # released 20 Nov 2026
FREETYPE_VERSION=${FREETYPE_VERSION:-2.13.3}
EXPAT_VERSION=${EXPAT_VERSION:-2.6.4}
FONTCONFIG_VERSION=${FONTCONFIG_VERSION:-2.15.0}
HARFBUZZ_VERSION=${HARFBUZZ_VERSION:-10.1.0}
FRIBIDI_VERSION=${FRIBIDI_VERSION:-1.0.16}
LIBASS_VERSION=${LIBASS_VERSION:-0.17.5}       # confirmed current (June 2026)
X264_COMMIT=${X264_COMMIT:-}                   # empty = tip of stable branch
LAME_VERSION=${LAME_VERSION:-3.100}            # MP3 encoder
OGG_VERSION=${OGG_VERSION:-1.3.5}
VORBIS_VERSION=${VORBIS_VERSION:-1.3.7}
OPUS_VERSION=${OPUS_VERSION:-1.5.2}
VPX_VERSION=${VPX_VERSION:-1.15.0}              # VP8 and VP9 encoders
ANDROID_API=${ANDROID_API:-24}
ABIS=${ABIS:-"arm64-v8a armeabi-v7a"}
NDK=${ANDROID_NDK_HOME:?set ANDROID_NDK_HOME to the NDK r27c path}
JOBS=${JOBS:-$(nproc)}

ROOT=$(cd "$(dirname "$0")/.." && pwd)
WORK=${WORK:-$ROOT/build/ffmpeg-android}
# One source tree per ABI. These libraries build in-source, and config.status leaves config.h
# untouched when its content does not change, so a shared tree hands the second ABI the first
# ABI's object files: armv7 got aarch64 libexpat.a and ld.lld refused it.
DL=$WORK/dl
SRC=$WORK/src
PREFIX_ROOT=$WORK/prefix
mkdir -p "$DL" "$SRC" "$PREFIX_ROOT"

# 16 KB page alignment: mandatory for new Play uploads since Nov 2025.
PAGE_FLAGS="-Wl,-z,max-page-size=16384"
COMMON_CFLAGS="-O3 -fPIC -DANDROID -D__ANDROID_API__=$ANDROID_API"

say() { printf '\n=== %s\n' "$*"; }

fetch() { # fetch <url> <tarball-name>
  local url=$1 out=$2
  [ -f "$DL/$out" ] || curl -fsSL --retry 3 -o "$DL/$out" "$url"
}

untar() { # untar <tarball> <dir>
  local t=$1 d=$2
  [ -d "$SRC/$d" ] || tar -xf "$DL/$t" -C "$SRC"
}

abi_env() { # abi_env <abi> ; sets TRIPLE ARCH CPU ABI_FLAGS
  case "$1" in
    arm64-v8a) TRIPLE=aarch64-linux-android; ARCH=aarch64; CPU=armv8-a
               ABI_FLAGS="" ;;
    armeabi-v7a) TRIPLE=armv7a-linux-androideabi; ARCH=arm; CPU=armv7-a
               ABI_FLAGS="-mfpu=neon -mfloat-abi=softfp -mthumb" ;;
    x86_64) TRIPLE=x86_64-linux-android; ARCH=x86_64; CPU=x86-64
               ABI_FLAGS="" ;;
    *) echo "unsupported abi $1" >&2; exit 1 ;;
  esac
  TOOLCHAIN=$NDK/toolchains/llvm/prebuilt/linux-x86_64
  SYSROOT=$TOOLCHAIN/sysroot
  CC=$TOOLCHAIN/bin/${TRIPLE}${ANDROID_API}-clang
  CXX=$TOOLCHAIN/bin/${TRIPLE}${ANDROID_API}-clang++
  AR=$TOOLCHAIN/bin/llvm-ar
  RANLIB=$TOOLCHAIN/bin/llvm-ranlib
  STRIP=$TOOLCHAIN/bin/llvm-strip
  # Exported, not just set: x264's configure reads the compiler from the environment and otherwise
  # falls back to ${cross_prefix}gcc, which the NDK stopped shipping. Libraries whose configure is
  # given CC=... explicitly worked either way; x264 is the one that needs this.
  export CC CXX AR RANLIB STRIP
  PREFIX=$PREFIX_ROOT/$1
  mkdir -p "$PREFIX"
  # autoconf libraries probe with a bare -lexpat/-lfreetype and no -L for our prefix, so the
  # compiler driver gets the prefix on its own search path. This is what fontconfig's expat probe
  # needs; --extra-ldflags only reaches FFmpeg's own final link.
  export LIBRARY_PATH="$PREFIX/lib"
  export CPATH="$PREFIX/include"
}

meson_cross_file() { # meson_cross_file <path>
  cat > "$1" <<EOF
[binaries]
c = '$CC'
cpp = '$CXX'
ar = '$AR'
strip = '$STRIP'
pkgconfig = '$(command -v pkg-config)'

[host_machine]
system = 'android'
cpu_family = '$ARCH'
cpu = '$CPU'
endian = 'little'
EOF
}

build_freetype() {
  say "freetype $FREETYPE_VERSION"
  fetch "https://download.savannah.gnu.org/releases/freetype/freetype-$FREETYPE_VERSION.tar.xz" "freetype.tar.xz"
  untar freetype.tar.xz "freetype-$FREETYPE_VERSION"
  ( cd "$SRC/freetype-$FREETYPE_VERSION"
    ./configure --host=$TRIPLE --prefix=$PREFIX --enable-static --disable-shared \
      --with-zlib=no --with-bzip2=no --with-png=no --with-harfbuzz=no --with-brotli=no \
      CC="$CC" AR="$AR" RANLIB="$RANLIB" \
      CFLAGS="$COMMON_CFLAGS $ABI_FLAGS"
    make -j"$JOBS" && make install )
}

build_expat() {
  say "expat $EXPAT_VERSION"
  fetch "https://github.com/libexpat/libexpat/releases/download/R_${EXPAT_VERSION//./_}/expat-$EXPAT_VERSION.tar.xz" "expat.tar.xz"
  untar expat.tar.xz "expat-$EXPAT_VERSION"
  ( cd "$SRC/expat-$EXPAT_VERSION"
    ./configure --host=$TRIPLE --prefix=$PREFIX --enable-static --disable-shared \
      --without-docbook --without-xmlwf CC="$CC" AR="$AR" RANLIB="$RANLIB" \
      CFLAGS="$COMMON_CFLAGS $ABI_FLAGS"
    make -j"$JOBS" && make install )
}

build_fontconfig() {
  say "fontconfig $FONTCONFIG_VERSION"
  fetch "https://www.freedesktop.org/software/fontconfig/release/fontconfig-$FONTCONFIG_VERSION.tar.xz" "fontconfig.tar.xz"
  untar fontconfig.tar.xz "fontconfig-$FONTCONFIG_VERSION"
  # fontconfig hard-fails with "expat is required" when its probe cannot link -lexpat. Print the
  # probe's own output first, so a failure here says why instead of just that it failed.
  printf '#include <expat.h>\nint main(void){XML_SetDoctypeDeclHandler(0,0,0);return 0;}\n' > "$SRC/expatprobe.c"
  if ! "$CC" --sysroot="$SYSROOT" $COMMON_CFLAGS $ABI_FLAGS -I"$PREFIX/include" \
       "$SRC/expatprobe.c" -o "$SRC/expatprobe" -L"$PREFIX/lib" -lexpat; then
    echo "expat probe failed to link against $PREFIX/lib/libexpat.a"
    ls -l "$PREFIX/lib" | sed -n '1,20p'
    exit 1
  fi
  ( cd "$SRC/fontconfig-$FONTCONFIG_VERSION"
    PKG_CONFIG_PATH=$PREFIX/lib/pkgconfig ./configure --host=$TRIPLE --prefix=$PREFIX \
      --enable-static --disable-shared --disable-docs --disable-nls \
      --with-expat-includes="$PREFIX/include" --with-expat-lib="$PREFIX/lib" \
      --with-freetype=$PREFIX \
      CC="$CC" AR="$AR" RANLIB="$RANLIB" \
      CFLAGS="$COMMON_CFLAGS $ABI_FLAGS" LDFLAGS="$PAGE_FLAGS" \
      || { echo "--- fontconfig config.log tail ---"; tail -40 config.log; exit 1; }
    make -j"$JOBS" && make install )
}

build_harfbuzz() {
  say "harfbuzz $HARFBUZZ_VERSION"
  fetch "https://github.com/harfbuzz/harfbuzz/releases/download/$HARFBUZZ_VERSION/harfbuzz-$HARFBUZZ_VERSION.tar.xz" "harfbuzz.tar.xz"
  untar harfbuzz.tar.xz "harfbuzz-$HARFBUZZ_VERSION"
  meson_cross_file "$WORK/cross-$ABI.ini"
  ( cd "$SRC/harfbuzz-$HARFBUZZ_VERSION"
    PKG_CONFIG_PATH=$PREFIX/lib/pkgconfig meson setup build \
      --cross-file "$WORK/cross-$ABI.ini" --prefix="$PREFIX" \
      --default-library=static --buildtype=release \
      -Dfreetype=enabled -Dglib=disabled -Dgobject=disabled -Dicu=disabled \
      -Dgraphite=disabled -Dcairo=disabled -Dtests=disabled -Ddocs=disabled \
      -Dutilities=disabled --wipe
    ninja -C build && ninja -C build install )
}

build_fribidi() {
  say "fribidi $FRIBIDI_VERSION"
  fetch "https://github.com/fribidi/fribidi/releases/download/v$FRIBIDI_VERSION/fribidi-$FRIBIDI_VERSION.tar.xz" "fribidi.tar.xz"
  untar fribidi.tar.xz "fribidi-$FRIBIDI_VERSION"
  meson_cross_file "$WORK/cross-$ABI.ini"
  ( cd "$SRC/fribidi-$FRIBIDI_VERSION"
    meson setup build --cross-file "$WORK/cross-$ABI.ini" --prefix="$PREFIX" \
      --default-library=static --buildtype=release -Ddocs=false -Dtests=false --wipe
    ninja -C build && ninja -C build install )
}

build_libass() {
  say "libass $LIBASS_VERSION"
  fetch "https://github.com/libass/libass/releases/download/$LIBASS_VERSION/libass-$LIBASS_VERSION.tar.xz" "libass.tar.xz"
  untar libass.tar.xz "libass-$LIBASS_VERSION"
  ( cd "$SRC/libass-$LIBASS_VERSION"
    PKG_CONFIG_PATH=$PREFIX/lib/pkgconfig ./configure --host=$TRIPLE --prefix=$PREFIX \
      --enable-static --disable-shared --disable-test \
      CC="$CC" AR="$AR" RANLIB="$RANLIB" \
      CFLAGS="$COMMON_CFLAGS $ABI_FLAGS" LDFLAGS="$PAGE_FLAGS"
    make -j"$JOBS" && make install )
}

build_x264() {
  say "x264 ${X264_COMMIT:-stable}"
  if [ ! -d "$SRC/x264" ]; then
    git clone --depth 1 ${X264_COMMIT:+-b master} https://code.videolan.org/videolan/x264.git "$SRC/x264"
    if [ -n "$X264_COMMIT" ]; then git -C "$SRC/x264" fetch --depth 1 origin "$X264_COMMIT" && git -C "$SRC/x264" checkout "$X264_COMMIT"; fi
  fi
  git -C "$SRC/x264" rev-parse HEAD | tee "$WORK/x264-$ABI.commit"
  ( cd "$SRC/x264"
    ./configure --host=$TRIPLE --cross-prefix="$TOOLCHAIN/bin/llvm-" --prefix=$PREFIX \
      --enable-static --enable-pic --disable-cli --disable-opencl \
      --extra-cflags="--sysroot=$SYSROOT" \
      --extra-cflags="$COMMON_CFLAGS $ABI_FLAGS" --extra-ldflags="$PAGE_FLAGS"
    make -j"$JOBS" && make install )
}

build_lame() {
  say "lame $LAME_VERSION"
  fetch "https://downloads.sourceforge.net/project/lame/lame/$LAME_VERSION/lame-$LAME_VERSION.tar.gz" "lame.tar.gz"
  untar lame.tar.gz "lame-$LAME_VERSION"
  ( cd "$SRC/lame-$LAME_VERSION"
    ./configure --host="$TRIPLE" --prefix="$PREFIX" --disable-shared --enable-static \
      --disable-frontend --disable-gtktest --with-pic \
      CC="$CC" AR="$AR" RANLIB="$RANLIB" \
      CFLAGS="$COMMON_CFLAGS $ABI_FLAGS" LDFLAGS="$PAGE_FLAGS" \
      || { echo "--- lame config.log tail ---"; tail -30 config.log; exit 1; }
    make -j"$JOBS" && make install )
}

build_libogg() {
  say "libogg $OGG_VERSION"
  fetch "https://downloads.xiph.org/releases/ogg/libogg-$OGG_VERSION.tar.gz" "libogg.tar.gz"
  untar libogg.tar.gz "libogg-$OGG_VERSION"
  ( cd "$SRC/libogg-$OGG_VERSION"
    ./configure --host="$TRIPLE" --prefix="$PREFIX" --disable-shared --enable-static --with-pic \
      CC="$CC" AR="$AR" RANLIB="$RANLIB" \
      CFLAGS="$COMMON_CFLAGS $ABI_FLAGS" LDFLAGS="$PAGE_FLAGS" \
      || { echo "--- libogg config.log tail ---"; tail -30 config.log; exit 1; }
    make -j"$JOBS" && make install )
}

build_libvorbis() {
  say "libvorbis $VORBIS_VERSION"
  fetch "https://downloads.xiph.org/releases/vorbis/libvorbis-$VORBIS_VERSION.tar.gz" "libvorbis.tar.gz"
  untar libvorbis.tar.gz "libvorbis-$VORBIS_VERSION"
  ( cd "$SRC/libvorbis-$VORBIS_VERSION"
    PKG_CONFIG_PATH="$PREFIX/lib/pkgconfig" \
    ./configure --host="$TRIPLE" --prefix="$PREFIX" --disable-shared --enable-static --with-pic \
      --with-ogg="$PREFIX" \
      CC="$CC" AR="$AR" RANLIB="$RANLIB" \
      CFLAGS="$COMMON_CFLAGS $ABI_FLAGS" LDFLAGS="$PAGE_FLAGS" \
      || { echo "--- libvorbis config.log tail ---"; tail -30 config.log; exit 1; }
    make -j"$JOBS" && make install )
}

build_libopus() {
  say "libopus $OPUS_VERSION"
  fetch "https://downloads.xiph.org/releases/opus/opus-$OPUS_VERSION.tar.gz" "opus.tar.gz"
  untar opus.tar.gz "opus-$OPUS_VERSION"
  ( cd "$SRC/opus-$OPUS_VERSION"
    ./configure --host="$TRIPLE" --prefix="$PREFIX" --disable-shared --enable-static --with-pic \
      --disable-extra-programs --disable-doc \
      CC="$CC" AR="$AR" RANLIB="$RANLIB" \
      CFLAGS="$COMMON_CFLAGS $ABI_FLAGS" LDFLAGS="$PAGE_FLAGS" \
      || { echo "--- libopus config.log tail ---"; tail -30 config.log; exit 1; }
    make -j"$JOBS" && make install )
}

build_libvpx() {
  say "libvpx $VPX_VERSION"
  fetch "https://github.com/webmproject/libvpx/archive/refs/tags/v$VPX_VERSION.tar.gz" "libvpx.tar.gz"
  untar libvpx.tar.gz "libvpx-$VPX_VERSION"
  local target
  case "$ARCH" in
    aarch64) target=arm64-android-gcc ;;
    arm)     target=armv7-android-gcc ;;
    *) echo "no libvpx target for $ARCH" >&2; exit 1 ;;
  esac
  ( cd "$SRC/libvpx-$VPX_VERSION"
    # libvpx's configure has no --extra-ldflags; LDFLAGS in the environment is how it takes them.
    # AS=$CC: with CROSS pointing at the NDK's llvm- prefix, libvpx falls back to ${CROSS}as, and
    # llvm-as is the LLVM IR assembler, not a driver: it rejected -march/-mfpu/-I outright. The
    # clang wrapper assembles .asm.S correctly. It has to be the AS variable; --as is only libvpx's
    # x86 yasm/nasm choice and rejects anything else.
    # It also compiles its probes with -Werror, and COMMON_CFLAGS' -D__ANDROID_API__=24 is a
    # redefinition of what the NDK wrapper already defines, so libvpx gets a reduced cflags line.
    # The page-size flag matters for the final link (libffmpeg.so), which is ours, not libvpx's.
    CROSS="$TOOLCHAIN/bin/llvm-" LDFLAGS="$PAGE_FLAGS" AS="$CC" \
    ./configure --target="$target" --prefix="$PREFIX" --libc="$SYSROOT" \
      --disable-shared --enable-static --disable-examples --disable-tools \
      --disable-docs --disable-unit-tests --disable-decode-perf-tests \
      --disable-encode-perf-tests \
      --extra-cflags="-O3 -fPIC -DANDROID $ABI_FLAGS" \
      || { echo "--- libvpx config.log tail ---"; tail -40 config.log; exit 1; }
    make -j"$JOBS" && make install )
}

build_ffmpeg() {
  say "ffmpeg $FFMPEG_VERSION"
  fetch "https://ffmpeg.org/releases/ffmpeg-$FFMPEG_VERSION.tar.xz" "ffmpeg.tar.xz"
  untar ffmpeg.tar.xz "ffmpeg-$FFMPEG_VERSION"
  ( cd "$SRC/ffmpeg-$FFMPEG_VERSION"
    PKG_CONFIG_PATH=$PREFIX/lib/pkgconfig ./configure \
      --prefix=$PREFIX --target-os=android --arch=$ARCH --cpu=$CPU \
      --cc="$CC" --cxx="$CXX" --ar="$AR" --ranlib="$RANLIB" --strip="$STRIP" \
      --sysroot="$SYSROOT" --enable-cross-compile \
      --pkg-config-flags=--static --pkgconfigdir=$PREFIX/lib/pkgconfig \
      --enable-gpl --enable-version3 \
      --enable-libx264 --enable-libmp3lame --enable-libopus --enable-libvorbis \
      --enable-libvpx \
      --enable-libass --enable-libfreetype --enable-libfontconfig \
      --enable-libharfbuzz --enable-libfribidi \
      --enable-ffmpeg --enable-ffprobe --disable-ffplay \
      --disable-doc --disable-debug --disable-network \
      --disable-mediacodec --disable-vulkan \
      --enable-static --disable-shared \
      --extra-cflags="$COMMON_CFLAGS $ABI_FLAGS -I$PREFIX/include" \
      --extra-ldflags="-L$PREFIX/lib $PAGE_FLAGS" \
      --extra-libs="-lm -lz"
    make -j"$JOBS"
    make install )
}

copy_binaries() {
  say "packaging $ABI"
  local out=$ROOT/app/src/main/jniLibs/$ABI
  mkdir -p "$out"
  for b in ffmpeg ffprobe; do
    "$STRIP" --strip-unneeded "$PREFIX/bin/$b"
    cp "$PREFIX/bin/$b" "$out/lib$b.so"
  done
  # Fail loudly if a .so is not 16 KB aligned. The check reads the PT_LOAD program headers, because
  # linking with max-page-size alone can still leave a segment aligned to 4 KB.
  python3 "$ROOT/scripts/check-alignment.py" "$out"
}

sizes() {
  say "component sizes for $ABI"
  {
    echo "abi $ABI"
    for lib in libavcodec.a libavformat.a libavfilter.a libavutil.a libswscale.a libswresample.a \
               libass.a libharfbuzz.a libfreetype.a libfontconfig.a libfribidi.a \
               libx264.a libexpat.a libmp3lame.a libopus.a libvorbis.a libvorbisenc.a libogg.a libvpx.a; do
      f=$(find "$PREFIX/lib" -maxdepth 1 -name "$lib" | head -1)
      [ -n "$f" ] && printf '  %-18s %8.2f MB\n' "$lib" "$(stat -c%s "$f" | awk '{print $1/1048576}')"
    done
    printf '  %-18s %8.2f MB\n' "libffmpeg.so" "$(stat -c%s "$ROOT/app/src/main/jniLibs/$ABI/libffmpeg.so" | awk '{print $1/1048576}')"
    printf '  %-18s %8.2f MB\n' "libffprobe.so" "$(stat -c%s "$ROOT/app/src/main/jniLibs/$ABI/libffprobe.so" | awk '{print $1/1048576}')"
  } | tee -a "$ROOT/build/sizes.txt"
}

main() {
  say "NDK $NDK"
  for ABI in $ABIS; do
    SRC=$WORK/src-$ABI
    mkdir -p "$SRC"
    abi_env "$ABI"
    say "abi $ABI  triple $TRIPLE  api $ANDROID_API"
    build_freetype
    build_expat
    build_fontconfig
    build_harfbuzz
    build_fribidi
    build_libass
    build_x264
    build_lame
    build_libogg
    build_libvorbis
    build_libopus
    build_libvpx
    build_ffmpeg
    copy_binaries
    sizes
  done
  say "done"
}

main "$@"
