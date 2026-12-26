package dev.voxelith.launcher.terracotta

import org.json.JSONObject

enum class TcKind { HOST, LOCAL, GUEST }

data class TcProfile(val machineId: String?, val name: String?, val vendor: String, val kind: TcKind)

/** Состояние Terracotta из getState() (JSON). index растёт при каждой смене состояния. */
sealed class TcState(val index: Int, val state: String) {
    class Waiting(i: Int, s: String) : TcState(i, s)
    class HostScanning(i: Int, s: String) : TcState(i, s)
    class HostStarting(i: Int, s: String) : TcState(i, s)
    class HostOk(i: Int, s: String, val code: String, val profiles: List<TcProfile>) : TcState(i, s)
    class GuestConnecting(i: Int, s: String) : TcState(i, s)
    class GuestStarting(i: Int, s: String, val difficulty: String) : TcState(i, s)
    class GuestOk(i: Int, s: String, val url: String?, val profiles: List<TcProfile>) : TcState(i, s)
    class Failure(i: Int, s: String, val type: Int) : TcState(i, s)

    fun label(): String = when (this) {
        is Waiting -> "ожидание"
        is HostScanning -> "ищу мир: откройте его для сети"
        is HostStarting -> "создаю комнату"
        is HostOk -> "комната готова"
        is GuestConnecting -> "подключаюсь"
        is GuestStarting -> "подключаюсь"
        is GuestOk -> "подключено"
        is Failure -> failText(type)
    }

    companion object {
        /** Порядок как у ZL2: PING_HOST_FAIL, PING_HOST_RST, GUEST_ET_CRASH, HOST_ET_CRASH, PING_SERVER_RST, SCAFFOLDING_INVALID_RESPONSE. */
        fun failText(type: Int): String = when (type) {
            0 -> "Не удалось войти в комнату: комната закрыта или сеть нестабильна"
            1 -> "Связь с комнатой потеряна: комната закрыта или сеть нестабильна"
            2 -> "Не удалось войти в комнату: EasyTier завершился с ошибкой, сообщите об этом разработчикам"
            3 -> "Не удалось создать комнату: EasyTier завершился с ошибкой, сообщите об этом разработчикам"
            4 -> "Комната закрыта: вы вышли из игрового мира, комната закрылась автоматически"
            5 -> "Неверный протокол: хост прислал недопустимый ответ, сообщите об этом разработчикам"
            else -> "Ошибка ($type)"
        }

        private fun profiles(o: JSONObject): List<TcProfile> {
            val a = o.optJSONArray("profiles") ?: return emptyList()
            val out = ArrayList<TcProfile>()
            for (n in 0 until a.length()) {
                val p = a.optJSONObject(n) ?: continue
                val kind = runCatching { TcKind.valueOf(p.optString("kind", "GUEST")) }.getOrDefault(TcKind.GUEST)
                out.add(TcProfile(p.optString("machine_id").ifEmpty { null }, p.optString("name").ifEmpty { null }, p.optString("vendor", ""), kind))
            }
            return out
        }

        fun parse(json: String): TcState? = runCatching {
            val o = JSONObject(json)
            val i = o.optInt("index", -1)
            when (val s = o.optString("state")) {
                "waiting" -> Waiting(i, s)
                "host-scanning" -> HostScanning(i, s)
                "host-starting" -> HostStarting(i, s)
                "host-ok" -> HostOk(i, s, o.optString("room", ""), profiles(o))
                "guest-connecting" -> GuestConnecting(i, s)
                "guest-starting" -> GuestStarting(i, s, o.optString("difficulty", "UNKNOWN"))
                "guest-ok" -> GuestOk(i, s, o.optString("url").ifEmpty { null }, profiles(o))
                "exception" -> Failure(i, s, o.optInt("type", -1))
                else -> null
            }
        }.getOrNull()
    }
}
