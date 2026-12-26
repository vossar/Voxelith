package dev.voxelith.launcher.account.microsoft

import android.content.Context
import dev.voxelith.launcher.account.Account
import dev.voxelith.launcher.account.AccountProvider
import dev.voxelith.launcher.account.AccountType
import dev.voxelith.launcher.account.Session

/** Идентификатор приложения из Azure. Пока пусто: вход отключён. */
@Volatile var MS_CLIENT_ID: String = ""

object MicrosoftProvider : AccountProvider {
    override val type = AccountType.MICROSOFT
    override val title = "Microsoft"
    override val available: Boolean get() = MS_CLIENT_ID.isNotEmpty()

    override fun session(c: Context, acc: Account) =
        Session(acc.name, acc.uuid, acc.accessToken, "msa")
}
