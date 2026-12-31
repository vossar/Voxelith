# Voxelith Launcher

[English](README.md) | Русский | [Українська](README.uk.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Bahasa Indonesia](README.id.md) | [Tiếng Việt](README.vi.md) | [हिन्दी](README.hi.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md)

Лаунчер Minecraft: Java Edition для Android.

> Ранняя альфа: есть недоделки и неизвестные баги. Делайте копии миров. Видеочипы Adreno не проверялись.

## Возможности

- Ванильная игра, Fabric, Forge, NeoForge и OptiFine; моды, ресурс-паки, шейдеры и сборки из Modrinth и CurseForge
- Импорт сборок (CurseForge, Modrinth, MultiMC, MCBBS) и экспорт (MCBBS, Modrinth, CurseForge)
- Рендереры GL4ES и Zink, импорт Vulkan-драйверов
- Сенсорное управление с редактором раскладок, настройки геймпада
- Офлайн-аккаунты, интерфейс на русском и английском

## Требования

- Android 8.0 (API 26) или новее
- 64-битный ARM (arm64-v8a)

## Первый запуск

1. Установите APK.
2. Добавьте офлайн-аккаунт.
3. Откройте **download**, выберите версию Minecraft или сборку и установите.
4. Выберите сборку и нажмите **launch**.

Если игра вылетает, откройте **config → Обзор → лог запуска** и приложите лог к сообщению об ошибке.

## Сборка из исходников

Нужны JDK 17, Gradle и Android SDK с платформой 37 (`compileSdk 37`, `targetSdk 34`, `minSdk 26`).

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/путь/к/Android/sdk" > local.properties
gradle assembleDebug
```

APK появится в `app/build/outputs/apk/debug/app-debug.apk`. Для релизной сборки нужен свой ключ подписи, см. `signingConfigs` в `app/build.gradle`.

## Используемые сервисы

Список версий Mojang, API Modrinth, данные CurseForge через зеркало MCIM, mclo.gs для отправки логов.

## Связь

Ошибки пишите в [Issues](https://github.com/vossar/VoxelithLauncher/issues): укажите устройство, версию Minecraft, рендерер и приложите лог.
Почта: voxelithmc@gmail.com · Telegram: https://t.me/voxelithmc

## Лицензия

GPL-3.0, см. [LICENSE](LICENSE). Включает код ZalithLauncher 2; проект не связан с его авторами, Mojang или Microsoft. Сторонние компоненты: [NOTICE.md](NOTICE.md), [SOURCES.md](SOURCES.md).
