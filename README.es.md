# Voxelith Launcher

[English](README.md) | [Русский](README_RU.md) | [Українська](README.uk.md) | Español | [Português (Brasil)](README.pt-BR.md) | [Bahasa Indonesia](README.id.md) | [Tiếng Việt](README.vi.md) | [हिन्दी](README.hi.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md)

Launcher de Minecraft: Java Edition para Android.

[![Downloads](https://img.shields.io/github/downloads/vossar/VoxelithLauncher/total)](https://github.com/vossar/VoxelithLauncher/releases)
![Gradle](https://img.shields.io/badge/Gradle-9.9.4-02303A?logo=gradle&logoColor=white)
![Commit activity](https://img.shields.io/github/commit-activity/m/vossar/VoxelithLauncher)
![Architecture](https://img.shields.io/badge/arch-arm64--v8a-blue)
[![Telegram](https://img.shields.io/badge/Telegram-voxelithmc-26A5E4?logo=telegram&logoColor=white)](https://t.me/voxelithmc)
![Voxelith Launcher](docs/screenshot.jpg)

> Alpha temprana: hay partes sin terminar y errores desconocidos. Haz copias de tus mundos. Las GPU Adreno no se han probado.

## Funciones

- Vanilla, Fabric, Forge, NeoForge y OptiFine; mods, paquetes de recursos, shaders y modpacks de Modrinth y CurseForge
- Importación de modpacks (CurseForge, Modrinth, MultiMC, MCBBS) y exportación (MCBBS, Modrinth, CurseForge)
- Renderizadores GL4ES y Zink, importación de controladores Vulkan
- Controles táctiles con editor de diseños, ajustes de gamepad
- Cuentas offline, interfaz en varios idiomas

## Requisitos

- Android 8.0 (API 26) o posterior
- ARM 64-bit (arm64-v8a)

## Primer inicio

1. Instala el APK.
2. Añade una cuenta offline.
3. Abre **download**, elige una versión de Minecraft o un modpack e instálalo.
4. Elige la build y pulsa **launch**.

Si el juego se cierra, abre **config → Overview → launch log** y adjunta el log al informar del error.

## Compilar desde el código

Necesitas JDK 17, Gradle y Android SDK con la plataforma 37 (`compileSdk 37`, `targetSdk 34`, `minSdk 26`).

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

El APK aparecerá en `app/build/outputs/apk/debug/app-debug.apk`. Para una build release necesitas tu propia clave de firma, consulta `signingConfigs` en `app/build.gradle`.

## Servicios utilizados

Lista de versiones de Mojang, API de Modrinth, datos de CurseForge a través del mirror MCIM, mclo.gs para enviar logs.

## Contacto

Informa de errores en [Issues](https://github.com/vossar/VoxelithLauncher/issues): indica el dispositivo, la versión de Minecraft y el renderizador, y adjunta el log.
Email: voxelithmc@gmail.com · Telegram: https://t.me/voxelithmc

## Licencia

GPL-3.0, consulta [LICENSE](LICENSE). Incluye código de ZalithLauncher 2; el proyecto no está afiliado a sus autores, a Mojang ni a Microsoft. Componentes de terceros: [NOTICE.md](NOTICE.md), [SOURCES.md](SOURCES.md).
