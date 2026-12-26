package dev.voxelith.launcher.account.microsoft

import dev.voxelith.launcher.core.tr
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.voxelith.launcher.account.Account
import dev.voxelith.launcher.account.AccountType
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MsAuthException(val stage: String, message: String, val needRelogin: Boolean = false) : Exception(message)

data class MsDeviceCode(val userCode: String, val deviceCode: String, val verificationUri: String, val expiresIn: Int, val interval: Int)
data class MsTokens(val access: String, val refresh: String, val expiresIn: Int)

/** Вход Microsoft по коду устройства: Microsoft -> Xbox Live -> XSTS -> Minecraft. Блокирующие вызовы: запускать в Dispatchers.IO. */
object MicrosoftAuth {
    private const val TENANT = "https://login.microsoftonline.com/consumers/oauth2/v2.0"
    private const val SCOPE = "XboxLive.signin offline_access openid profile email"
    private const val MC = "https://api.minecraftservices.com"
    private const val FORM = "application/x-www-form-urlencoded"

    private class Resp(val code: Int, val body: String)

    private fun request(url: String, method: String, body: String?, contentType: String?, bearer: String? = null): Resp {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 12000
            c.readTimeout = 20000
            c.setRequestProperty("Accept", "application/json")
            if (bearer != null) c.setRequestProperty("Authorization", "Bearer $bearer")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", contentType ?: "application/json")
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            return Resp(code, text)
        } finally {
            c.disconnect()
        }
    }

    private fun form(vararg p: Pair<String, String>) =
        p.joinToString("&") { URLEncoder.encode(it.first, "UTF-8") + "=" + URLEncoder.encode(it.second, "UTF-8") }

    private fun obj(s: String): JsonObject = runCatching { JsonParser.parseString(s).asJsonObject }.getOrDefault(JsonObject())
    private fun JsonObject.str(k: String): String? = get(k)?.takeIf { it.isJsonPrimitive }?.asString

    private fun <T> retry(times: Int = 3, block: () -> T): T {
        var last: IOException? = null
        repeat(times) { i ->
            try {
                return block()
            } catch (e: IOException) {
                last = e
                if (i < times - 1) Thread.sleep(700L * (i + 1))
            }
        }
        throw MsAuthException("network", tr("Cannot reach Microsoft servers: ") + (last?.message ?: ""))
    }

    private fun clientId(): String {
        if (MS_CLIENT_ID.isEmpty()) throw MsAuthException("config", tr("Microsoft sign-in is not configured: no client_id"))
        return MS_CLIENT_ID
    }

    /** Шаг 1: получить код, который пользователь вводит на странице Microsoft. */
    fun startDeviceCode(): MsDeviceCode {
        val r = retry { request("$TENANT/devicecode", "POST", form("client_id" to clientId(), "scope" to SCOPE), FORM) }
        val o = obj(r.body)
        if (r.code != 200) throw MsAuthException("devicecode", o.str("error_description") ?: "HTTP ${r.code}")
        val user = o.str("user_code") ?: throw MsAuthException("devicecode", tr("Empty server response"))
        val dev = o.str("device_code") ?: throw MsAuthException("devicecode", tr("Empty server response"))
        return MsDeviceCode(
            user, dev,
            o.str("verification_uri") ?: "https://www.microsoft.com/link",
            o.get("expires_in")?.asInt ?: 900,
            o.get("interval")?.asInt ?: 5
        )
    }

    /** Шаг 2: ждать, пока пользователь введёт код. Отмена корутины прерывает опрос. */
    suspend fun pollTokens(dc: MsDeviceCode): MsTokens {
        val id = clientId()
        var interval = dc.interval * 1000L
        val end = System.currentTimeMillis() + dc.expiresIn * 1000L
        var failures = 0
        while (System.currentTimeMillis() < end) {
            delay(interval)
            currentCoroutineContext().ensureActive()
            try {
                val r = request(
                    "$TENANT/token", "POST",
                    form("grant_type" to "urn:ietf:params:oauth:grant-type:device_code", "device_code" to dc.deviceCode, "client_id" to id),
                    FORM
                )
                failures = 0
                val o = obj(r.body)
                val at = o.str("access_token")
                if (r.code == 200 && at != null) {
                    return MsTokens(at, o.str("refresh_token") ?: "", o.get("expires_in")?.asInt ?: 0)
                }
                when (val err = o.str("error")) {
                    "authorization_pending" -> {}
                    "slow_down" -> interval += 5000L
                    "authorization_declined" -> throw MsAuthException("poll", tr("Sign-in was declined on the Microsoft page"))
                    "expired_token", "bad_verification_code" -> throw MsAuthException("poll", tr("The code expired, start signing in again"))
                    else -> throw MsAuthException("poll", o.str("error_description") ?: (err ?: "HTTP ${r.code}"))
                }
            } catch (e: IOException) {
                failures++
                if (failures > 5) throw MsAuthException("network", tr("Cannot reach Microsoft servers: {0}", e.message))
            }
        }
        throw MsAuthException("poll", tr("Time to enter the code ran out, start signing in again"))
    }

    fun refreshTokens(refresh: String): MsTokens {
        val r = retry {
            request("https://login.live.com/oauth20_token.srf", "POST",
                form("client_id" to clientId(), "refresh_token" to refresh, "grant_type" to "refresh_token"), FORM)
        }
        val o = obj(r.body)
        val at = o.str("access_token")
        if (r.code != 200 || at == null) {
            val err = o.str("error")
            throw MsAuthException("refresh", o.str("error_description") ?: "HTTP ${r.code}",
                needRelogin = err == "invalid_grant" || err == "interaction_required")
        }
        return MsTokens(at, o.str("refresh_token") ?: refresh, o.get("expires_in")?.asInt ?: 0)
    }

    /** Xbox Live: токен и uhs. Как у ZL2: при 400 повторяем без префикса "d=". */
    private fun xbl(msAccess: String): Pair<String, String> {
        fun call(ticket: String): Resp {
            val body = """{"Properties":{"AuthMethod":"RPS","SiteName":"user.auth.xboxlive.com","RpsTicket":"$ticket"},"RelyingParty":"http://auth.xboxlive.com","TokenType":"JWT"}"""
            return retry { request("https://user.auth.xboxlive.com/user/authenticate", "POST", body, "application/json") }
        }
        var r = call("d=$msAccess")
        if (r.code == 400) r = call(msAccess)
        if (r.code != 200) throw MsAuthException("xbox", "Xbox Live: HTTP ${r.code}")
        val o = obj(r.body)
        val uhs = o.getAsJsonObject("DisplayClaims")?.getAsJsonArray("xui")?.firstOrNull()?.asJsonObject?.str("uhs")
        val token = o.str("Token")
        if (token == null || uhs == null) throw MsAuthException("xbox", tr("Unexpected Xbox Live response"))
        return token to uhs
    }

    private class Xsts(val token: String, val uhs: String)

    private fun xsts(xblToken: String, uhs: String): Xsts {
        val body = """{"Properties":{"SandboxId":"RETAIL","UserTokens":["$xblToken"]},"RelyingParty":"rp://api.minecraftservices.com/","TokenType":"JWT"}"""
        val r = retry { request("https://xsts.auth.xboxlive.com/xsts/authorize", "POST", body, "application/json") }
        val o = obj(r.body)
        if (r.code != 200) {
            val x = o.get("XErr")?.takeIf { it.isJsonPrimitive }?.asString
            throw MsAuthException("xsts", when (x) {
                "2148916227" -> tr("The Xbox account is banned")
                "2148916229" -> tr("The Xbox account is restricted: check the settings on xbox.com")
                "2148916233" -> tr("This Microsoft account has no Xbox profile. Create one on xbox.com")
                "2148916234" -> tr("Accept the Xbox terms of use on xbox.com")
                "2148916235" -> tr("Xbox Live is not available in the account's country")
                "2148916236" -> tr("The account needs Xbox age verification")
                "2148916237" -> tr("The account reached its play time limit")
                "2148916238" -> tr("Child account: add it to a family group and allow online games")
                else -> "Xbox XSTS: HTTP ${r.code}" + (if (x != null) " (XErr $x)" else "")
            })
        }
        val t = o.str("Token") ?: throw MsAuthException("xsts", tr("Unexpected Xbox XSTS response"))
        return Xsts(t, uhs)
    }

    private fun minecraft(x: Xsts): Pair<String, Int> {
        val body = """{"identityToken":"XBL3.0 x=${x.uhs};${x.token}"}"""
        val r = retry { request("$MC/authentication/login_with_xbox", "POST", body, "application/json") }
        val o = obj(r.body)
        val at = o.str("access_token")
        if (r.code == 429) throw MsAuthException("minecraft", tr("Too many requests to Minecraft Services, wait a few minutes"))
        if (r.code == 403) throw MsAuthException("minecraft", tr("Minecraft Services rejected the request (the IP may be blocked: turn off VPN or Tor)"))
        if (r.code != 200 || at == null) throw MsAuthException("minecraft", "Minecraft Services: HTTP ${r.code}")
        return at to (o.get("expires_in")?.asInt ?: 86400)
    }

    /** Как verifyGameOwnership у ZL2: пустой список entitlements = Java Edition не куплена. */
    private fun ownsGame(mc: String) {
        val r = retry { request("$MC/entitlements/mcstore", "GET", null, null, mc) }
        if (r.code != 200) throw MsAuthException("minecraft", tr("Purchase check: HTTP {0}", r.code))
        val items = obj(r.body).getAsJsonArray("items")
        if (items == null || items.size() == 0) throw MsAuthException("minecraft", tr("Minecraft: Java Edition is not purchased on this account"))
    }

    private fun profile(mc: String): Pair<String, String> {
        val r = retry { request("$MC/minecraft/profile", "GET", null, null, mc) }
        if (r.code == 404) throw MsAuthException("profile", tr("This account has no Minecraft: Java Edition"))
        val o = obj(r.body)
        val id = o.str("id")
        val name = o.str("name")
        if (r.code != 200 || id == null || name == null) throw MsAuthException("profile", tr("Minecraft profile: HTTP {0}", r.code))
        return id to name
    }

    /** Шаг 3: из токенов Microsoft собрать аккаунт (токен Minecraft, ник, uuid без дефисов). */
    fun login(t: MsTokens): Account {
        val (xt, uhs) = xbl(t.access)
        val x = xsts(xt, uhs)
        val (mc, exp) = minecraft(x)
        ownsGame(mc)
        val (uuid, name) = profile(mc)
        return Account(
            name = name, uuid = uuid, type = AccountType.MICROSOFT,
            accessToken = mc, refreshToken = t.refresh,
            expiresAt = System.currentTimeMillis() + exp * 1000L - 60_000L,
            id = uuid
        )
    }

    fun refresh(acc: Account): Account = login(refreshTokens(acc.refreshToken))

    /** Токен жив больше 5 минут: вернуть как есть, иначе обновить. */
    fun ensureFresh(acc: Account): Account {
        if (acc.type != AccountType.MICROSOFT || acc.refreshToken.isEmpty()) return acc
        if (acc.expiresAt - System.currentTimeMillis() > 300_000L) return acc
        return refresh(acc)
    }
}
