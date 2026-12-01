package com.example.melayang

import android.content.Context

/**
 * Penyimpanan pintasan sederhana di SharedPreferences.
 * Format: satu baris per pintasan, "nama<TAB>target".
 * Target bisa berupa package name aplikasi (mis. com.whatsapp) atau URL (https://...).
 */
object ShortcutStore {
    data class Item(val name: String, val target: String)

    private const val PREFS = "melayang"
    private const val KEY = "shortcuts"

    fun load(ctx: Context): List<Item> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
        return raw.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val parts = line.split("\t", limit = 2)
            if (parts.size == 2) Item(parts[0], parts[1]) else null
        }
    }

    fun add(ctx: Context, name: String, target: String) {
        val items = load(ctx) + Item(clean(name), clean(target))
        save(ctx, items)
    }

    fun remove(ctx: Context, index: Int) {
        val items = load(ctx).toMutableList()
        if (index in items.indices) {
            items.removeAt(index)
            save(ctx, items)
        }
    }

    private fun save(ctx: Context, items: List<Item>) {
        val raw = items.joinToString("\n") { "${it.name}\t${it.target}" }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, raw).apply()
    }

    private fun clean(s: String) = s.replace(Regex("[\\t\\r\\n]"), " ").trim()
}
