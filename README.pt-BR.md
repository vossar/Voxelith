# Voxelith Launcher

[English](README.md) | [Русский](README_RU.md) | [Українська](README.uk.md) | [Español](README.es.md) | Português (Brasil) | [Bahasa Indonesia](README.id.md) | [Tiếng Việt](README.vi.md) | [हिन्दी](README.hi.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md)

Launcher de Minecraft: Java Edition para Android.

[![Downloads](https://img.shields.io/github/downloads/vossar/VoxelithLauncher/total)](https://github.com/vossar/VoxelithLauncher/releases)
![Gradle](https://img.shields.io/badge/Gradle-9.9.4-02303A?logo=gradle&logoColor=white)
![Commit activity](https://img.shields.io/github/commit-activity/m/vossar/VoxelithLauncher)
![Architecture](https://img.shields.io/badge/arch-arm64--v8a-blue)
[![Telegram](https://img.shields.io/badge/Telegram-voxelithmc-26A5E4?logo=telegram&logoColor=white)](https://t.me/voxelithmc)
![Voxelith Launcher](docs/screenshot.jpg)

> Alpha inicial: há partes inacabadas e bugs desconhecidos. Faça backup dos seus mundos. GPUs Adreno não foram testadas.

## Recursos

- Vanilla, Fabric, Forge, NeoForge e OptiFine; mods, pacotes de recursos, shaders e modpacks do Modrinth e do CurseForge
- Importação de modpacks (CurseForge, Modrinth, MultiMC, MCBBS) e exportação (MCBBS, Modrinth, CurseForge)
- Renderizadores GL4ES e Zink, importação de drivers Vulkan
- Controles por toque com editor de layouts, configurações de gamepad
- Contas offline, interface em vários idiomas

## Requisitos

- Android 8.0 (API 26) ou mais novo
- ARM 64-bit (arm64-v8a)

## Primeira execução

1. Instale o APK.
2. Adicione uma conta offline.
3. Abra **download**, escolha uma versão do Minecraft ou um modpack e instale.
4. Escolha a build e toque em **launch**.

Se o jogo travar, abra **config → Overview → launch log** e anexe o log ao relatar o bug.

## Compilar a partir do código

São necessários JDK 17, Gradle e Android SDK com a plataforma 37 (`compileSdk 37`, `targetSdk 34`, `minSdk 26`).

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

O APK ficará em `app/build/outputs/apk/debug/app-debug.apk`. Para uma build release você precisa da sua própria chave de assinatura, veja `signingConfigs` em `app/build.gradle`.

## Serviços utilizados

Lista de versões da Mojang, API do Modrinth, dados do CurseForge pelo mirror MCIM, mclo.gs para enviar logs.

## Contato

Relate bugs em [Issues](https://github.com/vossar/VoxelithLauncher/issues): informe o aparelho, a versão do Minecraft e o renderizador, e anexe o log.
Email: voxelithmc@gmail.com · Telegram: https://t.me/voxelithmc

## Licença

GPL-3.0, veja [LICENSE](LICENSE). Inclui código do ZalithLauncher 2; o projeto não é afiliado aos autores dele, à Mojang nem à Microsoft. Componentes de terceiros: [NOTICE.md](NOTICE.md), [SOURCES.md](SOURCES.md).
