package dev.voxelith.launcher.account

/** Сохранённый аккаунт. Все поля с умолчаниями: старый accounts.json читается без миграции. */
data class Account(
    val name: String = "",
    val uuid: String = "",
    val type: String = AccountType.OFFLINE,
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAt: Long = 0L,
    val id: String = ""
) {
    /** Ключ аккаунта: у старых без id это ник. */
    val key: String get() = id.ifEmpty { name }
}

object AccountType {
    const val OFFLINE = "offline"
    const val MICROSOFT = "microsoft"
}

/** Данные, которые получает игра при запуске. */
data class Session(val name: String, val uuid: String, val accessToken: String, val userType: String)
