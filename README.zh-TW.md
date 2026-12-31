# Voxelith Launcher

[English](README.md) | [Русский](README_RU.md) | [Українська](README.uk.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Bahasa Indonesia](README.id.md) | [Tiếng Việt](README.vi.md) | [हिन्दी](README.hi.md) | [简体中文](README.zh-CN.md) | 繁體中文

適用於 Android 的 Minecraft: Java 版啟動器。

> 早期 Alpha 版：部分功能尚未完成，可能存在未知錯誤。請備份您的世界存檔。尚未在 Adreno 顯示晶片上測試。

## 功能

- 原版遊戲、Fabric、Forge、NeoForge 和 OptiFine；來自 Modrinth 和 CurseForge 的模組、資源包、光影和模組包
- 匯入模組包（CurseForge、Modrinth、MultiMC、MCBBS）和匯出模組包（MCBBS、Modrinth、CurseForge）
- GL4ES 和 Zink 渲染器，支援匯入 Vulkan 驅動程式
- 觸控操作與按鍵配置編輯器，手把設定
- 離線帳號，介面支援俄語和英語

## 系統需求

- Android 8.0（API 26）或更新版本
- 64 位元 ARM（arm64-v8a）

## 首次啟動

1. 安裝 APK。
2. 新增離線帳號。
3. 開啟 **download**，選擇 Minecraft 版本或模組包並安裝。
4. 選擇實例，然後點按 **launch**。

如果遊戲當機，請開啟 **config → Обзор（總覽）→ лог запуска（啟動記錄）**，並在錯誤回報中附上記錄檔。

## 從原始碼建置

需要 JDK 17、Gradle，以及包含平台 37 的 Android SDK（`compileSdk 37`、`targetSdk 34`、`minSdk 26`）。

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

APK 會產生在 `app/build/outputs/apk/debug/app-debug.apk`。建置 release 版本需要您自己的簽署金鑰，請參閱 `app/build.gradle` 中的 `signingConfigs`。

## 使用的服務

Mojang 版本清單、Modrinth API、透過 MCIM 鏡像站取得的 CurseForge 資料，以及用於上傳記錄檔的 mclo.gs。

## 聯絡方式

請在 [Issues](https://github.com/vossar/VoxelithLauncher/issues) 回報錯誤：註明裝置型號、Minecraft 版本和渲染器，並附上記錄檔。
電子郵件：voxelithmc@gmail.com · Telegram：https://t.me/voxelithmc

## 授權條款

GPL-3.0，請參閱 [LICENSE](LICENSE)。本專案包含 ZalithLauncher 2 的程式碼；本專案與其作者、Mojang 或 Microsoft 均無關聯。第三方元件：[NOTICE.md](NOTICE.md)、[SOURCES.md](SOURCES.md)。
