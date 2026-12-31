package dev.voxelith.launcher.instances

import android.content.Context
import dev.voxelith.launcher.core.Prefs

data class EffectiveVersionSettings(
    val name: String?,
    val icon: String?,
    val javaRuntime: String,
    val ramMb: Int,
    val renderer: String,
    val jvmArgs: String,
    val isolation: Boolean
)

object VersionSettings {

    /** Java для версии без своей настройки: по javaVersion из json, если включён автовыбор. */
    private fun autoJava(context: Context, versionId: String): String {
        val sp = context.getSharedPreferences("voxelith", Context.MODE_PRIVATE)
        if (!sp.getBoolean("auto_java", true)) return Prefs.javaVer
        var id = versionId
        var major = 0
        repeat(4) {
            if (major == 0 && id.isNotEmpty()) {
                val json = runCatching {
                    org.json.JSONObject(
                        java.io.File(
                            dev.voxelith.launcher.versions.VersionsRepo.gameRoot(context),
                            "versions/$id/$id.json"
                        ).readText()
                    )
                }.getOrNull()
                major = json?.optJSONObject("javaVersion")?.optInt("majorVersion") ?: 0
                id = json?.optString("inheritsFrom") ?: ""
            }
        }
        val need = when {
            major == 0 -> dev.voxelith.launcher.core.DeviceInfo.recommendJava(versionId)
            major <= 8 -> "Internal 8"
            major <= 17 -> "Internal 17"
            major <= 21 -> "Internal 21"
            else -> "Internal 25"
        }
        return if (need != null && dev.voxelith.launcher.runtime.RuntimeManager.isInstalled(context, need)) need
        else Prefs.javaVer
    }

    fun resolve(
        context: Context,
        versionId: String
    ): EffectiveVersionSettings {

        val c =
            VersionConfigStore.load(
                context,
                versionId
            )

        val isolation =
            when (c.isolation) {
                SettingState.FOLLOW_GLOBAL ->
                    Prefs.versionIsolation

                SettingState.ENABLE ->
                    true

                SettingState.DISABLE ->
                    false
            }

        return EffectiveVersionSettings(
            name = c.name,
            icon = c.icon,

            javaRuntime =
                c.javaRuntime
                    .takeIf { it.isNotBlank() }
                    ?: autoJava(context, versionId),

            ramMb =
                c.ramMb
                    .takeIf { it >= 0 }
                    ?: Prefs.ramMb,

            renderer =
                c.renderer
                    .takeIf { it.isNotBlank() }
                    ?: Prefs.renderer,

            jvmArgs =
                c.jvmArgs
                    .takeIf { it.isNotBlank() }
                    ?: Prefs.jvmArgs,

            isolation = isolation
        )
    }
}
