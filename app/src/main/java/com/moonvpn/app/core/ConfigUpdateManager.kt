package com.moonvpn.app.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ConfigUpdateManager {
    data class Result(
        val fetched: Int,
        val total: Int,
        val sourcesOk: Int,
        val sourcesFailed: Int,
        val errors: List<String>
    )

    suspend fun refresh(ctx: Context, onProgress: ((String) -> Unit)? = null): Result =
        withContext(Dispatchers.IO) {
            val app = ctx.applicationContext
            val channels = Prefs.channels(app)
            val subs = Prefs.subscriptions(app)
            val incoming = ArrayList<Profile>()
            var ok = 0
            var failed = 0
            val errors = ArrayList<String>()

            for (ch in channels) {
                try {
                    onProgress?.invoke("@$ch")
                    incoming += ConfigFetcher.fetchChannel(ch)
                    ok++
                } catch (e: Exception) {
                    failed++
                    errors += "@$ch: ${e.message ?: e.javaClass.simpleName}"
                }
            }
            for (url in subs) {
                try {
                    onProgress?.invoke(ConfigFetcher.hostOf(url))
                    incoming += ConfigFetcher.fetchSubscription(url)
                    ok++
                } catch (e: Exception) {
                    failed++
                    errors += "${ConfigFetcher.hostOf(url)}: ${e.message ?: e.javaClass.simpleName}"
                }
            }

            val wireGuard = ArrayList<Profile>()
            for (url in ConfigFetcher.FREE_WIREGUARD_SOURCES) {
                try {
                    onProgress?.invoke(ConfigFetcher.hostOf(url))
                    wireGuard += ConfigFetcher.fetchWireGuardList(url)
                    ok++
                } catch (e: Exception) {
                    failed++
                    errors += "${ConfigFetcher.hostOf(url)}: ${e.message ?: e.javaClass.simpleName}"
                }
            }
            incoming += wireGuard.distinctBy { it.id }.take(ConfigFetcher.MAX_FREE_WIREGUARD)

            val merged = ConfigStore.replaceFetched(app, incoming)
            if (incoming.isNotEmpty()) {
                Prefs.setLastConfigUpdate(app, System.currentTimeMillis())
            }
            val selected = Prefs.selectedId(app)
            if (selected.isEmpty() || merged.none { it.id == selected }) {
                val first = merged.firstOrNull()
                Prefs.setSelectedId(app, first?.id)
            }
            Result(incoming.size, merged.size, ok, failed, errors)
        }
}
