# Sources of bundled binaries

## Upstream projects
- https://github.com/ZalithLauncher/ZalithLauncher2 (release 2.9.3)
- https://github.com/PojavLauncherTeam/PojavLauncher
- https://github.com/burningtnt/Terracotta (libterracotta.so, exact version not yet confirmed)
- https://github.com/BZLZHH/NG-GL4ES
- https://github.com/kcat/openal-soft (log reports 1.25.2-e2bb0e8)

- ZalithLauncher2: local reference checkout at commit a82ffd63b77cac3803132b953c574f49bc32d793
- PojavLauncher: local reference checkout at commit b12ad048157b3aa255d078c235dd4571e1900309

## Java runtimes (OpenJDK)
- jre17-android-arm64.tar.xz: version 17.0.21.1, build SOURCE .:git:10ebaa9a96d1+
- jre21-android-arm64.tar.xz: version 21.0.13.1, build SOURCE .:git:7a7090bd432d+
- jre25-android-arm64.tar.xz: version 25.0.5.1, build SOURCE .:git:d748fac9683a+
- jre8-android-arm64.tar.xz: version 1.8.0_482, build SOURCE .:git:cea3cd4c1d7a+

Own native code and build scripts: tools/native/.
libc++_shared.so was taken from Termux.

## Native bridge
Built by tools/native/build_bridge.py from ZalithLauncher2 jni sources (commit a82ffd63b,
cloned to reference-sources/ZalithLauncher2) plus tools/native/zlbridge_shim.c and vx_loghook.c.
Needs NDK 25.2.9519653 sysroot, Termux clang and ByteHook unpacked in ~/vxbh.
- libpojavexec.so: identical to a rebuild
- libpojavexec_awt.so: identical to a rebuild
- libexithook.so: identical to a rebuild
- libdriver_helper.so: identical to a rebuild
- liblinkerhook.so: identical to a rebuild
- libvxlog.so: source tools/native/vxlog.c, build command not recorded

## Other origins
- lwjgl/3.3.3/lwjgl-3.3.3-merged-modules.jar: includes jsound and GLFW classes not in the 2.9.3 APK, sources in ZalithLauncher2 commit ed872ebf (unmodified checkout), LWJGL/3.3.3; 27 of 672 entries differ from the 2.9.3 APK
- lwjgl/3.4.1/lwjgl-3.4.1-merged-modules.jar: includes jsound and GLFW classes not in the 2.9.3 APK, jsound sources presumably ZalithLauncher2 LWJGL/shared at ed872ebf, build not verified/3.4.1; 26 of 1166 entries differ from the 2.9.3 APK
- libc++_shared.so: LLVM libc++ (https://libcxx.llvm.org), from Termux; identical to the installed Termux libc++ 30
- libterracotta.so: taken from ZalithLauncher2, last changed there in: 95376ae5f 2026-03-08 feat(Terracotta): 支持自定义服务器节点
- MioLibPatcher.jar: https://github.com/ShirosakiMio/MioLibPatcher (license: none stated; exact commit unknown), bundles javassist 3.29.2-GA
- libawt_xawt.so: source jni/awt_xawt in ZalithLauncher2 and PojavLauncher; build command not recorded
- OpenJDK build scripts, probable: https://github.com/ZalithLauncher/Android_OpenJDK_Build (not confirmed for these builds)

## Open items
- OpenJDK build repository URL
- Terracotta exact version
- MioLibPatcher.jar license: asked in https://github.com/ShirosakiMio/MioLibPatcher/issues/13
- caciocavallo source and license
- every UNCONFIRMED row below

## Files
| file | sha256 (first 16) | origin |
|---|---|---|
| assets/components/cacio8/ResConfHack.jar | 9b9e0df90d3555df | ZalithLauncher2 2.9.3 APK: assets/components/caciocavallo/ResConfHack.jar |
| assets/components/cacio8/cacio-androidnw-1.10-SNAPSHOT.jar | 6d7ff7a7c80f4a44 | ZalithLauncher2 2.9.3 APK: assets/components/caciocavallo/cacio-androidnw-1.10-SNAPSHOT.jar |
| assets/components/cacio8/cacio-shared-1.10-SNAPSHOT.jar | 13c8021c04d471ba | ZalithLauncher2 2.9.3 APK: assets/components/caciocavallo/cacio-shared-1.10-SNAPSHOT.jar |
| assets/components/launcher/MioLibPatcher.jar | 00204c3ee79452b9 | UNCONFIRMED |
| assets/lwjgl/3.3.3/lwjgl-3.3.3-merged-modules.jar | 6a004802d9966cbf | UNCONFIRMED |
| assets/lwjgl/3.3.3/lwjgl-freetype.jar | 5c4e2ff87fa4faf5 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-freetype.jar |
| assets/lwjgl/3.3.3/lwjgl-lwjglx.jar | 7346cb92ce8668c3 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-lwjglx.jar |
| assets/lwjgl/3.3.3/lwjgl-nanovg.jar | a76270407fe11569 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-nanovg.jar |
| assets/lwjgl/3.3.3/lwjgl-openal.jar | 5cba886d84d7fe79 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-openal.jar |
| assets/lwjgl/3.3.3/lwjgl-shaderc.jar | d2fb00df0697c5fa | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-shaderc.jar |
| assets/lwjgl/3.3.3/lwjgl-spvc.jar | e5e5ded01b5fe2f8 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-spvc.jar |
| assets/lwjgl/3.3.3/lwjgl-stb.jar | 7da67c67d9674daf | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-stb.jar |
| assets/lwjgl/3.3.3/lwjgl-tinyfd.jar | a8a07d746a9f5bc1 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-tinyfd.jar |
| assets/lwjgl/3.3.3/lwjgl-vma.jar | 0d97d3dd96031873 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-vma.jar |
| assets/lwjgl/3.3.3/lwjgl-vulkan.jar | e10c2122de8fdfb5 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl-vulkan.jar |
| assets/lwjgl/3.3.3/lwjgl.jar | 4210729d04c0f021 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/lwjgl.jar |
| assets/lwjgl/3.3.3/natives/arm64-v8a/libfreetype.so | e29baaa7677bb069 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/libfreetype.so |
| assets/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl.so | 70e8642abcd11a36 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl.so |
| assets/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_nanovg.so | bdb66cf94262bbd1 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_nanovg.so |
| assets/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_opengl.so | c3b456be14c1dfd3 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_opengl.so |
| assets/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_stb.so | bb289be0e19aa9b9 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_stb.so |
| assets/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_tinyfd.so | 2c58ffc3e7902ae8 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_tinyfd.so |
| assets/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_vma.so | fbb31358b6166cd8 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/liblwjgl_vma.so |
| assets/lwjgl/3.3.3/natives/arm64-v8a/libshaderc.so | 3ea0879da7809ab0 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/libshaderc.so |
| assets/lwjgl/3.4.1/lwjgl-3.4.1-merged-modules.jar | 3279c9c5d0fae26d | UNCONFIRMED |
| assets/lwjgl/3.4.1/lwjgl-freetype.jar | 0e1b952378e75f32 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-freetype.jar |
| assets/lwjgl/3.4.1/lwjgl-lwjglx.jar | 95d791acd7203adc | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-lwjglx.jar |
| assets/lwjgl/3.4.1/lwjgl-nanovg.jar | 68b1bb6ada2e55e6 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-nanovg.jar |
| assets/lwjgl/3.4.1/lwjgl-openal.jar | 1d25e0dbee386de0 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-openal.jar |
| assets/lwjgl/3.4.1/lwjgl-shaderc.jar | 9cf95af1fdaecb31 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-shaderc.jar |
| assets/lwjgl/3.4.1/lwjgl-spng.jar | a6e029c4e0786c7b | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-spng.jar |
| assets/lwjgl/3.4.1/lwjgl-spvc.jar | 961a23d428886e1d | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-spvc.jar |
| assets/lwjgl/3.4.1/lwjgl-stb.jar | d9b3ed4eafb540a0 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-stb.jar |
| assets/lwjgl/3.4.1/lwjgl-tinyfd.jar | e216a96aa59fce6b | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-tinyfd.jar |
| assets/lwjgl/3.4.1/lwjgl-vma.jar | 1f850ed50109b761 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-vma.jar |
| assets/lwjgl/3.4.1/lwjgl-vulkan.jar | a3d7bc99d40b3329 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl-vulkan.jar |
| assets/lwjgl/3.4.1/lwjgl.jar | 63cccf4c59f6e8e6 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/lwjgl.jar |
| assets/lwjgl/3.4.1/natives/arm64-v8a/libfreetype.so | 68638d4ee371a790 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/natives/arm64-v8a/libfreetype.so |
| assets/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl.so | e76694d8a4ce0f99 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl.so |
| assets/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_nanovg.so | 9f640ca57cb787fe | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_nanovg.so |
| assets/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_opengl.so | ccc474a7691bc1b4 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_opengl.so |
| assets/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_spng.so | fc2a68d37bf75425 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_spng.so |
| assets/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_stb.so | adefdf01f6f0ff38 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_stb.so |
| assets/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_tinyfd.so | e3c2b6849c73a8bc | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_tinyfd.so |
| assets/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_vma.so | c7d58d5bff0b5c90 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.4.1/natives/arm64-v8a/liblwjgl_vma.so |
| assets/lwjgl/3.4.1/natives/arm64-v8a/libshaderc.so | 3ea0879da7809ab0 | ZalithLauncher2 2.9.3 APK: assets/app_runtime/lwjgl/3.3.3/natives/arm64-v8a/libshaderc.so |
| assets/renderers/freedreno/libOSMesa_8.so | 4038d4c8d04a0aa4 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libOSMesa_8.so |
| assets/renderers/freedreno/libvulkan_freedreno.so | b2e90b5ad46eaf4e | same file as ZalithLauncher2/ZalithLauncher/src/main/jniLibs/arm64-v8a/libvulkan_freedreno.so |
| assets/renderers/gl4es/libgl4es_114.so | 3dbcc87baae1436f | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libgl4es_114.so |
| assets/renderers/kopper/libEGL_mesa.so | 8fa8b21185a75506 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libEGL_mesa.so |
| assets/renderers/kopper/libcutils.so | 04258bb1ccef8f50 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libcutils.so |
| assets/renderers/kopper/libglapi.so | 4e790174e44ce555 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libglapi.so |
| assets/renderers/kopper/libglxshim.so | de28da7dad5c4437 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libglxshim.so |
| assets/renderers/kopper/libzink_dri.so | 585fbd021a119546 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libzink_dri.so |
| assets/renderers/krypton/libng_gl4es.so | 7fa230a6aabf46d4 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libng_gl4es.so |
| assets/renderers/panfrost/libOSMesa_2300d.so | 738ad12674a36263 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libOSMesa_2300d.so |
| assets/renderers/virgl/libOSMesa_2121.so | 3e37c4b73d597269 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libOSMesa_2121.so |
| assets/renderers/virgl/libvirgl_test_server.so | 90267421ad32d669 | same file as ZalithLauncher2/ZalithLauncher/src/main/jniLibs/arm64-v8a/libvirgl_test_server.so |
| assets/runtimes/jre17-android-arm64.tar.xz | e7cf7135a30dfddc | see Java runtimes |
| assets/runtimes/jre21-android-arm64.tar.xz | 594de729b28fc274 | see Java runtimes |
| assets/runtimes/jre25-android-arm64.tar.xz | 9e5a938c571a72e0 | see Java runtimes |
| assets/runtimes/jre8-android-arm64.tar.xz | 9a59124d9791957d | see Java runtimes |
| jniLibs/arm64-v8a/libEGL_mesa.so | 8fa8b21185a75506 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libEGL_mesa.so |
| jniLibs/arm64-v8a/libSimpleFPEWrapper.so | ecaa3aa79f126db3 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libSimpleFPEWrapper.so |
| jniLibs/arm64-v8a/libawt_xawt.so | fe031b4b09ff2ff8 | UNCONFIRMED |
| jniLibs/arm64-v8a/libbytehook.so | 69c0bbddd47850dd | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libbytehook.so |
| jniLibs/arm64-v8a/libc++_shared.so | 05bef9d3901910c3 | UNCONFIRMED |
| jniLibs/arm64-v8a/libcutils.so | 04258bb1ccef8f50 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libcutils.so |
| jniLibs/arm64-v8a/libdriver_helper.so | bb38c293762df903 | built from source, see Native bridge |
| jniLibs/arm64-v8a/libexithook.so | dd769417bf8c56d8 | built from source, see Native bridge |
| jniLibs/arm64-v8a/libfreetype.so | 9caeec136f7b9974 | same file as PojavLauncher/app_pojavlauncher/src/main/jniLibs/arm64-v8a/libfreetype.so |
| jniLibs/arm64-v8a/libglapi.so | 4e790174e44ce555 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libglapi.so |
| jniLibs/arm64-v8a/libglxshim.so | de28da7dad5c4437 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libglxshim.so |
| jniLibs/arm64-v8a/liblinkerhook.so | 4472f19cec4d2234 | built from source, see Native bridge |
| jniLibs/arm64-v8a/libopenal.so | e9c9171d5832637a | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libopenal.so |
| jniLibs/arm64-v8a/libpojavexec.so | ca34262d0f4b652c | built from source, see Native bridge |
| jniLibs/arm64-v8a/libpojavexec_awt.so | 207b48f04dcb0c2e | built from source, see Native bridge |
| jniLibs/arm64-v8a/libterracotta.so | 0f5de7f7732208ba | same file as ZalithLauncher2/Terracotta/src/main/jniLibs/arm64-v8a/libterracotta.so |
| jniLibs/arm64-v8a/libvulkan_freedreno.so | b2e90b5ad46eaf4e | same file as ZalithLauncher2/ZalithLauncher/src/main/jniLibs/arm64-v8a/libvulkan_freedreno.so |
| jniLibs/arm64-v8a/libvxlog.so | 9bdc820f732db8d4 | UNCONFIRMED |
| jniLibs/arm64-v8a/libzink_dri.so | 585fbd021a119546 | ZalithLauncher2 2.9.3 APK: lib/arm64-v8a/libzink_dri.so |
