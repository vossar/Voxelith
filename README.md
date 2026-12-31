# Voxelith Launcher

English | [Русский](README_RU.md) | [Українська](README.uk.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Bahasa Indonesia](README.id.md) | [Tiếng Việt](README.vi.md) | [हिन्दी](README.hi.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md)


[![Downloads](https://img.shields.io/github/downloads/vossar/VoxelithLauncher/total)](https://github.com/vossar/VoxelithLauncher/releases)
![Gradle](https://img.shields.io/badge/Gradle-9.9.4-02303A?logo=gradle&logoColor=white)
![Commit activity](https://img.shields.io/github/commit-activity/m/vossar/VoxelithLauncher)
![Architecture](https://img.shields.io/badge/arch-arm64--v8a-blue)
[![Telegram](https://img.shields.io/badge/Telegram-voxelithmc-26A5E4?logo=telegram&logoColor=white)](https://t.me/voxelithmc)

Minecraft: Java Edition launcher for Android.

![Voxelith Launcher](docs/screenshot.jpg)

**Early alpha:** unfinished features and unknown bugs. Back up your worlds. Adreno GPUs are untested.

## Features

- Vanilla, Fabric, Forge, NeoForge and OptiFine; mods, resource packs, shaders and modpacks from Modrinth and CurseForge
- Modpack import (CurseForge, Modrinth, MultiMC, MCBBS) and export (MCBBS, Modrinth, CurseForge)
- GL4ES and Zink renderers, Vulkan driver import
- Touch controls with a layout editor, gamepad settings
- Offline accounts, English and Russian interface

## Requirements

- Android 8.0 (API 26) or newer
- 64-bit ARM device (arm64-v8a)

## Getting started

1. Install the APK.
2. Add an offline account.
3. Open **download**, pick a Minecraft version or a modpack and install it.
4. Select the build and press **launch**.

If the game crashes, open the build's **config → Overview → launch log** and attach the log to your report.

## Build from source

You need JDK 17, Gradle and the Android SDK with platform 37 (`compileSdk 37`, `targetSdk 34`, `minSdk 26`).

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Release builds need your own signing key, see `signingConfigs` in `app/build.gradle`.

## Services used

Mojang version manifest, Modrinth API, CurseForge data through the MCIM mirror, mclo.gs for sharing logs.

## Contact
Bugs: [Issues](https://github.com/vossar/VoxelithLauncher/issues) (add device, Minecraft version, renderer and log).
Email: voxelithmc@gmail.com
Telegram: https://t.me/voxelithmc

## License and credits
GPL-3.0, see [LICENSE](LICENSE). Includes code from ZalithLauncher 2; not affiliated with its authors, Mojang or Microsoft.
Third-party components: [NOTICE.md](NOTICE.md), [SOURCES.md](SOURCES.md).

---
Keywords: Minecraft Java on Android, MC launcher for phone and tablet, mod loader, modpacks, shaders, resource packs, offline account, touch controls.
