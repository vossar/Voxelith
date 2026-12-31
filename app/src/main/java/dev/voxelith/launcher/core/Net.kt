package dev.voxelith.launcher.core

import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

object Net {
    private const val UA = "VoxelithLauncher/1.0"

    // VX_DL_V2: загрузчик по образцу ZL2 (Fetcher, FileSink): 5 попыток, пауза 200 мс, таймауты 10 с,
    // до 20 редиректов, буфер 32 КБ, SHA-1 на лету, временный файл, строгая докачка, gzip.
    private const val ATTEMPTS = 5
    private const val TIMEOUT_MS = 10_000
    private const val BACKOFF_MS = 200L
    private const val MAX_REDIRECTS = 20
    private const val BUFFER_SIZE = 32 * 1024
    private val CONTENT_RANGE = Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)")

    /** Параллельных загрузок, как DEFAULT_DOWNLOAD_THREADS у ZL2. */
    const val THREADS = 64

    private class HttpFail(val code: Int, msg: String) : IOException(msg)

    /** Состояние одной загрузки между попытками: временный файл, SHA-1 и данные для докачки. */
    private class DlState {
        var tmp: File? = null
        var digest: MessageDigest? = null
        var got = 0L
        var total = -1L
        var validator: String? = null
        var strong = false
        var lastUrl: String? = null
        fun discard() {
            runCatching { tmp?.delete() }
            tmp = null; digest = null; got = 0L; total = -1L
            validator = null; strong = false; lastUrl = null
        }
    }

    /** Источник недоступен (не удалось подключиться): повторять тот же адрес бессмысленно, как у ZL2. */
    private fun unreachable(e: Throwable): Boolean {
        var cur: Throwable? = e
        var depth = 0
        while (cur != null && depth < 10) {
            val c: Throwable = cur
            if (c is java.net.ConnectException || c is java.net.UnknownHostException || c is java.net.NoRouteToHostException) return true
            if (c is java.net.SocketTimeoutException && c.message?.contains("connect", true) == true) return true
            val next = c.cause
            cur = if (next === c) null else next
            depth++
        }
        return false
    }

    private fun retryable(e: Exception): Boolean = when {
        e is java.util.concurrent.CancellationException -> false
        e is java.io.InterruptedIOException && e !is java.net.SocketTimeoutException -> false
        unreachable(e) -> false
        e is HttpFail -> e.code !in 400..499
        e is IOException -> e.message?.contains("No space left", true) != true
        else -> false
    }

    private fun <T> withRetry(block: (Int) -> T): T {
        var last: Exception? = null
        for (attempt in 0 until ATTEMPTS) {
            try {
                return block(attempt)
            } catch (e: Exception) {
                last = e
                if (attempt == ATTEMPTS - 1 || !retryable(e)) break
                try { Thread.sleep(BACKOFF_MS) } catch (ie: InterruptedException) {
                    Thread.currentThread().interrupt(); break
                }
            }
        }
        throw last!!
    }

    /** Соединение закрывается только если тело не дочитано (как у ZL2): дочитанное возвращается в пул. */
    private fun release(c: HttpURLConnection, consumed: Boolean) {
        if (consumed) return
        runCatching { c.errorStream?.close() }
        c.disconnect()
    }

    private fun open(url: String, range: Long, ifRange: String?): HttpURLConnection {
        var u = url
        var redirects = 0
        while (true) {
            val c = URL(u).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept-Encoding", "gzip")
            if (range > 0) {
                c.setRequestProperty("Range", "bytes=$range-")
                if (ifRange != null) c.setRequestProperty("If-Range", ifRange)
            }
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            val code = c.responseCode
            if (code in 300..308 && code != 304 && code != 306) {
                val loc = c.getHeaderField("Location")
                release(c, false)
                if (redirects++ >= MAX_REDIRECTS) throw IOException(tr("Too many redirects: {0}", url))
                if (loc.isNullOrBlank()) throw IOException(tr("Redirected to an empty location: {0}", url))
                val target = URL(URL(u), loc)
                if (!target.protocol.equals("http", true) && !target.protocol.equals("https", true)) {
                    throw IOException(tr("Redirected to non-HTTP URL: {0}", target))
                }
                u = target.toString()
                continue
            }
            return c
        }
    }

    fun getBytes(url: String): ByteArray = withRetry {
        val c = open(url, 0L, null)
        var ok = false
        try {
            val code = c.responseCode
            if (code != 200) throw HttpFail(code, "HTTP $code: $url")
            val enc = c.getHeaderField("Content-Encoding")?.trim()?.lowercase().orEmpty()
            val raw = c.inputStream
            val data = when {
                enc.isEmpty() || enc == "identity" -> raw.use { it.readBytes() }
                enc == "gzip" -> java.util.zip.GZIPInputStream(raw).use { it.readBytes() }
                else -> throw IOException(tr("Unsupported content encoding: {0}", enc))
            }
            ok = true
            data
        } finally {
            release(c, ok)
        }
    }

    fun getString(url: String) = String(getBytes(url), Charsets.UTF_8)

    fun sha1(data: ByteArray): String {
        val h = MessageDigest.getInstance("SHA-1").digest(data)
        return h.joinToString("") { "%02x".format(it) }
    }

    fun sha1File(f: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        f.inputStream().use { inp ->
            val buf = ByteArray(128 * 1024)
            while (true) {
                val n = inp.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Докачка возможна, если 206 совпадает с уже скачанной частью (длина, ETag или Last-Modified, Content-Range). */
    private fun canResume(c: HttpURLConnection, st: DlState, bodyLen: Long): Boolean {
        val total = st.total
        if (total < 0 || bodyLen < 0 || total != bodyLen + st.got) return false
        if (st.strong) {
            if (st.validator != c.getHeaderField("ETag")) return false
        } else {
            if (st.lastUrl != c.url.toString()) return false
            if (st.validator != c.getHeaderField("Last-Modified").orEmpty()) return false
        }
        val m = CONTENT_RANGE.find(c.getHeaderField("Content-Range").orEmpty()) ?: return false
        val start = m.groupValues[1].toLongOrNull() ?: return false
        val end = m.groupValues[2].toLongOrNull() ?: return false
        val tot = m.groupValues[3].toLongOrNull() ?: return false
        if (start != st.got || end < start || tot != total) return false
        return end - start + 1 == bodyLen
    }

    /** Одна попытка: рукопожатие докачки, потоковая запись во временный файл, SHA-1 на лету, замена целевого файла. */
    private fun attemptDownload(
        url: String, dest: File, sha1: String?,
        onProg: ((Long, Long) -> Unit)?, st: DlState
    ) {
        val parent = dest.absoluteFile.parentFile ?: File(".")
        while (true) {
            val resuming = st.validator != null && st.got > 0 && st.got < st.total && st.tmp?.length() == st.got
            val c = open(url, if (resuming) st.got else 0L, if (resuming) st.validator else null)
            var ok = false
            try {
                val code = c.responseCode
                if (resuming && code == 416) { st.discard(); continue }
                if (code / 100 != 2) throw HttpFail(code, "HTTP $code: $url")
                val enc = c.getHeaderField("Content-Encoding")?.trim()?.lowercase().orEmpty()
                val gzip = when {
                    enc.isEmpty() || enc == "identity" -> false
                    enc == "gzip" -> true
                    else -> throw IOException(tr("Unsupported content encoding: {0}", enc))
                }
                val len = c.getHeaderField("Content-Length")?.trim()?.toLongOrNull() ?: -1L
                if (resuming) {
                    if (code != 206 || gzip || !canResume(c, st, len)) { st.discard(); continue }
                } else {
                    st.discard()
                    st.tmp = File.createTempFile("vxd", ".tmp", parent)
                    st.digest = if (sha1 != null) MessageDigest.getInstance("SHA-1") else null
                    if (code == 200 && !gzip && len >= 0 &&
                        "bytes".equals(c.getHeaderField("Accept-Ranges")?.trim(), true)) {
                        val et = c.getHeaderField("ETag")
                        val strong = et?.takeIf { it.isNotBlank() && !it.startsWith("W/", true) }
                        val lm = c.getHeaderField("Last-Modified").orEmpty()
                        val v = strong ?: lm.takeIf { it.isNotBlank() }
                        if (v != null) {
                            st.total = len; st.validator = v; st.strong = strong != null
                            st.lastUrl = c.url.toString()
                        }
                    }
                }
                val reportTotal = if (gzip) -1L else if (resuming) st.total else len
                var lastRep = st.got
                var written = 0L
                java.io.FileOutputStream(st.tmp!!, resuming).use { out ->
                    var input: java.io.InputStream = c.inputStream
                    if (gzip) input = java.util.zip.GZIPInputStream(input)
                    input.use { inp ->
                        val buf = ByteArray(BUFFER_SIZE)
                        while (true) {
                            if (Thread.currentThread().isInterrupted) throw java.io.InterruptedIOException("Cancelled")
                            val n = inp.read(buf)
                            if (n < 0) break
                            try { out.write(buf, 0, n) } catch (we: IOException) { st.discard(); throw we }
                            st.digest?.update(buf, 0, n)
                            st.got += n
                            written += n
                            if (onProg != null && st.got - lastRep > 512 * 1024) {
                                lastRep = st.got
                                onProg(st.got, reportTotal)
                            }
                        }
                    }
                }
                ok = true
                if (!gzip && len >= 0 && written != len) throw IOException(tr("Unexpected file size: {0}, expected: {1}", written, len))
                val dg = st.digest
                if (sha1 != null && dg != null) {
                    val actual = dg.digest().joinToString("") { "%02x".format(it) }
                    if (!sha1.equals(actual, true)) {
                        st.discard()
                        throw IOException(tr("Checksum mismatch (SHA-1): expected={0}, actual={1}", sha1, actual))
                    }
                }
                val tf = st.tmp!!
                if (dest.exists()) dest.delete()
                if (!tf.renameTo(dest)) {
                    tf.copyTo(dest, true)
                    tf.delete()
                }
                st.tmp = null
                return
            } finally {
                release(c, ok)
            }
        }
    }

    fun download(
        url: String, dest: File, expectedSha1: String? = null,
        onProg: ((Long, Long) -> Unit)? = null
    ) {
        if (dest.isFile && expectedSha1 != null && sha1File(dest).equals(expectedSha1, true)) return
        dest.absoluteFile.parentFile?.mkdirs()
        val st = DlState()
        try {
            withRetry { attemptDownload(url, dest, expectedSha1, onProg, st) }
        } finally {
            st.discard()
        }
        onProg?.invoke(dest.length(), dest.length())
    }

    fun unzip(zip: File, dir: File) {
        dir.mkdirs()
        ZipInputStream(zip.inputStream().buffered()).use { z ->
            var e = z.nextEntry
            while (e != null) {
                if (!e.isDirectory && !e.name.startsWith("META-INF")) {
                    val f = File(dir, e.name).canonicalFile
                    if (f.path.startsWith(dir.canonicalPath + File.separator)) {
                        f.parentFile?.mkdirs()
                        f.outputStream().use { out -> z.copyTo(out) }
                    }
                }
                z.closeEntry()
                e = z.nextEntry
            }
        }
    }

    fun untarXz(file: File, dir: File) {
        dir.mkdirs()
        XZCompressorInputStream(file.inputStream().buffered()).use { xz ->
            TarArchiveInputStream(xz).use { t ->
                var e = t.nextEntry
                while (e != null) {
                    if (!e.isDirectory) {
                        val f = File(dir, e.name).canonicalFile
                        if (f.path.startsWith(dir.canonicalPath + File.separator)) {
                            f.parentFile?.mkdirs()
                            f.outputStream().use { out -> t.copyTo(out) }
                            if (e.mode and 0b111 != 0) f.setExecutable(true, false)
                        }
                    }
                    e = t.nextEntry
                }
            }
        }
    }
}
