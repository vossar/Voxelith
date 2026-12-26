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
                    ?: Prefs.javaVer,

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
