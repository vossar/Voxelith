# Voxelith Launcher

[English](README.md) | [Русский](README_RU.md) | [Українська](README.uk.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Bahasa Indonesia](README.id.md) | [Tiếng Việt](README.vi.md) | हिन्दी | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md)

Android के लिए Minecraft: Java Edition लॉन्चर।

> शुरुआती alpha: कुछ चीज़ें अधूरी हैं और अनजान bugs हो सकते हैं। अपनी worlds का backup रखें। Adreno GPU पर परीक्षण नहीं हुआ है।

## विशेषताएँ

- Vanilla, Fabric, Forge, NeoForge और OptiFine; Modrinth और CurseForge से mods, resource packs, shaders और modpacks
- Modpack import (CurseForge, Modrinth, MultiMC, MCBBS) और export (MCBBS, Modrinth, CurseForge)
- GL4ES और Zink renderers, Vulkan drivers का import
- Layout editor के साथ touch controls, gamepad settings
- Offline accounts, रूसी और अंग्रेज़ी में interface

## आवश्यकताएँ

- Android 8.0 (API 26) या नया
- 64-bit ARM (arm64-v8a)

## पहली बार चलाना

1. APK install करें।
2. एक offline account जोड़ें।
3. **download** खोलें, Minecraft version या modpack चुनें और install करें।
4. अपना build चुनें और **launch** दबाएँ।

अगर game crash हो जाए, तो **config → Overview → launch log** खोलें और bug report के साथ log भेजें।

## Source से build करना

JDK 17, Gradle और platform 37 वाला Android SDK चाहिए (`compileSdk 37`, `targetSdk 34`, `minSdk 26`)।

```bash
git clone https://github.com/vossar/VoxelithLauncher.git
cd VoxelithLauncher
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle assembleDebug
```

APK यहाँ मिलेगा: `app/build/outputs/apk/debug/app-debug.apk`। Release build के लिए अपनी signing key चाहिए, `app/build.gradle` में `signingConfigs` देखें।

## इस्तेमाल की गई services

Mojang की version list, Modrinth API, MCIM mirror के ज़रिए CurseForge data, logs भेजने के लिए mclo.gs।

## संपर्क

Bugs [Issues](https://github.com/vossar/VoxelithLauncher/issues) में लिखें: अपना device, Minecraft version, renderer बताएँ और log जोड़ें।
Email: voxelithmc@gmail.com · Telegram: https://t.me/voxelithmc

## License

GPL-3.0, [LICENSE](LICENSE) देखें। इसमें ZalithLauncher 2 का code शामिल है; इस project का उसके लेखकों, Mojang या Microsoft से कोई संबंध नहीं है। Third-party components: [NOTICE.md](NOTICE.md), [SOURCES.md](SOURCES.md)।
