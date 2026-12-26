package dev.voxelith.launcher.account

import android.content.Context
import dev.voxelith.launcher.account.microsoft.MicrosoftProvider
import java.util.UUID

/** Тип аккаунта = провайдер. Новый тип добавляется классом и одной строкой в AccountProviders.all. */
interface AccountProvider {
    val type: String
    val title: String
    val available: Boolean get() = true
    fun session(c: Context, acc: Account): Session
}

object OfflineProvider : AccountProvider {
    override val type = AccountType.OFFLINE
    override val title = "Offline"

    fun uuidFor(name: String): String =
        UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(Charsets.UTF_8)).toString()

    override fun session(c: Context, acc: Account) =
        Session(acc.name, acc.uuid.ifEmpty { uuidFor(acc.name) }, "0", "legacy")
}

object AccountProviders {
    val all: List<AccountProvider> = listOf(OfflineProvider, MicrosoftProvider)
    fun of(type: String): AccountProvider = all.firstOrNull { it.type == type } ?: OfflineProvider
}
