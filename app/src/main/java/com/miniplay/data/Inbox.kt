package com.miniplay.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * BİLDİRİM KUTUSU
 * Ekranda kısa süre görünen her bildirim (rozet, görev, rekor, seri, etkinlik) burada saklanır;
 * ana ekrandaki 🔔 düğmesinden geçmişe bakılabilir. En fazla 40 kayıt tutulur.
 */
data class InboxItem(val time: Long, val emoji: String, val kicker: String, val title: String, val reward: Int, val color: Long)

object Inbox {
    private const val MAX = 40
    private var app: Context? = null
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun init(c: Context) { app = c.applicationContext }
    private fun prefs(c: Context) = c.getSharedPreferences(SaveFiles.INBOX, Context.MODE_PRIVATE)
    private fun clean(s: String) = s.replace("|", "/").replace("\n", " ")

    fun add(n: Notice) {
        val c = app ?: return
        val line = listOf(System.currentTimeMillis(), clean(n.emoji), clean(n.kicker), clean(n.title), n.reward, n.color).joinToString("|")
        val list = (listOf(line) + raw(c)).take(MAX)
        prefs(c).edit().putString("items", list.joinToString("\n")).apply()
        _version.value++
    }

    private fun raw(c: Context) = prefs(c).getString("items", "").orEmpty().split("\n").filter { it.isNotBlank() }

    fun items(c: Context): List<InboxItem> = raw(c).mapNotNull {
        val p = it.split("|")
        if (p.size < 6) null else InboxItem(p[0].toLongOrNull() ?: 0, p[1], p[2], p[3], p[4].toIntOrNull() ?: 0, p[5].toLongOrNull() ?: 0xFFFFD54F)
    }

    fun unread(c: Context): Int { val seen = prefs(c).getLong("seen", 0); return items(c).count { it.time > seen } }
    fun markAllRead(c: Context) { prefs(c).edit().putLong("seen", System.currentTimeMillis()).apply(); _version.value++ }
    fun clear(c: Context) { prefs(c).edit().remove("items").apply(); _version.value++ }
}
