package com.moonvpn.app.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.moonvpn.app.R
import com.moonvpn.app.core.ConfigStore
import com.moonvpn.app.core.ConfigUpdateManager
import com.moonvpn.app.core.CoreRuntime
import com.moonvpn.app.core.Engines
import com.moonvpn.app.core.Prefs
import com.moonvpn.app.core.Profile
import com.moonvpn.app.core.ShareLinkParser
import com.moonvpn.app.databinding.ActivityServersBinding
import com.moonvpn.app.databinding.DialogAddConfigBinding
import com.moonvpn.app.service.MoonVpnService
import com.moonvpn.app.service.VpnState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

class ServersActivity : AppCompatActivity() {
    private lateinit var binding: ActivityServersBinding
    private lateinit var adapter: ServerAdapter
    private val pingSemaphore = Semaphore(4)
    private var all: List<Profile> = emptyList()
    private var query: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityServersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = ServerAdapter(
            onClick = { select(it) },
            onPing = { ping(it) },
            onLongClick = { confirmDelete(it) }
        )
        binding.rv.layoutManager = LinearLayoutManager(this)
        binding.rv.adapter = adapter
        binding.btnBack.setOnClickListener { finish() }
        binding.btnAdd.setOnClickListener { showAddDialog() }
        binding.swipe.setColorSchemeResources(R.color.accent)
        binding.swipe.setOnRefreshListener { refresh() }
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString()?.trim().orEmpty()
                applyFilter()
            }
        })
        reload()
    }

    private fun reload() {
        lifecycleScope.launch {
            all = withContext(Dispatchers.IO) { ConfigStore.load(applicationContext) }
            applyFilter()
        }
    }

    private fun applyFilter() {
        val q = query.lowercase()
        val list = if (q.isEmpty()) all else all.filter {
            it.name.lowercase().contains(q) || it.host.lowercase().contains(q) ||
                it.protocol.contains(q) || it.source.lowercase().contains(q)
        }
        adapter.submit(list, Prefs.selectedId(this))
        binding.tvCount.text = getString(R.string.total_servers, all.size)
        binding.tvEmpty.isVisible = list.isEmpty()
        binding.tvEmpty.setText(if (all.isEmpty()) R.string.empty_servers else R.string.empty_search)
    }

    private fun select(p: Profile) {
        Prefs.setSelectedId(this, p.id)
        Prefs.setEngine(this, Engines.XRAY)
        adapter.setSelected(p.id)
        if (VpnState.status.value.isActive) {
            MoonVpnService.reconnectIfActive(this, p.id, Engines.XRAY)
        }
        Toast.makeText(this, R.string.server_selected, Toast.LENGTH_SHORT).show()
    }

    private fun ping(p: Profile) {
        if (adapter.pingState(p.id) == ServerAdapter.PING_RUNNING) return
        adapter.setPing(p.id, ServerAdapter.PING_RUNNING)
        lifecycleScope.launch {
            val r = withContext(Dispatchers.IO) {
                pingSemaphore.withPermit { CoreRuntime.ping(applicationContext, p) }
            }
            adapter.setPing(p.id, if (r > 0) r else ServerAdapter.PING_FAILED)
        }
    }

    private fun confirmDelete(p: Profile) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_confirm_title)
            .setMessage(getString(R.string.delete_confirm_msg, p.name))
            .setPositiveButton(R.string.delete) { _, _ -> delete(p) }
            .setNegativeButton(R.string.undo, null)
            .show()
    }

    private fun delete(p: Profile) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val list = ConfigStore.load(applicationContext).filter { it.id != p.id }
                ConfigStore.save(applicationContext, list)
                if (Prefs.selectedId(applicationContext) == p.id) {
                    Prefs.setSelectedId(applicationContext, list.firstOrNull()?.id)
                }
            }
            reload()
        }
    }

    private fun showAddDialog() {
        val b = DialogAddConfigBinding.inflate(LayoutInflater.from(this))
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_config)
            .setView(b.root)
            .setPositiveButton(R.string.add) { _, _ -> addConfig(b.etLink.text?.toString().orEmpty()) }
            .setNegativeButton(R.string.undo, null)
            .show()
    }

    private fun addConfig(text: String) {
        val link = text.trim()
        val profile = ShareLinkParser.parse(link) ?: run {
            Toast.makeText(this, R.string.add_config_invalid, Toast.LENGTH_SHORT).show()
            return
        }
        lifecycleScope.launch {
            val list = withContext(Dispatchers.IO) {
                all = ConfigStore.addManual(applicationContext, profile)
                all
            }
            Prefs.setSelectedId(this@ServersActivity, profile.id)
            Prefs.setEngine(this@ServersActivity, Engines.XRAY)
            adapter.setSelected(profile.id)
            query = ""
            binding.etSearch.setText("")
            applyFilter()
            Toast.makeText(this@ServersActivity, R.string.add_config_added, Toast.LENGTH_SHORT).show()
            if (VpnState.status.value.isActive) {
                MoonVpnService.reconnectIfActive(this@ServersActivity, profile.id, Engines.XRAY)
            }
        }
    }

    private fun refresh() {
        lifecycleScope.launch {
            val res = runCatching { ConfigUpdateManager.refresh(this@ServersActivity) }.getOrNull()
            binding.swipe.isRefreshing = false
            reload()
            val msg = when {
                res == null -> getString(R.string.refresh_none)
                res.fetched > 0 -> getString(R.string.refresh_done, res.fetched, res.total)
                else -> res.errors.firstOrNull()?.let { getString(R.string.refresh_failed_detail, it) }
                    ?: getString(R.string.refresh_none)
            }
            Toast.makeText(this@ServersActivity, msg, Toast.LENGTH_LONG).show()
        }
    }
}
