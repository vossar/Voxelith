# Voxelith Launcher

[English](README.md) | [Русский](README_RU.md) | [Українська](README.uk.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Bahasa Indonesia](README.id.md) | [Tiếng Việt](README.vi.md) | [हिन्दी](README.hi.md) | 简体中文 | [繁體中文](README.zh-TW.md)

适用于 Android 的 Minecraft: Java 版启动器。

> 早期 Alpha 版：部分功能尚未完成，可能存在未知错误。请备份您的存档。尚未在 Adreno 显卡上测试。

## 功能

- 原版游戏、Fabric、Forge、NeoForge 和 OptiFine；来自 Modrinth 和 CurseForge 的模组、资源包、光影和整合包
- 导入整合包（CurseForge、Modrinth、MultiMC、MCBBS）和导出整合包（MCBBS、Modrinth、CurseForge）
- GL4ES 和 Zink 渲染器，支持导入 Vulkan 驱动
- 触屏控制与按键布局编辑器，手柄设置
- 离线账户，界面支持俄语和英语

## 系统要求

- Android 8.0（API 26）或更高版本
- 64 位 ARM（arm64-v8a）

## 首次启动

1. 安装 APK。
2. 添加离线账户。
3. 打开 **download**，选择 Minecraft 版本或整合包并安装。
4. 选择实例，然后点击 **launch**。

如果游戏崩溃，请打开 **config → Обзор（概览）→ лог запуска（启动日志）**，并在错误报告中附上日志。

## 从源码构建

需要 JDK 17、Gradle，以及包含平台 37 的 Android SDK（`compileSdk 37`、`targetSdk 34`、`minSdk 26`）。

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

APK 生成在 `app/build/outputs/apk/debug/app-debug.apk`。构建 release 版本需要您自己的签名密钥，参见 `app/build.gradle` 中的 `signingConfigs`。

## 使用的服务

Mojang 版本列表、Modrinth API、通过 MCIM 镜像获取的 CurseForge 数据，以及用于上传日志的 mclo.gs。

## 联系方式

请在 [Issues](https://github.com/vossar/VoxelithLauncher/issues) 中报告错误：注明设备型号、Minecraft 版本和渲染器，并附上日志。
邮箱：voxelithmc@gmail.com · Telegram：https://t.me/voxelithmc

## 许可证

GPL-3.0，参见 [LICENSE](LICENSE)。本项目包含 ZalithLauncher 2 的代码；本项目与其作者、Mojang 或 Microsoft 均无关联。第三方组件：[NOTICE.md](NOTICE.md)、[SOURCES.md](SOURCES.md)。
