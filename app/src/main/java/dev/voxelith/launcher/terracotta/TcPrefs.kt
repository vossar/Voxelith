package dev.voxelith.launcher.terracotta

import android.content.Context

/** Настройки мультиплеера (читаются и в главном процессе, и в :game). */
object TcPrefs {
    private fun p(c: Context) = c.getSharedPreferences("voxelith_tc", Context.MODE_PRIVATE)

    fun enabled(c: Context) = p(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) { p(c).edit().putBoolean("enabled", v).apply() }

    fun nodesOn(c: Context) = p(c).getBoolean("nodes_on", false)
    fun setNodesOn(c: Context, v: Boolean) { p(c).edit().putBoolean("nodes_on", v).apply() }

    fun nodesText(c: Context): String = p(c).getString("nodes", "") ?: ""
    fun setNodesText(c: Context, v: String) { p(c).edit().putString("nodes", v).apply() }

    /** Свой узел EasyTier (один адрес, как у ZL2) или null, если выключено или пусто. */
    fun customNode(c: Context): String? {
        if (!nodesOn(c)) return null
        return nodesText(c).trim().ifEmpty { null }
    }
}
