package com.moonvpn.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.moonvpn.app.BuildConfig
import com.moonvpn.app.R
import com.moonvpn.app.core.ConfigFetcher
import com.moonvpn.app.core.ConfigUpdateManager
import com.moonvpn.app.core.CoreRuntime
import com.moonvpn.app.core.Prefs
import com.moonvpn.app.core.ShareLinkParser
import com.moonvpn.app.databinding.ActivitySettingsBinding
import com.moonvpn.app.databinding.ItemSourceRowBinding
import com.moonvpn.app.service.MoonVpnService
import com.moonvpn.app.service.VpnState
import com.moonvpn.app.update.AppUpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding
    private lateinit var updateUi: UpdateDialogController
    private var refreshJob: Job? = null
    private var loading = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        updateUi = UpdateDialogController(this)

        binding.btnBack.setOnClickListener { finish() }
        binding.tvVersion.text = getString(R.string.app_version, BuildConfig.VERSION_NAME)

        loading = true
        binding.swBypass.isChecked = Prefs.bypassIran(this)
        binding.swIpv6.isChecked = Prefs.ipv6(this)
        binding.swLocalDns.isChecked = Prefs.localDns(this)
        binding.swAuto.isChecked = Prefs.autoUpdate(this)
        binding.etDns.setText(Prefs.vpnDns(this))
        loading = false

        binding.swBypass.setOnCheckedChangeListener { _, v -> Prefs.setBypassIran(this, v); restartIfActive() }
        binding.swIpv6.setOnCheckedChangeListener { _, v -> Prefs.setIpv6(this, v); restartIfActive() }
        binding.swLocalDns.setOnCheckedChangeListener { _, v -> Prefs.setLocalDns(this, v); restartIfActive() }
        binding.swAuto.setOnCheckedChangeListener { _, v -> Prefs.setAutoUpdate(this, v) }
        binding.etDns.setOnFocusChangeListener { _, hasFocus -> if (!hasFocus) saveDns() }

        binding.btnAddChannel.setOnClickListener { addChannel() }
        binding.btnAddSub.setOnClickListener { addSub() }
        binding.btnResetChannels.setOnClickListener {
            Prefs.setChannels(this, Prefs.DEFAULT_CHANNELS)
            rebuildSources()
            Toast.makeText(this, R.string.default_channels_restored, Toast.LENGTH_SHORT).show()
        }
        binding.btnRefreshNow.setOnClickListener { refreshNow() }
        binding.btnCheckUpdate.setOnClickListener { checkAppUpdate() }
        binding.rowTelegram.setOnClickListener { openUrl("https://t.me/Sinasrcv") }
        binding.rowEmail.setOnClickListener { openUrl("mailto:farojen212@gmail.com") }

        rebuildSources()

        lifecycleScope.launch {
            val v = withContext(Dispatchers.IO) {
                runCatching {
                    CoreRuntime.ensureEnv(applicationContext)
                    CoreRuntime.version()
                }.getOrDefault("")
            }
            binding.tvCore.text = getString(R.string.core_version, v.ifBlank { "-" })
        }
    }

    override fun onPause() {
        super.onPause()
        saveDns()
        updateLastUpdate()
    }

    override fun onDestroy() {
        updateUi.dismiss()
        super.onDestroy()
    }

    private fun restartIfActive() {
        if (VpnState.status.value.phase == VpnState.Phase.CONNECTED) {
            MoonVpnService.reconnectIfActive(this)
            Toast.makeText(this, R.string.updating_other, Toast.LENGTH_SHORT).show()
        }
    }

    private fun saveDns() {
        val v = binding.etDns.text?.toString()?.trim().orEmpty()
        if (!ShareLinkParser.isIp(v)) {
            binding.etDns.error = getString(R.string.dns_invalid)
            return
        }
        binding.etDns.error = null
        if (Prefs.vpnDns(this) != v) {
            Prefs.setVpnDns(this, v)
            restartIfActive()
        }
    }

    private fun rebuildSources() {
        binding.llChannels.removeAllViews()
        val channels = Prefs.channels(this)
        if (channels.isEmpty()) {
            addSourceRow(binding.llChannels, getString(R.string.no_channels), null)
        }
        channels.forEach { ch ->
            addSourceRow(binding.llChannels, "@$ch") {
                Prefs.setChannels(this, Prefs.channels(this) - ch)
                rebuildSources()
            }
        }
        binding.llSubs.removeAllViews()
        val subs = Prefs.subscriptions(this)
        subs.forEach { url ->
            addSourceRow(binding.llSubs, url) {
                Prefs.setSubscriptions(this, Prefs.subscriptions(this) - url)
                rebuildSources()
            }
        }
        updateLastUpdate()
    }

    private fun addSourceRow(container: LinearLayout, text: String, onRemove: (() -> Unit)?) {
        val row = ItemSourceRowBinding.inflate(layoutInflater, container, false)
        row.tvSource.text = text
        if (onRemove == null) {
            row.btnRemove.visibility = View.GONE
        } else {
            row.btnRemove.setOnClickListener { onRemove() }
        }
        container.addView(row.root)
    }

    private fun addChannel() {
        val ch = ConfigFetcher.normalizeChannel(binding.etChannel.text?.toString().orEmpty())
        if (ch == null) {
            Toast.makeText(this, R.string.invalid_source, Toast.LENGTH_SHORT).show()
            return
        }
        val cur = Prefs.channels(this)
        if (ch in cur) {
            Toast.makeText(this, R.string.duplicate_source, Toast.LENGTH_SHORT).show()
            return
        }
        Prefs.setChannels(this, cur + ch)
        binding.etChannel.setText("")
        rebuildSources()
        Toast.makeText(this, getString(R.string.added) + ": @" + ch, Toast.LENGTH_SHORT).show()
    }

    private fun addSub() {
        val url = binding.etSub.text?.toString()?.trim().orEmpty()
        val valid = (url.startsWith("http://", true) || url.startsWith("https://", true)) && url.length > 10
        if (!valid) {
            Toast.makeText(this, R.string.invalid_source, Toast.LENGTH_SHORT).show()
            return
        }
        val cur = Prefs.subscriptions(this)
        if (url in cur) {
            Toast.makeText(this, R.string.duplicate_source, Toast.LENGTH_SHORT).show()
            return
        }
        Prefs.setSubscriptions(this, cur + url)
        binding.etSub.setText("")
        rebuildSources()
        Toast.makeText(this, R.string.added, Toast.LENGTH_SHORT).show()
    }

    private fun updateLastUpdate() {
        val ts = Prefs.lastConfigUpdate(this)
        binding.tvLastUpdate.text = getString(
            R.string.last_update,
            if (ts > 0) UiFormat.dateTime(ts) else getString(R.string.never)
        )
    }

    private fun refreshNow() {
        if (refreshJob?.isActive == true) return
        binding.btnRefreshNow.isEnabled = false
        binding.btnRefreshNow.text = getString(R.string.refreshing)
        refreshJob = lifecycleScope.launch {
            val res = runCatching { ConfigUpdateManager.refresh(this@SettingsActivity) }.getOrNull()
            binding.btnRefreshNow.isEnabled = true
            binding.btnRefreshNow.text = getString(R.string.refresh_now)
            updateLastUpdate()
            val msg = when {
                res == null -> getString(R.string.refresh_none)
                res.fetched > 0 -> getString(R.string.refresh_done, res.fetched, res.total)
                else -> res.errors.firstOrNull()?.let { getString(R.string.refresh_failed_detail, it) }
                    ?: getString(R.string.refresh_none)
            }
            Toast.makeText(this@SettingsActivity, msg, Toast.LENGTH_LONG).show()
        }
    }

    private fun checkAppUpdate() {
        binding.btnCheckUpdate.isEnabled = false
        binding.btnCheckUpdate.text = getString(R.string.checking_update)
        lifecycleScope.launch {
            val result = runCatching { AppUpdateChecker.check(this@SettingsActivity) }
            binding.btnCheckUpdate.isEnabled = true
            binding.btnCheckUpdate.text = getString(R.string.check_update)
            val info = result.getOrNull()
            if (info == null) {
                val msg = if (result.isFailure) R.string.check_update_failed else R.string.no_update
                Toast.makeText(this@SettingsActivity, msg, Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (info.version == Prefs.skippedUpdateVersion(this@SettingsActivity)) {
                Prefs.setSkippedUpdateVersion(this@SettingsActivity, null)
            }
            updateUi.show(info)
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
        }
    }
}
