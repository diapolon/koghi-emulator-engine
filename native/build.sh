#!/usr/bin/env bash
# Scarica alle versioni fissate e compila per Android SDL, i core e il motore.
# Uso: NDK=/percorso/ndk native/build.sh arm64-v8a     Risultato: native/out/<abi>/*.so
set -euo pipefail
cd "$(dirname "$0")"
ABI=${1:-arm64-v8a}; : "${NDK:?indicare NDK}"
T=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin
SRC=$PWD/src; W=$PWD/build/$ABI; O=$PWD/out/$ABI; J=$(nproc)
mkdir -p "$SRC" "$W/stub" "$O"
case $ABI in
  arm64-v8a) TR=aarch64-linux-android26; OPT="-O2 -march=armv8-a+crc+simd -mtune=cortex-a73" ;;
  x86_64) TR=x86_64-linux-android26; OPT=-O2 ;;
  *) echo "abi non prevista: $ABI"; exit 1 ;;
esac
CC=$T/$TR-clang; CXX=$T/$TR-clang++
PAGE=-Wl,-z,max-page-size=16384   # Android 15 usa anche pagine da 16 KB

get() { # nome indirizzo commit
  [ -e "$SRC/$1/.ok" ] && return
  rm -rf "${SRC:?}/$1"; git init -q "$SRC/$1"
  if [ ${#3} = 12 ]; then git -C "$SRC/$1" fetch -q --filter=blob:none "$2" "+refs/heads/*:refs/remotes/o/*"; git -C "$SRC/$1" remote add o "$2"; git -C "$SRC/$1" config remote.o.promisor true; git -C "$SRC/$1" config remote.o.partialclonefilter blob:none; git -C "$SRC/$1" checkout -q "$3"; touch "$SRC/$1/.ok"; return; fi
  git -C "$SRC/$1" fetch -q --depth 1 "$2" "$3"; git -C "$SRC/$1" checkout -q FETCH_HEAD
  [ -z "${4:-}" ] || git -C "$SRC/$1" submodule update -q --init --depth 1 $4
  touch "$SRC/$1/.ok"
}
L=https://github.com/libretro; S=https://github.com/libsdl-org
get sdl $S/SDL release-2.30.11
get sdl_image $S/SDL_image release-2.8.4
get sdl_ttf $S/SDL_ttf release-2.24.0 external/freetype
get fceumm $L/libretro-fceumm e0f3086a8104f8fbbe49a2615b10401504a9533f
get gambatte $L/gambatte-libretro 77f2567d718b8973d02caa2daa8dce4953faf811
get mgba $L/mgba 7a12d6d4b9acb14c0ae62c9166b6a2f3d08007f6
get mednafen_pce_fast $L/beetle-pce-fast-libretro 2de1ce1c3f237b161c126c54ba407990bb86d1e9
get pcsx_rearmed $L/pcsx_rearmed 7b0e8f8fadfbce3d170d195b9d9eecaabfa08c8e "--recursive"
get snes9x $L/snes9x fae2fea08f74180759ef540ee94259213f503480
get genesis_plus_gx $L/Genesis-Plus-GX b9c2316441978d4015ba30e9a95d9b0e6f8ee981
get fbneo $L/FBNeo d15071abf14191eebb4a5d7c7147398edcf237c8
get mame2003_plus $L/mame2003-plus-libretro d41198a39d3325cbab613a21e8226f6c94b90059
get stella2014 $L/stella2014-libretro 7d1361e407e6
get prosystem $L/prosystem-libretro 8a88014287c7
get handy $L/libretro-handy bc55d462f0b2
get mednafen_wswan $L/beetle-wswan-libretro 4b01295838ea
get mednafen_vb $L/beetle-vb-libretro d5ae54c8e23b
get mednafen_ngp $L/beetle-ngp-libretro a50d5ac288a8
get gearcoleco https://github.com/drhelius/Gearcoleco 2805e70fd56c
get pokemini $L/PokeMini 132111b76343
get freeintv $L/FreeIntv ef3e0fe322be
get fuse $L/fuse-libretro e997e2bc32c8
get bluemsx $L/blueMSX-libretro e3086eb5d36d
get vice_x64 $L/vice-libretro 76cde0b2cc4e
get puae $L/libretro-uae cf9ae8b26fdb9a8c81f49cb4cc2345df9e758c53
get dosbox_pure $L/dosbox-pure e39497e7c2a32c67c26e6598dd14f6d58c384bfd
get scummvm https://github.com/scummvm/scummvm 7d2709da5136866589f7602f5f5a7b17de03420e   # 2026.4.0
get scummvm/backends/platform/libretro/deps/libretro-deps $L/libretro-deps bab7d258c451c0e7cba4b6a79f1b062c13efff38
get scummvm/backends/platform/libretro/deps/libretro-common $L/libretro-common 879c8d507b0b52e77e27d759239c2b5df1e26dfd

# ---- librerie
P=$W/prefix
CM=(-G Ninja -DCMAKE_TOOLCHAIN_FILE="$NDK/build/cmake/android.toolchain.cmake" -DANDROID_ABI="$ABI" -DANDROID_PLATFORM=android-26
    -DCMAKE_BUILD_TYPE=Release -DCMAKE_INSTALL_PREFIX="$P" -DCMAKE_PREFIX_PATH="$P" -DCMAKE_FIND_ROOT_PATH="$P" -DCMAKE_SHARED_LINKER_FLAGS="$PAGE -Wl,--no-undefined")
lib() { n=$1; shift; [ -e "$W/$n.ok" ] && return; cmake -S "$SRC/$n" -B "$W/$n" "${CM[@]}" "$@" > "$W/$n.log" 2>&1; ninja -C "$W/$n" install >> "$W/$n.log" 2>&1; touch "$W/$n.ok"; echo "ok $n"; }
lib sdl -DSDL_STATIC=OFF -DSDL_TEST=OFF
lib sdl_ttf -DBUILD_SHARED_LIBS=OFF -DSDL2TTF_VENDORED=ON -DSDL2TTF_HARFBUZZ=OFF -DSDL2TTF_SAMPLES=OFF
lib sdl_image -DBUILD_SHARED_LIBS=OFF -DSDL2IMAGE_VENDORED=OFF -DSDL2IMAGE_BACKEND_STB=ON -DSDL2IMAGE_AVIF=OFF -DSDL2IMAGE_JXL=OFF -DSDL2IMAGE_TIF=OFF -DSDL2IMAGE_WEBP=OFF -DSDL2IMAGE_SAMPLES=OFF
"$T/llvm-strip" -o "$O/libSDL2.so" "$P/lib/libSDL2.so"

# ---- core: nome, cartella del makefile, makefile, opzioni
"$T/llvm-ar" rc "$W/stub/librt.a"; "$T/llvm-ar" rc "$W/stub/libpthread.a"   # su Android sono dentro la libc
core() {
  n=$1; sub=$2; mkf=$3; shift 3; [ -e "$O/lib${n}_libretro.so" ] && return
  rm -rf "${W:?}/$n"; cp -r "$SRC/$n" "$W/$n"
  [ "$n" != vice_x64 ] || python3 openroms/header.py openroms "$W/$n/include/embedded/openroms.h"
  for x in patches/"$n"-*.patch; do [ ! -e "$x" ] || patch -s -p1 -d "$W/$n" < "$x"; done
  (cd "$W/$n/$sub"; CFLAGS="$OPT -fPIC -w" CXXFLAGS="$OPT -fPIC -w" LDFLAGS="-L$W/stub -static-libstdc++ -lm -Wl,--no-undefined $PAGE" \
    make -f "$mkf" CC="$CC -Wno-incompatible-function-pointer-types -Wno-implicit-function-declaration -Wno-int-conversion" CXX="$CXX" CC_AS="$CC" AS="$CC" LD="$CXX" AR="$T/llvm-ar" RANLIB="$T/llvm-ranlib" STRIP="$T/llvm-strip" -j"$J" "$@") > "$W/$n.log" 2>&1 \
    || { grep -E 'error|undefined' "$W/$n.log" | head; exit 1; }
  "$T/llvm-strip" -o "$O/lib${n}_libretro.so" "$(find "$W/$n" -name '*_libretro.so' | head -1)"; echo "ok $n"
}
core gambatte . Makefile.libretro platform=unix
core fceumm . Makefile.libretro platform=unix
core genesis_plus_gx . Makefile.libretro platform=unix
core snes9x libretro Makefile platform=unix
core mednafen_pce_fast . Makefile platform=unix
if [ "$ABI" = arm64-v8a ]; then core pcsx_rearmed . Makefile.libretro platform=unix HAVE_PHYSICAL_CDROM=0 ARCH=aarch64 DYNAREC=ari64 HAVE_NEON_GPU=0 HAVE_NEON_ASM=0 BUILTIN_GPU=unai
else core pcsx_rearmed . Makefile.libretro platform=unix HAVE_PHYSICAL_CDROM=0 ARCH=x86_64 DYNAREC=0; fi
core stella2014 . Makefile platform=unix
core prosystem . Makefile platform=unix
core handy . Makefile platform=unix
core mednafen_wswan . Makefile platform=unix
core mednafen_vb . Makefile platform=unix
core mednafen_ngp . Makefile platform=unix
core gearcoleco platforms/libretro Makefile platform=unix
core pokemini . Makefile.libretro platform=unix
core freeintv . Makefile platform=unix
core fuse . Makefile platform=unix
core bluemsx . Makefile platform=unix
core vice_x64 . Makefile platform=unix EMUTYPE=x64
core puae . Makefile platform=unix
core dosbox_pure . Makefile platform=unix CPUFLAGS="-DPAGESIZE=16384 $OPT" LDLIBS="-L$W/stub -lpthread -lm -static-libstdc++ -Wl,--no-undefined $PAGE"
# ScummVM: i motori "lite" scelti da ScummVM stesso per i dispositivi piu' lenti, senza OpenGL. Ci vuole molto; dopo un'interruzione riprende.
if [ ! -e "$O/libscummvm_libretro.so" ]; then
  [ -e "$W/scummvm/.ok" ] || { rm -rf "${W:?}/scummvm"; cp -r "$SRC/scummvm" "$W/scummvm"; for x in patches/scummvm-*.patch; do patch -s -p1 -d "$W/scummvm" < "$x"; done; }
  SV=(platform=unix LITE=1 HAVE_OPENGL=0 DEBUG_ALLOW_DIRTY_SUBMODULES=1 CC="$CC $OPT -fPIC -w" CXX="$CXX $OPT -fPIC -w" LD="$CXX -L$W/stub -static-libstdc++ -Wl,--no-undefined $PAGE" AR="$T/llvm-ar cr" RANLIB="$T/llvm-ranlib" STRIP="$T/llvm-strip")
  make -C "$W/scummvm/backends/platform/libretro" -j"$J" "${SV[@]}" > "$W/scummvm.log" 2>&1 || { grep -E 'error|undefined' "$W/scummvm.log" | head; exit 1; }
  make -C "$W/scummvm/backends/platform/libretro" "${SV[@]}" datafiles >> "$W/scummvm.log" 2>&1
  cp "$W/scummvm/backends/platform/libretro/scummvm.zip" "$O/../scummvm.zip"
  "$T/llvm-strip" -o "$O/libscummvm_libretro.so" "$W/scummvm/backends/platform/libretro/scummvm_libretro.so"; echo "ok scummvm"
fi
core mame2003_plus . Makefile platform=unix
core fbneo src/burner/libretro Makefile platform=unix
if [ ! -e "$O/libmgba_libretro.so" ]; then
  OFF=(); for x in ZLIB MINIZIP PNG LIBZIP SQLITE3 ELF LUA JSON_C FREETYPE LZMA FFMPEG EDITLINE DISCORD_RPC EPOXY; do OFF+=("-DUSE_$x=OFF"); done
  cmake -S "$SRC/mgba" -B "$W/mgba" "${CM[@]}" -DLIBMGBA_ONLY=ON -DBUILD_LIBRETRO=ON -DLIBRETRO_STATIC=OFF -DBUILD_SHARED=OFF -DBUILD_STATIC=OFF "${OFF[@]}" > "$W/mgba.log" 2>&1
  ninja -C "$W/mgba" mgba_libretro >> "$W/mgba.log" 2>&1
  "$T/llvm-strip" -o "$O/libmgba_libretro.so" "$(find "$W/mgba" -name '*mgba_libretro*.so' | head -1)"; echo "ok mgba"
fi

# ---- motore
"$CC" -w -std=gnu11 $OPT -fPIC -shared -s -Wl,-soname,libmain.so -Wl,--no-undefined $PAGE -D_GNU_SOURCE -DARCADE_VERSION='"android"' -DUPDATE_DEFAULT_URL='""' \
  -include android.h -I"$P/include" -I"$P/include/SDL2" -Imosaik/runner -o "$O/libmain.so" engine.c \
  mosaik/common/{ui,json,settings,lang,filters,platform,wifi,bt}.c mosaik/runner/{glshader,romzip,gamecfg}.c \
  -L"$P/lib" -lSDL2_ttf -lSDL2_image -lfreetype -lSDL2 -lz -lm -ldl -llog -lGLESv2
ls -l "$O"
