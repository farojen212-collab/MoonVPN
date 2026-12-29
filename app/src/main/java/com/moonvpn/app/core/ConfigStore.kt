package com.moonvpn.app.core

import android.content.Context
import org.json.JSONArray
import java.io.File

object ConfigStore {
    private const val FILE = "profiles.json"
    private const val MAX_PROFILES = 1500

    @Synchronized
    fun load(ctx: Context): List<Profile> {
        val f = File(ctx.filesDir, FILE)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { Profile.fromJson(it) } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun save(ctx: Context, profiles: List<Profile>) {
        val arr = JSONArray()
        profiles.forEach { arr.put(it.toJson()) }
        val f = File(ctx.filesDir, FILE)
        val tmp = File(ctx.filesDir, "$FILE.tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(f)) {
            f.writeText(arr.toString())
            tmp.delete()
        }
    }

    /**
     * Replaces auto-fetched profiles with [incoming] while keeping manually added ones.
     * An empty [incoming] never wipes the existing list.
     */
    @Synchronized
    fun replaceFetched(ctx: Context, incoming: List<Profile>): List<Profile> {
        val existing = load(ctx)
        if (incoming.isEmpty()) return existing
        val manual = existing.filter { it.source == Profile.SOURCE_MANUAL }
        val merged = ArrayList<Profile>()
        val seen = HashSet<String>()
        for (p in incoming + manual) {
            if (seen.add(p.id)) merged.add(p)
            if (merged.size >= MAX_PROFILES) break
        }
        save(ctx, merged)
        return merged
    }

    @Synchronized
    fun addManual(ctx: Context, profile: Profile): List<Profile> {
        val existing = load(ctx)
        if (existing.any { it.id == profile.id }) return existing
        val merged = listOf(profile.copy(source = Profile.SOURCE_MANUAL)) + existing
        save(ctx, merged)
        return merged
    }

    fun findSelected(ctx: Context, profiles: List<Profile> = load(ctx)): Profile? =
        profiles.firstOrNull { it.id == Prefs.selectedId(ctx) }
}
