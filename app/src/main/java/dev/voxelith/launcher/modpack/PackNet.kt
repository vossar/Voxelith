package dev.voxelith.launcher.modpack

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal const val CF_API = "https://mod.mcimirror.top/curseforge/v1"

internal fun JsonObject.s(k: String): String? = get(k)?.takeIf { it.isJsonPrimitive }?.asString
internal fun JsonObject.o(k: String): JsonObject? = get(k)?.takeIf { it.isJsonObject }?.asJsonObject
internal fun JsonObject.a(k: String): List<JsonElement> = get(k)?.takeIf { it.isJsonArray }?.asJsonArray?.toList() ?: emptyList()

internal fun postJson(url: String, body: Any): JsonObject {
    val c = URL(url).openConnection() as HttpURLConnection
    c.connectTimeout = 15000
    c.readTimeout = 40000
    c.requestMethod = "POST"
    c.doOutput = true
    c.setRequestProperty("User-Agent", "Voxelith/1.0")
    c.setRequestProperty("Content-Type", "application/json")
    try {
        c.outputStream.use { it.write(Gson().toJson(body).toByteArray()) }
        if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}: $url")
        return JsonParser.parseString(c.inputStream.bufferedReader().use { it.readText() }).asJsonObject
    } finally {
        c.disconnect()
    }
}

internal fun hashOf(f: File, algo: String): String {
    val md = MessageDigest.getInstance(algo)
    f.inputStream().use { i ->
        val b = ByteArray(65536)
        while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

/** Отпечаток CurseForge: MurmurHash2 (seed 1) по файлу без пробельных байтов. */
internal fun fingerprint(f: File): Long {
    val src = f.readBytes()
    val d = ByteArray(src.size)
    var n = 0
    for (b in src) if (b.toInt() != 9 && b.toInt() != 10 && b.toInt() != 13 && b.toInt() != 32) d[n++] = b
    val m = 0x5bd1e995
    var h = 1 xor n
    var i = 0
    fun u(x: Int) = d[x].toInt() and 255
    while (n - i >= 4) {
        var k = u(i) or (u(i + 1) shl 8) or (u(i + 2) shl 16) or (u(i + 3) shl 24)
        k *= m
        k = k xor (k ushr 24)
        k *= m
        h = h * m xor k
        i += 4
    }
    val rest = n - i
    if (rest == 3) h = h xor (u(i + 2) shl 16)
    if (rest >= 2) h = h xor (u(i + 1) shl 8)
    if (rest >= 1) { h = h xor u(i); h *= m }
    h = h xor (h ushr 13)
    h *= m
    h = h xor (h ushr 15)
    return h.toLong() and 0xffffffffL
}
