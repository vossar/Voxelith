package dev.voxelith.launcher.instances

import com.google.gson.annotations.SerializedName

data class VersionConfig(
    @SerializedName("name")
    var name: String? = null,

    @SerializedName("icon")
    var icon: String? = null,

    // "" = global
    @SerializedName("javaRuntime")
    var javaRuntime: String = "",

    // -1 = global
    @SerializedName("ramMb")
    var ramMb: Int = -1,

    // "" = global
    @SerializedName("renderer")
    var renderer: String = "",

    // "" = global
    @SerializedName("jvmArgs")
    var jvmArgs: String = "",

    @SerializedName("gameArgs")
    var gameArgs: String = "",

    // ZL2-style state
    @SerializedName("isolation")
    var isolation: SettingState = SettingState.FOLLOW_GLOBAL,

    @SerializedName("sfpewPluginLayer")
    var sfpewPluginLayer: SettingState = SettingState.FOLLOW_GLOBAL,

    @SerializedName("sfpewRelaxedContext")
    var sfpewRelaxedContext: SettingState = SettingState.FOLLOW_GLOBAL,

    // "" = глобальный, "system" = системный, иначе id драйвера
    @SerializedName("vulkanDriver")
    var vulkanDriver: String = "",

    @SerializedName("touchVibrateMs")
    var touchVibrateMs: Int = 100,

    @SerializedName("touchVibrateKind")
    var touchVibrateKind: String = "ONE_SHOT"
)

enum class SettingState {
    @SerializedName("FOLLOW_GLOBAL")
    FOLLOW_GLOBAL,

    @SerializedName("ENABLE")
    ENABLE,

    @SerializedName("DISABLE")
    DISABLE
}
