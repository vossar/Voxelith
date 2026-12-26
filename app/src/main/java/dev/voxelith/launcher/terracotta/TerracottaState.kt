package dev.voxelith.launcher.terracotta

import dev.voxelith.launcher.core.tr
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
        is Waiting -> tr("waiting")
        is HostScanning -> tr("looking for a world: open it to LAN")
        is HostStarting -> tr("creating the room")
        is HostOk -> tr("room is ready")
        is GuestConnecting -> tr("connecting")
        is GuestStarting -> tr("connecting")
        is GuestOk -> tr("connected")
        is Failure -> failText(type)
    }

    companion object {
        /** Порядок как у ZL2: PING_HOST_FAIL, PING_HOST_RST, GUEST_ET_CRASH, HOST_ET_CRASH, PING_SERVER_RST, SCAFFOLDING_INVALID_RESPONSE. */
        fun failText(type: Int): String = when (type) {
            0 -> tr("Could not join the room: it is closed or the network is unstable")
            1 -> tr("Lost connection to the room: it is closed or the network is unstable")
            2 -> tr("Could not join the room: EasyTier exited with an error, report it to the developers")
            3 -> tr("Could not create the room: EasyTier exited with an error, report it to the developers")
            4 -> tr("Room closed: you left the game world, so it closed automatically")
            5 -> tr("Invalid protocol: the host sent a bad response, report it to the developers")
            else -> tr("Error ({0})", type)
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
