package dev.voxelith.launcher.instances

import android.content.Context
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import dev.voxelith.launcher.versions.VersionsRepo
import java.io.File

object VersionConfigStore {

    private val gson = GsonBuilder()
        .setPrettyPrinting()
        .serializeNulls()
        .create()

    fun file(
        context: Context,
        versionId: String
    ): File =
        File(
            VersionsRepo.gameRoot(context),
            "versions/$versionId/version.json"
        )

    fun exists(
        context: Context,
        versionId: String
    ): Boolean =
        file(context, versionId).isFile

    fun load(
        context: Context,
        versionId: String
    ): VersionConfig {
        val target = file(context, versionId)

        if (!target.isFile) {
            return VersionConfig()
        }

        return runCatching {
            val obj =
                gson.fromJson(
                    target.readText(),
                    JsonObject::class.java
                ) ?: JsonObject()

            VersionConfig(
                name =
                    obj.get("name")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?.takeIf { it.isNotBlank() },

                icon =
                    obj.get("icon")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?.takeIf { it.isNotBlank() },

                javaRuntime =
                    obj.get("javaRuntime")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?: "",

                ramMb =
                    obj.get("ramMb")
                        ?.takeUnless { it.isJsonNull }
                        ?.asInt
                        ?: -1,

                renderer =
                    obj.get("renderer")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?: "",

                gameArgs =
                    obj.get("gameArgs")?.takeUnless { it.isJsonNull }?.asString ?: "",

                jvmArgs =
                    obj.get("jvmArgs")
                        ?.takeUnless { it.isJsonNull }
                        ?.asString
                        ?: "",

                isolation =
                    runCatching {
                        val raw =
                            obj.get("isolation")
                                ?.takeUnless { it.isJsonNull }
                                ?.asString

                        when (raw) {
                            "ENABLE" -> SettingState.ENABLE
                            "DISABLE" -> SettingState.DISABLE
                            else -> SettingState.FOLLOW_GLOBAL
                        }
                    }.getOrDefault(
                        SettingState.FOLLOW_GLOBAL
                    ),

                sfpewPluginLayer =
                    runCatching { SettingState.valueOf(obj.get("sfpewPluginLayer").asString) }
                        .getOrDefault(SettingState.FOLLOW_GLOBAL),

                sfpewRelaxedContext =
                    runCatching { SettingState.valueOf(obj.get("sfpewRelaxedContext").asString) }
                        .getOrDefault(SettingState.FOLLOW_GLOBAL),

                vulkanDriver =
                    runCatching { obj.get("vulkanDriver").asString }.getOrDefault(""),

                touchVibrateMs =
                    runCatching { obj.get("touchVibrateMs").asInt }.getOrDefault(100),

                touchVibrateKind =
                    runCatching { obj.get("touchVibrateKind").asString }.getOrDefault("ONE_SHOT")
            )
        }.getOrElse {
            VersionConfig()
        }
    }

    fun save(
        context: Context,
        versionId: String,
        config: VersionConfig
    ) {
        val target = file(context, versionId)

        target.parentFile?.mkdirs()

        val tmp =
            File(
                target.parentFile,
                "${target.name}.tmp"
            )

        tmp.writeText(
            gson.toJson(config)
        )

        if (target.exists() && !target.delete()) {
            tmp.delete()
            error(
                "Cannot replace ${target.absolutePath}"
            )
        }

        if (!tmp.renameTo(target)) {
            tmp.delete()
            error(
                "Cannot write ${target.absolutePath}"
            )
        }
    }

    fun ensureExists(
        context: Context,
        versionId: String
    ) {
        if (!exists(context, versionId)) {
            save(
                context,
                versionId,
                VersionConfig()
            )
        }
    }
}
