package com.moonvpn.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.moonvpn.app.R
import com.moonvpn.app.core.ConfigStore
import com.moonvpn.app.core.ConfigUpdateManager
import com.moonvpn.app.core.Prefs
import com.moonvpn.app.core.Profile
import com.moonvpn.app.databinding.ActivityMainBinding
import com.moonvpn.app.service.MoonVpnService
import com.moonvpn.app.service.VpnState
import com.moonvpn.app.update.AppUpdateChecker
import com.moonvpn.app.update.DailyWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var updateUi: UpdateDialogController
    private var updateInfo: AppUpdateChecker.ReleaseInfo? = null
    private var refreshJob: Job? = null
    private var pendingStartProfileId: String? = null
    private var lastErrorShown: String = ""
    private var selectedProfile: Profile? = null

    private val vpnPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            if (res.resultCode == RESULT_OK) {
                pendingStartProfileId?.let { MoonVpnService.start(this, it) }
            } else if (pendingStartProfileId != null) {
                Toast.makeText(this, R.string.err_permission_denied, Toast.LENGTH_SHORT).show()
            }
            pendingStartProfileId = null
        }

    private val notifPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        updateUi = UpdateDialogController(this)

        binding.btnPower.setOnClickListener { onPowerClick() }
        binding.cardServer.setOnClickListener { startActivity(Intent(this, ServersActivity::class.java)) }
        binding.btnServers.setOnClickListener { startActivity(Intent(this, ServersActivity::class.java)) }
        binding.btnSettings.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.btnRefresh.setOnClickListener { refreshConfigs(manual = true) }
        binding.btnUpdate.setOnClickListener { updateInfo?.let { updateUi.show(it) } ?: checkAppUpdate(true) }
        binding.btnUpdateAction.setOnClickListener { updateInfo?.let { updateUi.show(it) } }
        binding.tvFooterTelegram.setOnClickListener { openUrl("https://t.me/Sinasrcv") }
        binding.tvFooterEmail.setOnClickListener { openUrl("mailto:farojen212@gmail.com") }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        DailyWorker.schedule(this)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { VpnState.status.collect { render(it) } }
                launch {
                    while (isActive) {
                        delay(1000)
                        if (VpnState.status.value.phase == VpnState.Phase.CONNECTED) render(VpnState.status.value)
                    }
                }
            }
        }
        if (savedInstanceState == null) checkAppUpdate(showToastIfNone = false, promptDialog = true)
    }

    override fun onResume() {
        super.onResume()
        reloadSelected()
        render(VpnState.status.value)
        if (ConfigStore.load(this).isEmpty() && refreshJob?.isActive != true) {
            refreshConfigs(manual = false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        checkAppUpdate(showToastIfNone = false, promptDialog = true)
    }

    private fun reloadSelected() {
        selectedProfile = ConfigStore.findSelected(this) ?: ConfigStore.load(this).firstOrNull()
    }

    private fun onPowerClick() {
        val phase = VpnState.status.value.phase
        if (phase == VpnState.Phase.CONNECTED || phase == VpnState.Phase.STARTING) {
            MoonVpnService.stop(this)
            return
        }
        if (phase == VpnState.Phase.STOPPING) return
        var profile = ConfigStore.findSelected(this)
        if (profile == null) {
            profile = ConfigStore.load(this).firstOrNull()
            if (profile != null) Prefs.setSelectedId(this, profile.id)
        }
        if (profile == null) {
            Toast.makeText(this, R.string.no_server_selected, Toast.LENGTH_SHORT).show()
            refreshConfigs(manual = true)
            return
        }
        selectedProfile = profile
        val prepare = VpnService.prepare(this)
        if (prepare != null) {
            pendingStartProfileId = profile.id
            vpnPermissionLauncher.launch(prepare)
        } else {
            MoonVpnService.start(this, profile.id)
        }
    }

    private fun render(st: VpnState.Status) {
        val active = st.phase == VpnState.Phase.CONNECTED || st.phase == VpnState.Phase.STARTING
        binding.btnPower.setBackgroundResource(if (active) R.drawable.bg_power_on else R.drawable.bg_power_off)
        when (st.phase) {
            VpnState.Phase.STOPPED -> {
                binding.tvStatus.setText(R.string.status_disconnected)
                binding.tvHint.setText(R.string.hint_disconnected)
            }
            VpnState.Phase.STARTING -> {
                binding.tvStatus.setText(R.string.status_connecting)
                binding.tvHint.setText(R.string.hint_connecting)
            }
            VpnState.Phase.CONNECTED -> {
                binding.tvStatus.setText(R.string.status_connected)
                binding.tvHint.text = getString(
                    R.string.hint_connected,
                    UiFormat.duration(System.currentTimeMillis() - st.connectedAt)
                )
            }
            VpnState.Phase.STOPPING -> {
                binding.tvStatus.setText(R.string.status_disconnecting)
                binding.tvHint.setText(R.string.hint_disconnecting)
            }
        }
        binding.tvSpeedDown.text = UiFormat.speed(st.speedDown)
        binding.tvSpeedUp.text = UiFormat.speed(st.speedUp)
        binding.tvTotals.text = getString(R.string.totals_format, UiFormat.bytes(st.totalDown), UiFormat.bytes(st.totalUp))

        if (active && st.profileName.isNotEmpty()) {
            binding.tvServerName.text = st.profileName
            binding.tvServerAddr.text = st.host
            binding.tvServerProto.text = st.protocol.uppercase()
            binding.tvServerProto.isVisible = st.protocol.isNotBlank()
        } else {
            val p = selectedProfile
            if (p != null) {
                binding.tvServerName.text = p.name
                binding.tvServerAddr.text = "${p.host}:${p.port}"
                binding.tvServerProto.text = p.protocol.uppercase()
                binding.tvServerProto.isVisible = true
            } else {
                binding.tvServerName.setText(R.string.no_server_selected)
                binding.tvServerAddr.setText(R.string.no_server_hint)
                binding.tvServerProto.isVisible = false
            }
        }

        if (st.phase != VpnState.Phase.STOPPED) {
            lastErrorShown = ""
        } else if (st.error.isNotEmpty() && st.error != lastErrorShown) {
            lastErrorShown = st.error
            if (st.error == VpnState.ERROR_NEED_PERMISSION) {
                val prepare = VpnService.prepare(this)
                if (prepare != null && st.profileId.isNotEmpty()) {
                    pendingStartProfileId = st.profileId
                    vpnPermissionLauncher.launch(prepare)
                }
            } else {
                Toast.makeText(this, st.error, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun refreshConfigs(manual: Boolean) {
        if (refreshJob?.isActive == true) return
        binding.btnRefresh.isEnabled = false
        if (manual) binding.btnRefresh.text = getString(R.string.refreshing)
        refreshJob = lifecycleScope.launch {
            val res = runCatching { ConfigUpdateManager.refresh(this@MainActivity) }.getOrNull()
            binding.btnRefresh.isEnabled = true
            binding.btnRefresh.text = getString(R.string.refresh_configs)
            reloadSelected()
            render(VpnState.status.value)
            when {
                res == null -> if (manual) Toast.makeText(this@MainActivity, R.string.refresh_none, Toast.LENGTH_SHORT).show()
                res.fetched > 0 && manual -> Toast.makeText(
                    this@MainActivity,
                    getString(R.string.refresh_done, res.fetched, res.total),
                    Toast.LENGTH_SHORT
                ).show()
                res.fetched == 0 && (manual || res.sourcesOk == 0) -> {
                    val detail = res.errors.firstOrNull()
                    val msg = if (detail != null) getString(R.string.refresh_failed_detail, detail) else getString(R.string.refresh_none)
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun checkAppUpdate(showToastIfNone: Boolean, promptDialog: Boolean = false) {
        lifecycleScope.launch {
            val result = runCatching { AppUpdateChecker.check(this@MainActivity) }
            val info = result.getOrNull()
            if (info == null) {
                if (showToastIfNone) {
                    val msg = if (result.isFailure) R.string.check_update_failed else R.string.no_update
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            if (info.version == Prefs.skippedUpdateVersion(this@MainActivity)) {
                updateInfo = null
                binding.cardUpdate.isVisible = false
                binding.btnUpdate.isVisible = false
                return@launch
            }
            updateInfo = info
            binding.cardUpdate.isVisible = true
            binding.btnUpdate.isVisible = true
            binding.tvUpdateBanner.text = getString(R.string.update_banner, info.version)
            if (promptDialog) {
                val uiPrefs = getSharedPreferences("moon_ui", Context.MODE_PRIVATE)
                if (uiPrefs.getString("prompted_update", "") != info.version) {
                    uiPrefs.edit().putString("prompted_update", info.version).apply()
                    updateUi.show(info)
                }
            }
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
