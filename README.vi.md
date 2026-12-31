# Voxelith Launcher

[English](README.md) | [Русский](README_RU.md) | [Українська](README.uk.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Bahasa Indonesia](README.id.md) | Tiếng Việt | [हिन्दी](README.hi.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md)

Trình khởi chạy Minecraft: Java Edition cho Android.

[![Downloads](https://img.shields.io/github/downloads/vossar/VoxelithLauncher/total)](https://github.com/vossar/VoxelithLauncher/releases)
![Gradle](https://img.shields.io/badge/Gradle-9.9.4-02303A?logo=gradle&logoColor=white)
![Commit activity](https://img.shields.io/github/commit-activity/m/vossar/VoxelithLauncher)
![Architecture](https://img.shields.io/badge/arch-arm64--v8a-blue)
[![Telegram](https://img.shields.io/badge/Telegram-voxelithmc-26A5E4?logo=telegram&logoColor=white)](https://t.me/voxelithmc)
![Voxelith Launcher](docs/screenshot.jpg)

> Bản alpha sớm: còn phần chưa hoàn thiện và lỗi chưa biết. Hãy sao lưu thế giới của bạn. GPU Adreno chưa được kiểm thử.

## Tính năng

- Vanilla, Fabric, Forge, NeoForge và OptiFine; mod, gói tài nguyên, shader và modpack từ Modrinth và CurseForge
- Nhập modpack (CurseForge, Modrinth, MultiMC, MCBBS) và xuất (MCBBS, Modrinth, CurseForge)
- Trình kết xuất GL4ES và Zink, nhập driver Vulkan
- Điều khiển cảm ứng có trình chỉnh bố cục, cài đặt tay cầm
- Tài khoản ngoại tuyến, giao diện đa ngôn ngữ

## Yêu cầu

- Android 8.0 (API 26) trở lên
- ARM 64-bit (arm64-v8a)

## Lần chạy đầu tiên

1. Cài đặt APK.
2. Thêm một tài khoản ngoại tuyến.
3. Mở **download**, chọn phiên bản Minecraft hoặc modpack rồi cài đặt.
4. Chọn bản dựng và nhấn **launch**.

Nếu game bị văng, mở **config → Overview → launch log** và đính kèm log khi báo lỗi.

## Build từ mã nguồn

Cần JDK 17, Gradle và Android SDK có platform 37 (`compileSdk 37`, `targetSdk 34`, `minSdk 26`).

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

APK nằm tại `app/build/outputs/apk/debug/app-debug.apk`. Bản release cần khóa ký của riêng bạn, xem `signingConfigs` trong `app/build.gradle`.

## Dịch vụ sử dụng

Danh sách phiên bản của Mojang, API Modrinth, dữ liệu CurseForge qua mirror MCIM, mclo.gs để gửi log.

## Liên hệ

Báo lỗi tại [Issues](https://github.com/vossar/VoxelithLauncher/issues): ghi rõ thiết bị, phiên bản Minecraft, trình kết xuất và đính kèm log.
Email: voxelithmc@gmail.com · Telegram: https://t.me/voxelithmc

## Giấy phép

GPL-3.0, xem [LICENSE](LICENSE). Có chứa mã của ZalithLauncher 2; dự án không liên kết với tác giả của nó, Mojang hay Microsoft. Thành phần bên thứ ba: [NOTICE.md](NOTICE.md), [SOURCES.md](SOURCES.md).
