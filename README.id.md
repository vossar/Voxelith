# Voxelith Launcher

[English](README.md) | [Русский](README_RU.md) | [Українська](README.uk.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | Bahasa Indonesia | [Tiếng Việt](README.vi.md) | [हिन्दी](README.hi.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md)

Launcher Minecraft: Java Edition untuk Android.

[![Downloads](https://img.shields.io/github/downloads/vossar/VoxelithLauncher/total)](https://github.com/vossar/VoxelithLauncher/releases)
![Gradle](https://img.shields.io/badge/Gradle-9.9.4-02303A?logo=gradle&logoColor=white)
![Commit activity](https://img.shields.io/github/commit-activity/m/vossar/VoxelithLauncher)
![Architecture](https://img.shields.io/badge/arch-arm64--v8a-blue)
[![Telegram](https://img.shields.io/badge/Telegram-voxelithmc-26A5E4?logo=telegram&logoColor=white)](https://t.me/voxelithmc)
![Voxelith Launcher](docs/screenshot.jpg)

> Alpha awal: masih ada bagian yang belum selesai dan bug yang belum diketahui. Cadangkan dunia Anda. GPU Adreno belum diuji.

## Fitur

- Vanilla, Fabric, Forge, NeoForge, dan OptiFine; mod, paket sumber daya, shader, dan modpack dari Modrinth dan CurseForge
- Impor modpack (CurseForge, Modrinth, MultiMC, MCBBS) dan ekspor (MCBBS, Modrinth, CurseForge)
- Renderer GL4ES dan Zink, impor driver Vulkan
- Kontrol sentuh dengan editor tata letak, pengaturan gamepad
- Akun offline, antarmuka dalam berbagai bahasa

## Persyaratan

- Android 8.0 (API 26) atau lebih baru
- ARM 64-bit (arm64-v8a)

## Peluncuran pertama

1. Pasang APK.
2. Tambahkan akun offline.
3. Buka **download**, pilih versi Minecraft atau modpack, lalu pasang.
4. Pilih build dan tekan **launch**.

Jika game crash, buka **config → Overview → launch log** dan lampirkan log pada laporan bug.

## Membangun dari sumber

Perlu JDK 17, Gradle, dan Android SDK dengan platform 37 (`compileSdk 37`, `targetSdk 34`, `minSdk 26`).

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

APK ada di `app/build/outputs/apk/debug/app-debug.apk`. Untuk build release diperlukan kunci tanda tangan sendiri, lihat `signingConfigs` di `app/build.gradle`.

## Layanan yang digunakan

Daftar versi Mojang, API Modrinth, data CurseForge lewat mirror MCIM, mclo.gs untuk mengirim log.

## Kontak

Laporkan bug di [Issues](https://github.com/vossar/VoxelithLauncher/issues): sebutkan perangkat, versi Minecraft, dan renderer, serta lampirkan log.
Email: voxelithmc@gmail.com · Telegram: https://t.me/voxelithmc

## Lisensi

GPL-3.0, lihat [LICENSE](LICENSE). Berisi kode ZalithLauncher 2; proyek ini tidak berafiliasi dengan pembuatnya, Mojang, atau Microsoft. Komponen pihak ketiga: [NOTICE.md](NOTICE.md), [SOURCES.md](SOURCES.md).
