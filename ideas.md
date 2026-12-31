# Ideas

## Bionic apksim and Skiko on Termux

Assessment: 2026-12-31.

- **Skiko bionic**: medium native build job. Independent of apksim. Unlocks `--desktop`, desk-clock/screensaver, `--host-status-bar`, Compose controls/remote windows.
- **apksim bionic**: real port. Requires forking apksim and rebuilding the Robolectric/native runtime pieces. Large. Full parity is weeks-to-months, not a config flip.

### Skiko

Blocker today: all shipped Skiko natives are glibc only. `libskiko-linux-arm64.so` 0.156.1 needs:

- `libGL.so.1`, `libEGL.so.1`, `libX11.so.6`, `libfontconfig.so.1`
- `libstdc++.so.6`, `libc.so.6`, `ld-linux-aarch64.so.1`

Upstream Maven has no Linux/bionic AWT Skiko artifact. Its Android target is KMP/Android rendering, not AWT/desktop.

What Termux already has:

- clang 21 targeting `aarch64-unknown-linux-android24`, cmake, ninja, gn
- X11, fontconfig, freetype, Mesa EGL/GL, headers, Xvfb
- Termux JDK AWT X11 (`libawt_xawt.so` works; `os.name=Linux`, `os.arch=aarch64`)
- `/system/fonts` readable
- Skiko property `-Dskiko.library.path=<dir>` can point at a custom `.so` without changing Java code, if version/ABI matches 0.156.1 and library filename matches `libskiko-linux-arm64.so`

Work:

1. Build Skiko native for bionic arm64 from Skia + Skiko C++ AWT glue using Termux clang/sysroot.
2. Link Termux X11/fontconfig/EGL/GL and `libc++_shared` instead of glibc `libstdc++.so.6`.
3. Add/fork Skiko build target for Linux-bionic AWT; start with software renderer (`SKIKO_RENDER_API=SOFTWARE`) to reduce GL risk.
4. Test Compose Desktop window, capture, Xvfb/Termux:X11, fontconfig fonts.
5. CLI wiring: detect bionic, set `skiko.library.path`, drop the current early bionic errors.

Main risk: Skia/Skiko build system has no bionic AWT target; AWT/JBR assumptions and GL path need testing. Estimate: days for a build spike, ~1-2 weeks for working Compose Desktop with software fallback.

### apksim

Blocker today: pinned `linux-2026.12.30.2` arm64 tarball is 424 MB with bundled Temurin 24 JRE and needs glibc 2.38. No bionic asset.

What helps:

- apksim Java jars and launcher client are portable bytecode; reuse upstream build. Rebuild only if needed.
- Termux has JDK 25 (`$PREFIX/lib/jvm/java-25-openjdk`); apksim targets Java 22 and runs on JDK 25. JDK 25 cannot build apksim's AOT startup cache, so leave `--train`/cache off initially. JDK 24 is not in the main Termux repo.
- Bionic Robolectric runtime exists for SDK 36/37 from `GeneralKaos666/robolectric-native-arm64` releases (`bionic-runtime-sdk36/37-v1`), already used by `lib-robolectric-bionic`. Must match apksim's AOSP/Robolectric jar version; apksim uses API 37, so SDK 37 is the candidate.

Work:

1. Replace/rebuild glibc native libs for bionic arm64:
   - `libandroid_runtime.so` — existing bionic SDK 37 build, verify jar/version match.
   - `librobolectric-nativeruntime.so` — glibc in `nativeruntime-dist-compat`; needs bionic build or prove not loaded on SDK 37 path.
   - apksim JNI: `libelfloader.so` plus bionic shim (`bionic_linux.c`, `bionic_libc.c`, signals/FTS/wchar), `librawslot.so`, `libheaptrim.so`, `libdevicepaths.so`, `libexpatparser.so`, `libstandby.so`, `apksim-client`.
   - `libvtdecoder.so`/`libsimaudio.so`: static FFmpeg cross-build for bionic arm64.
   - Optional serve encoders: libopenh264/libvpx/libopus for bionic.
   - WebView: WebKitGTK unavailable on Termux. Skip; apps needing WebView stay blank/unsupported.
2. Biggest risk is `libelfloader.so`: designed to run bionic Android app libraries on a glibc host using a bionic shim and glibc interposition. On a bionic host the host libc is already bionic, but its ELF isolation, TLS/raw-slot handling, symbol wrapping, signals and linker assumptions need a new bionic-host path. Not a simple recompile.
3. Patch build/launcher for Termux: bionic clang flags, no bundled JRE, `APKSIM_JAVA` → JDK 25, Termux state dirs, Mesa surfaceless EGL, tzdata/expat from Termux.
4. Package as e.g. `apksim-fork-...-android-arm64` asset. CLI work is small once asset exists: add build to `AgloseInstall.BUILDS` with sha, give bionic a platform token in `HostNatives.currentPlatformToken()` (currently null), allow bionic in `AgloseLaunch` default-backend choice, remove `compare` early failure.
5. Test: Compose sample, control protocol, frames/screenshots/input, native-lib APK through ELF loader, wear/watch, media; then serve/beam parity.

Estimate:

- Minimal headless apksim subset for CLI (launch, control protocol, frames, input, basic apps): maybe a few weeks of focused fork work if SDK 37 runtime and simple loader path cooperate.
- Full apksim parity incl. native ELF loader, media, serve/beam: weeks-to-months upstream-level port.
- CLI integration after a release exists: days.

Recommend order: do Skiko first — smaller, self-contained, immediate CLI window wins. Treat apksim bionic as a separate fork/upstream project, not a CLI patch.
