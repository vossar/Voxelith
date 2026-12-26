package dev.voxelith.launcher.terracotta

import android.content.Context
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.TimeZone

/** Список узлов EasyTier: правила как у ZalithLauncher2 (terracotta/TerracottaNodeList.kt). */
object TerracottaNodes {
    private const val NODE_LIST_URL = "https://terracotta.glavo.site/nodes"

    @Volatile
    private var cache: List<String>? = null

    /** Как isChinaMainland() у ZL2: только по часовому поясу (UTC+8 вне списка даёт false). */
    fun isChinaMainland(): Boolean =
        TimeZone.getDefault().id in listOf("Asia/Shanghai", "Asia/Chongqing", "Asia/Urumqi")

    /** Свой узел (если задан) или список с сервера. Бросает исключение при неверном адресе. Не вызывать из главного потока. */
    fun resolve(c: Context): List<String> {
        val custom = TcPrefs.customNode(c)
        if (custom != null) return listOf(URI(custom).toString())
        return fetch()
    }

    @Synchronized
    private fun fetch(): List<String> {
        cache?.let { return it }
        val r = runCatching { download() }.getOrDefault(emptyList())
        if (r.isNotEmpty()) cache = r
        return r
    }

    private fun download(): List<String> {
        val conn = URL(NODE_LIST_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        try {
            if (conn.responseCode != 200) return emptyList()
            val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            val mainland = isChinaMainland()
            val out = ArrayList<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.isNull("url")) continue
                val url = o.optString("url")
                if (url.isBlank()) continue
                val region = if (o.isNull("region")) "" else o.optString("region")
                if (region.isNotBlank() && !(mainland && region.equals("CN", ignoreCase = true))) continue
                val u = runCatching { URI(url).toString() }.getOrNull() ?: continue
                out.add(u)
            }
            return out
        } finally {
            conn.disconnect()
        }
    }
}
