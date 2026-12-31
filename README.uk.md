# Voxelith Launcher

[English](README.md) | [Русский](README_RU.md) | Українська | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Bahasa Indonesia](README.id.md) | [Tiếng Việt](README.vi.md) | [हिन्दी](README.hi.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md)

Лаунчер Minecraft: Java Edition для Android.

[![Downloads](https://img.shields.io/github/downloads/vossar/VoxelithLauncher/total)](https://github.com/vossar/VoxelithLauncher/releases)
![Gradle](https://img.shields.io/badge/Gradle-9.9.4-02303A?logo=gradle&logoColor=white)
![Commit activity](https://img.shields.io/github/commit-activity/m/vossar/VoxelithLauncher)
![Architecture](https://img.shields.io/badge/arch-arm64--v8a-blue)
[![Telegram](https://img.shields.io/badge/Telegram-voxelithmc-26A5E4?logo=telegram&logoColor=white)](https://t.me/voxelithmc)
![Voxelith Launcher](docs/screenshot.jpg)

> Рання альфа: є недоробки та невідомі помилки. Робіть копії світів. Відеочипи Adreno не перевірялися.

## Можливості

- Ванільна гра, Fabric, Forge, NeoForge та OptiFine; моди, ресурс-паки, шейдери та збірки з Modrinth і CurseForge
- Імпорт збірок (CurseForge, Modrinth, MultiMC, MCBBS) та експорт (MCBBS, Modrinth, CurseForge)
- Рендерери GL4ES і Zink, імпорт Vulkan-драйверів
- Сенсорне керування з редактором розкладок, налаштування геймпада
- Офлайн-акаунти, багатомовний інтерфейс

## Вимоги

- Android 8.0 (API 26) або новіший
- ARM 64-bit (arm64-v8a)

## Перший запуск

1. Встановіть APK.
2. Додайте офлайн-акаунт.
3. Відкрийте **download**, виберіть версію Minecraft або збірку та встановіть.
4. Виберіть збірку й натисніть **launch**.

Якщо гра вилітає, відкрийте **config → Overview → launch log** і додайте лог до повідомлення про помилку.

## Збірка з вихідного коду

Потрібні JDK 17, Gradle та Android SDK з платформою 37 (`compileSdk 37`, `targetSdk 34`, `minSdk 26`).

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

APK буде в `app/build/outputs/apk/debug/app-debug.apk`. Для релізної збірки потрібен власний ключ підпису, див. `signingConfigs` у `app/build.gradle`.

## Сервіси, що використовуються

Список версій Mojang, API Modrinth, дані CurseForge через дзеркало MCIM, mclo.gs для надсилання логів.

## Звʼязок

Про помилки пишіть в [Issues](https://github.com/vossar/VoxelithLauncher/issues): вкажіть пристрій, версію Minecraft, рендерер і додайте лог.
Email: voxelithmc@gmail.com · Telegram: https://t.me/voxelithmc

## Ліцензія

GPL-3.0, див. [LICENSE](LICENSE). Містить код ZalithLauncher 2; проєкт не повʼязаний з його авторами, Mojang чи Microsoft. Сторонні компоненти: [NOTICE.md](NOTICE.md), [SOURCES.md](SOURCES.md).
