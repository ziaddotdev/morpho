#!/usr/bin/env bash
# Cross-compile FFmpeg 9.1 (GPL) for Android with libass, HarfBuzz, FriBidi,
# FreeType, fontconfig, x264 and x265, and emit the ffmpeg/ffprobe binaries
# as lib*.so files ready for app/src/main/jniLibs.
#
# Run on Linux (CI runner or a workstation) with the Android NDK installed.
#   ANDROID_NDK_HOME=/path/to/android-ndk-r27c ./scripts/build-ffmpeg.sh
#
# Output:
#   app/src/main/jniLibs/<abi>/libffmpeg.so
#   app/src/main/jniLibs/<abi>/libffprobe.so
#   build/sizes.txt      (stripped bytes per component per ABI)
#
# NOT VERIFIED BY A COMPILE YET. Written to run on a runner; the first run will
# almost certainly need one or two flag fixes, most likely in x265 on armv7.
set -euo pipefail

# ---------------------------------------------------------------- pinned versions
FFMPEG_VERSION=${FFMPEG_VERSION:-9.1}          # released 20 Nov 2026
FREETYPE_VERSION=${FREETYPE_VERSION:-2.13.3}
EXPAT_VERSION=${EXPAT_VERSION:-2.6.4}
FONTCONFIG_VERSION=${FONTCONFIG_VERSION:-2.15.0}
HARFBUZZ_VERSION=${HARFBUZZ_VERSION:-10.1.0}
FRIBIDI_VERSION=${FRIBIDI_VERSION:-1.0.16}
LIBASS_VERSION=${LIBASS_VERSION:-0.17.5}       # confirmed current (June 2026)
X265_VERSION=${X265_VERSION:-4.1}
X264_COMMIT=${X264_COMMIT:-}                   # empty = tip of stable branch
ANDROID_API=${ANDROID_API:-24}
ABIS=${ABIS:-"arm64-v8a armeabi-v7a"}
NDK=${ANDROID_NDK_HOME:?set ANDROID_NDK_HOME to the NDK r27c path}
JOBS=${JOBS:-$(nproc)}

ROOT=$(cd "$(dirname "$0")/.." && pwd)
WORK=${WORK:-$ROOT/build/ffmpeg-android}
SRC=$WORK/src
PREFIX_ROOT=$WORK/prefix
mkdir -p "$SRC" "$PREFIX_ROOT"

# 16 KB page alignment: mandatory for new Play uploads since Nov 2025.
PAGE_FLAGS="-Wl,-z,max-page-size=16384"
COMMON_CFLAGS="-O3 -fPIC -DANDROID -D__ANDROID_API__=$ANDROID_API"

say() { printf '\n=== %s\n' "$*"; }

fetch() { # fetch <url> <tarball-name>
  local url=$1 out=$2
  [ -f "$SRC/$out" ] || curl -fsSL --retry 3 -o "$SRC/$out" "$url"
}

untar() { # untar <tarball> <dir>
  local t=$1 d=$2
  [ -d "$SRC/$d" ] || tar -xf "$SRC/$t" -C "$SRC"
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
  ( cd "$SRC/fontconfig-$FONTCONFIG_VERSION"
    PKG_CONFIG_PATH=$PREFIX/lib/pkgconfig ./configure --host=$TRIPLE --prefix=$PREFIX \
      --enable-static --disable-shared --disable-docs --disable-nls \
      --with-expat=$PREFIX --with-freetype=$PREFIX \
      CC="$CC" AR="$AR" RANLIB="$RANLIB" \
      CFLAGS="$COMMON_CFLAGS $ABI_FLAGS" LDFLAGS="$PAGE_FLAGS"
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

build_x265() {
  say "x265 $X265_VERSION"
  fetch "https://bitbucket.org/multicoreware/x265_git/get/$X265_VERSION.tar.gz" "x265.tar.gz"
  [ -d "$SRC/x265-$X265_VERSION" ] || tar -xf "$SRC/x265.tar.gz" -C "$SRC"
  local dir
  dir=$(find "$SRC" -maxdepth 1 -type d -name 'multicoreware-x265_git-*' | head -1)
  [ -n "$dir" ] || { echo "x265 source dir not found"; exit 1; }
  # x265's armv7 assembly does not build against the NDK's clang for 32-bit ARM, so it is off for
  # that ABI only. arm64 keeps its assembly.
  local assembly=ON
  [ "$ABI" = "armeabi-v7a" ] && assembly=OFF
  if [ "$assembly" = "ON" ]; then
    # x265 4.1 asks the assembler for -mcpu=armv8-a. That is an architecture name, not a CPU, and
    # the NDK's clang refuses it for aarch64 ("unknown target CPU 'armv8-a'"). -march is the flag
    # clang wants for an architecture. Scoped to this source tree, after extraction.
    grep -rl -- '-mcpu=armv8-a' "$dir" 2>/dev/null | while read -r f; do
      sed -i 's/-mcpu=armv8-a/-march=armv8-a/g' "$f"
    done || true
  fi
  cmake -S "$dir/source" -B "$dir/build-$ABI" \
    -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$ABI" -DANDROID_PLATFORM="android-$ANDROID_API" \
    -DCMAKE_INSTALL_PREFIX="$PREFIX" -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_ASM_COMPILER="$CC" -DCMAKE_ASM_FLAGS="-march=armv8-a" \
    -DENABLE_SHARED=OFF -DENABLE_CLI=OFF -DENABLE_ASSEMBLY=$assembly \
    -DHIGH_BIT_DEPTH=OFF -DENABLE_PIC=ON \
    -DCMAKE_C_FLAGS="$COMMON_CFLAGS" -DCMAKE_CXX_FLAGS="$COMMON_CFLAGS"
  cmake --build "$dir/build-$ABI" -j"$JOBS"
  cmake --install "$dir/build-$ABI"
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
      --enable-libx264 --enable-libx265 \
      --enable-libass --enable-libfreetype --enable-libfontconfig \
      --enable-libharfbuzz --enable-libfribidi \
      --enable-ffmpeg --enable-ffprobe --disable-ffplay \
      --disable-doc --disable-debug --disable-network \
      --disable-mediacodec --disable-vulkan \
      --enable-static --disable-shared \
      --extra-cflags="$COMMON_CFLAGS $ABI_FLAGS" \
      --extra-ldflags="$PAGE_FLAGS" \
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
               libx264.a libx265.a libexpat.a; do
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
    abi_env "$ABI"
    say "abi $ABI  triple $TRIPLE  api $ANDROID_API"
    build_freetype
    build_expat
    build_fontconfig
    build_harfbuzz
    build_fribidi
    build_libass
    build_x264
    build_x265
    build_ffmpeg
    copy_binaries
    sizes
  done
  say "done"
}

main "$@"
