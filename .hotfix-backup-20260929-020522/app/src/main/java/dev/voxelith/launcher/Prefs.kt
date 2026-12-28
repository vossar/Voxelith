package dev.voxelith.launcher

import android.content.Context

object Prefs {
    private lateinit var sp: android.content.SharedPreferences

    fun init(c: Context) {
        sp = c.getSharedPreferences("voxelith", Context.MODE_PRIVATE)
    }

    var renderer: String
        get() = sp.getString("renderer", "GL4ES")!!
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

    var fullscreen: Boolean
        get() = sp.getBoolean("fs", false)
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
}
