package dev.voxelith.launcher.core

import android.content.Context

object Prefs {
    private lateinit var sp: android.content.SharedPreferences

    fun init(c: Context) {
        sp = c.getSharedPreferences("voxelith", Context.MODE_PRIVATE)
    }

    var renderer: String
        get() = sp.getString("renderer", "GL4ES") ?: "GL4ES"
        set(v) = sp.edit().putString("renderer", v).apply()

    var javaVer: String
        get() = sp.getString("java", "Internal 21")!!
        set(v) = sp.edit().putString("java", v).apply()

    var jvmArgs: String
        get() = sp.getString("jvm", "")!!
        set(v) = sp.edit().putString("jvm", v).apply()

    var ramMb: Int
        get() = sp.getInt("ram", 2048)
        set(v) = sp.edit().putInt("ram", v).apply()

    var account: String
        get() = sp.getString("acc", "")!!
        set(v) = sp.edit().putString("acc", v).apply()

    var version: String
        get() = sp.getString("ver", "")!!
        set(v) = sp.edit().putString("ver", v).apply()

    var fx: Boolean
        get() = sp.getBoolean("fx", true)
        set(v) = sp.edit().putBoolean("fx", v).apply()


    var logAuto: Boolean
        get() = sp.getBoolean("log_auto", false)
        set(v) = sp.edit().putBoolean("log_auto", v).apply()

    var logSize: Int
        get() = sp.getInt("log_size", 15)
        set(v) = sp.edit().putInt("log_size", v).apply()

    var logFlush: Int
        get() = sp.getInt("log_flush", 200)
        set(v) = sp.edit().putInt("log_flush", v).apply()

    var logDays: Int
        get() = sp.getInt("log_days", 7)
        set(v) = sp.edit().putInt("log_days", v).apply()

    var hud: Boolean
        get() = sp.getBoolean("hud", true)
        set(v) = sp.edit().putBoolean("hud", v).apply()

    var sustained: Boolean
        get() = sp.getBoolean("sustained", false)
        set(v) = sp.edit().putBoolean("sustained", v).apply()

    var refreshVote: Boolean
        get() = sp.getBoolean("refresh_vote", false)
        set(v) = sp.edit().putBoolean("refresh_vote", v).apply()

    var hudX: Float
        get() = sp.getFloat("hud_x", -1f)
        set(v) = sp.edit().putFloat("hud_x", v).apply()

    var hudY: Float
        get() = sp.getFloat("hud_y", -1f)
        set(v) = sp.edit().putFloat("hud_y", v).apply()

    var resRule: Int
        get() = sp.getInt("res_rule", 0)
        set(v) = sp.edit().putInt("res_rule", v).apply()

    var customW: Int
        get() = sp.getInt("custom_w", 0)
        set(v) = sp.edit().putInt("custom_w", v).apply()

    var customH: Int
        get() = sp.getInt("custom_h", 0)
        set(v) = sp.edit().putInt("custom_h", v).apply()

    var resScale: Int
        get() = sp.getInt("res_scale", 100)
        set(v) = sp.edit().putInt("res_scale", v).apply()

    var accent: Int
        get() = sp.getInt("accent", 5)
        set(v) = sp.edit().putInt("accent", v).apply()

    var launches: Int
        get() = sp.getInt("launches", 0)
        set(v) = sp.edit().putInt("launches", v).apply()

    var lastLaunch: Long
        get() = sp.getLong("last_launch", 0L)
        set(v) = sp.edit().putLong("last_launch", v).apply()

    var launcherIgnoreNotch: Boolean
        get() = sp.getBoolean("launcher_ignore_notch", false)
        set(v) = sp.edit().putBoolean("launcher_ignore_notch", v).apply()

    var ignoreNotch: Boolean
        get() = sp.getBoolean("ignore_notch", true)
        set(v) = sp.edit().putBoolean("ignore_notch", v).apply()

    var fullscreen: Boolean
        get() = sp.getBoolean("fs", true)
        set(v) = sp.edit().putBoolean("fs", v).apply()

    var runtimeUrl: String
        get() = sp.getString("rturl", "")!!
        set(v) = sp.edit().putString("rturl", v).apply()

    var driverUrl: String
        get() = sp.getString("drvurl", "")!!
        set(v) = sp.edit().putString("drvurl", v).apply()

    var runtimesInitialized: Boolean
        get() = sp.getBoolean("runtimes_initialized", false)
        set(v) = sp.edit()
            .putBoolean("runtimes_initialized", v)
            .apply()

    var versionIsolation: Boolean
        get() = sp.getBoolean("version_isolation", false)
        set(v) { sp.edit().putBoolean("version_isolation", v).apply() }

    var uiScale: Int
        get() = sp.getInt("ui_scale", 100)
        set(v) { sp.edit().putInt("ui_scale", v).apply() }

    var themeId: String
        get() = sp.getString("theme_id", "default") ?: "default"
        set(v) { sp.edit().putString("theme_id", v).apply() }
    var darkMode: Int
        get() = sp.getInt("dark_mode", 0)
        set(v) { sp.edit().putInt("dark_mode", v).apply() }
    var controlLayout: Boolean
        get() = sp.getBoolean("control_layout", true)
        set(v) { sp.edit().putBoolean("control_layout", v).apply() }

    var fxAurora: Boolean
        get() = sp.getBoolean("fx_aurora", true)
        set(v) { sp.edit().putBoolean("fx_aurora", v).apply() }

    var fxStars: Boolean
        get() = sp.getBoolean("fx_stars", true)
        set(v) { sp.edit().putBoolean("fx_stars", v).apply() }

    var fxTouch: Boolean
        get() = sp.getBoolean("fx_touch", true)
        set(v) { sp.edit().putBoolean("fx_touch", v).apply() }

    var closeLauncher: Boolean
        get() = sp.getBoolean("close_launcher", false)
        set(v) { sp.edit().putBoolean("close_launcher", v).apply() }

    var zinkSysVulkan: Boolean
        get() = sp.getBoolean("zink_sys_vulkan", false)
        set(v) = sp.edit().putBoolean("zink_sys_vulkan", v).apply()

    var sfpewPluginLayer: Boolean
        get() = sp.getBoolean("sfpew_plugin_layer", false)
        set(v) = sp.edit().putBoolean("sfpew_plugin_layer", v).apply()

    var sfpewRelaxedContext: Boolean
        get() = sp.getBoolean("sfpew_relaxed_context", false)
        set(v) = sp.edit().putBoolean("sfpew_relaxed_context", v).apply()

    var zinkVsync: Boolean
        get() = sp.getBoolean("zink_vsync", false)
        set(v) = sp.edit().putBoolean("zink_vsync", v).apply()

    var vulkanDriver: String
        get() = sp.getString("vulkan_driver", "turnip") ?: "turnip"
        set(v) = sp.edit().putString("vulkan_driver", v).apply()

    var graphicsApi: String
        get() = sp.getString("graphics_api", "default_opengl") ?: "default_opengl"
        set(v) = sp.edit().putString("graphics_api", v).apply()

    var dumpShaders: Boolean
        get() = sp.getBoolean("dump_shaders", false)
        set(v) = sp.edit().putBoolean("dump_shaders", v).apply()

    var uiScalePct: Int
        get() = sp.getInt("ui_scale_pct", 85)
        set(v) { sp.edit().putInt("ui_scale_pct", v).apply() }

    var newHome: Boolean
        get() = sp.getBoolean("new_home", false)
        set(v) { sp.edit().putBoolean("new_home", v).apply() }

    var tileMode: Boolean
        get() = sp.getBoolean("tile_mode", true)
        set(v) { sp.edit().putBoolean("tile_mode", v).apply() }

    var gameTexture: Boolean
        get() = sp.getBoolean("game_texture_view", true)
        set(v) { sp.edit().putBoolean("game_texture_view", v).apply() }

    var debug: Boolean
        get() = sp.getBoolean("debug_logs", false)
        set(v) { sp.edit().putBoolean("debug_logs", v).apply() }

    var versionInfo: String
        get() = sp.getString("version_info", "Voxelith [vx_version]") ?: ""
        set(v) { sp.edit().putString("version_info", v).apply() }
}
