package dev.voxelith.launcher.account

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

object Accounts {
    private val gson = Gson()

    private fun file(c: Context) = File(c.filesDir, "accounts.json")

    fun list(c: Context): MutableList<Account> {
        val f = file(c)
        if (!f.exists()) return mutableListOf()
        return try {
            gson.fromJson<MutableList<Account>>(f.readText(), object : TypeToken<MutableList<Account>>() {}.type)
                ?: mutableListOf()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun save(c: Context, l: List<Account>) = file(c).writeText(gson.toJson(l))

    fun find(c: Context, key: String): Account? = list(c).firstOrNull { it.key == key }

    fun displayName(c: Context, key: String): String = find(c, key)?.name ?: key

    /** Оффлайн-аккаунт по нику. Возвращает ключ. */
    fun add(c: Context, name: String): String {
        val acc = Account(name = name, uuid = OfflineProvider.uuidFor(name), id = AccountType.OFFLINE + ":" + name)
        put(c, acc)
        return acc.key
    }

    fun put(c: Context, acc: Account) {
        val l = list(c)
        l.removeAll { it.key == acc.key || (it.type == acc.type && it.name == acc.name) }
        l.add(0, acc)
        save(c, l)
    }

    fun remove(c: Context, key: String) {
        val l = list(c)
        l.removeAll { it.key == key }
        save(c, l)
    }

    /** Единая точка: что отдать игре для выбранного аккаунта. */
    fun session(c: Context, key: String): Session {
        val acc = find(c, key) ?: Account(name = key, uuid = OfflineProvider.uuidFor(key))
        return AccountProviders.of(acc.type).session(c, acc)
    }
}
