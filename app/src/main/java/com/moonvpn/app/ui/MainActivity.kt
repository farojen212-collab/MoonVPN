package com.moonvpn.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.moonvpn.app.R
import com.moonvpn.app.core.ConfigStore
import com.moonvpn.app.core.ConfigUpdateManager
import com.moonvpn.app.core.Engines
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
    private data class PendingStart(val engine: String, val profileId: String?)

    private lateinit var binding: ActivityMainBinding
    private lateinit var tileAdapter: TileAdapter
    private lateinit var updateUi: UpdateDialogController
    private var updateInfo: AppUpdateChecker.ReleaseInfo? = null
    private var refreshJob: Job? = null
    private var pendingStart: PendingStart? = null
    private var lastErrorShown: String = ""
    private var selectedProfile: Profile? = null
    private var refreshing = false

    private val vpnPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val pending = pendingStart
            if (res.resultCode == RESULT_OK && pending != null) {
                MoonVpnService.start(this, pending.engine, pending.profileId)
            } else if (pending != null) {
                Toast.makeText(this, R.string.err_permission_denied, Toast.LENGTH_SHORT).show()
            }
            pendingStart = null
        }

    private val notifPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        updateUi = UpdateDialogController(this)

        tileAdapter = TileAdapter(
            onClick = { onTile(it) },
            onCountChanged = { count -> binding.tvTilesEmpty.isVisible = count == 0 }
        )
        binding.rvTiles.layoutManager = GridLayoutManager(this, 4)
        binding.rvTiles.adapter = tileAdapter
        binding.rvTiles.itemAnimator = null
        binding.etSearch.doAfterTextChanged { tileAdapter.filter(it?.toString().orEmpty()) }

        binding.btnPower.setOnClickListener { onPowerClick() }
        binding.cardServer.setOnClickListener { startActivity(Intent(this, ServersActivity::class.java)) }
        binding.btnSettings.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.btnUpdate.setOnClickListener { updateInfo?.let { updateUi.show(it) } ?: checkAppUpdate(true) }
        binding.btnUpdateAction.setOnClickListener { updateInfo?.let { updateUi.show(it) } }
        binding.tvFooterTelegram.setOnClickListener { openUrl("https://t.me/Sinasrcv") }
        binding.tvFooterEmail.setOnClickListener { openUrl("mailto:farojen212@gmail.com") }
        binding.navHome.setOnClickListener { binding.scroll.smoothScrollTo(0, 0) }
        binding.navServers.setOnClickListener { startActivity(Intent(this, ServersActivity::class.java)) }
        binding.navApps.setOnClickListener { startActivity(Intent(this, AppsActivity::class.java)) }
        binding.navSettings.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }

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
        renderTiles()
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

    private fun renderTiles() {
        val engine = Engines.engine(this)
        val refreshLabel = getString(if (refreshing) R.string.tile_refreshing else R.string.tile_refresh)
        val tiles = listOf(
            Tile("psiphon", getString(R.string.tile_psiphon), R.drawable.ic_shield, R.color.tile_purple, engine == Engines.PSIPHON, "psiphon سایفون"),
            Tile("warp", getString(R.string.tile_warp), R.drawable.ic_bolt, R.color.tile_orange, engine == Engines.WARP, "warp cloudflare وارپ وایگارد"),
            Tile("xray", getString(R.string.tile_xray), R.drawable.ic_server, R.color.tile_blue, engine == Engines.XRAY, "xray vless vmess trojan shadowsocks کانفیگ رایگان"),
            Tile("servers", getString(R.string.tile_servers), R.drawable.ic_server, R.color.tile_indigo, false, "servers سرورها کانفیگ"),
            Tile("refresh", refreshLabel, R.drawable.ic_refresh, R.color.tile_green, false, "refresh update بروزرسانی سرورها"),
            Tile("tor", getString(R.string.tile_tor), R.drawable.ic_globe, R.color.tile_teal, engine == Engines.TOR, "tor orbot تور"),
            Tile("geph", getString(R.string.tile_geph), R.drawable.ic_bolt, R.color.tile_red, engine == Engines.GEPH, "geph گف"),
            Tile("lantern", getString(R.string.tile_lantern), R.drawable.ic_radio, R.color.tile_amber, false, "lantern لانترن"),
            Tile("turbo", getString(R.string.tile_turbo), R.drawable.ic_bolt, R.color.tile_cyan, false, "turbo vpn توربو"),
            Tile("argo", getString(R.string.tile_argo), R.drawable.ic_bolt, R.color.tile_pink, false, "argo plus آرگو پلاس"),
            Tile("mami", getString(R.string.tile_mami), R.drawable.ic_shield, R.color.tile_slate, false, "mami vpn مامی"),
            Tile("apps", getString(R.string.tile_apps), R.drawable.ic_grid, R.color.tile_purple, false, "apps programs برنامه‌ها"),
            Tile("update", getString(R.string.tile_update), R.drawable.ic_update, R.color.tile_green, false, "update بروزرسانی برنامه"),
            Tile("settings", getString(R.string.settings), R.drawable.ic_settings, R.color.tile_slate, false, "settings تنظیمات"),
            Tile("support", getString(R.string.tile_support), R.drawable.ic_telegram, R.color.tile_cyan, false, "telegram support پشتیبانی تلگرام"),
            Tile("email", getString(R.string.tile_email), R.drawable.ic_mail, R.color.tile_orange, false, "email mail ایمیل")
        )
        tileAdapter.submit(tiles)
        tileAdapter.filter(binding.etSearch.text?.toString().orEmpty())
    }

    private fun onTile(tile: Tile) {
        when (tile.id) {
            "psiphon" -> selectEngine(Engines.PSIPHON)
            "warp" -> selectEngine(Engines.WARP)
            "xray" -> selectEngine(Engines.XRAY)
            "tor" -> selectEngine(Engines.TOR)
            "geph" -> selectEngine(Engines.GEPH)
            "servers" -> startActivity(Intent(this, ServersActivity::class.java))
            "refresh" -> refreshConfigs(manual = true)
            "update" -> updateInfo?.let { updateUi.show(it) } ?: checkAppUpdate(true)
            "settings" -> startActivity(Intent(this, SettingsActivity::class.java))
            "support" -> openUrl("https://t.me/Sinasrcv")
            "email" -> openUrl("mailto:farojen212@gmail.com")
            "apps", "lantern", "turbo", "argo", "mami", "proton", "windscribe", "outline", "openvpn" ->
                startActivity(Intent(this, AppsActivity::class.java))
        }
    }

    private fun engineAvailable(engine: String): Boolean {
        if (Engines.available(this, engine)) return true
        Toast.makeText(
            this,
            getString(R.string.err_engine_unavailable, getString(Engines.labelRes(engine))),
            Toast.LENGTH_LONG
        ).show()
        return false
    }

    private fun selectEngine(engine: String) {
        if (!engineAvailable(engine)) return
        val cur = VpnState.status.value
        val currentProfileId = if (engine == Engines.XRAY) selectedProfile?.id.orEmpty() else cur.profileId
        val alreadySame = cur.isActive && cur.engine == engine && cur.profileId == currentProfileId
        Prefs.setEngine(this, engine)
        renderTiles()
        render(cur)
        Toast.makeText(this, getString(R.string.engine_selected, getString(Engines.labelRes(engine))), Toast.LENGTH_SHORT).show()
        if (cur.isActive && !alreadySame) {
            val profileId = if (engine == Engines.XRAY) selectedProfile?.id else null
            MoonVpnService.start(this, engine, profileId)
        }
    }

    private fun onPowerClick() {
        val phase = VpnState.status.value.phase
        if (phase == VpnState.Phase.CONNECTED || phase == VpnState.Phase.STARTING) {
            MoonVpnService.stop(this)
            return
        }
        if (phase == VpnState.Phase.STOPPING) return
        val engine = Engines.engine(this)
        if (engine == Engines.XRAY) {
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
            requestStart(engine, profile.id)
        } else {
            requestStart(engine, null)
        }
    }

    private fun requestStart(engine: String, profileId: String?) {
        if (!engineAvailable(engine)) return
        val prepare = VpnService.prepare(this)
        if (prepare != null) {
            pendingStart = PendingStart(engine, profileId)
            vpnPermissionLauncher.launch(prepare)
        } else {
            MoonVpnService.start(this, engine, profileId)
        }
    }

    private fun render(st: VpnState.Status) {
        val active = st.phase == VpnState.Phase.CONNECTED || st.phase == VpnState.Phase.STARTING
        val engine = if (st.phase != VpnState.Phase.STOPPED && st.engine.isNotBlank()) st.engine else Engines.engine(this)

        binding.engineIconBg.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, engineColor(engine)))
        binding.ivEngineIcon.setImageResource(engineIcon(engine))
        binding.tvEngineName.setText(Engines.labelRes(engine))
        binding.tvEngineSub.setText(Engines.descriptionRes(engine))

        binding.btnPower.setBackgroundResource(if (active) R.drawable.bg_power_on else R.drawable.bg_power_off)
        val chipColor: Int
        when (st.phase) {
            VpnState.Phase.STOPPED -> {
                binding.tvStatusChip.setText(R.string.status_disconnected)
                binding.tvPowerLabel.setText(R.string.connect_label)
                binding.tvHint.setText(R.string.hint_disconnected)
                chipColor = R.color.text_secondary
            }
            VpnState.Phase.STARTING -> {
                binding.tvStatusChip.setText(R.string.status_connecting)
                binding.tvPowerLabel.setText(R.string.status_connecting)
                binding.tvHint.setText(R.string.hint_connecting)
                chipColor = R.color.amber
            }
            VpnState.Phase.CONNECTED -> {
                binding.tvStatusChip.setText(R.string.status_connected)
                binding.tvPowerLabel.setText(R.string.disconnect_label)
                binding.tvHint.text = getString(
                    R.string.hint_connected,
                    UiFormat.duration(System.currentTimeMillis() - st.connectedAt)
                )
                chipColor = R.color.green
            }
            VpnState.Phase.STOPPING -> {
                binding.tvStatusChip.setText(R.string.status_disconnecting)
                binding.tvPowerLabel.setText(R.string.status_disconnecting)
                binding.tvHint.setText(R.string.hint_disconnecting)
                chipColor = R.color.text_secondary
            }
        }
        binding.tvStatusChip.setTextColor(ContextCompat.getColor(this, chipColor))
        binding.btnPower.contentDescription = getString(if (active) R.string.disconnect_label else R.string.connect_label)

        binding.tvSpeedDown.text = "↓ ${UiFormat.speed(st.speedDown)}"
        binding.tvSpeedUp.text = "↑ ${UiFormat.speed(st.speedUp)}"
        binding.tvTotals.text = getString(R.string.totals_format, UiFormat.bytes(st.totalDown), UiFormat.bytes(st.totalUp))

        if (st.phase != VpnState.Phase.STOPPED && st.profileName.isNotEmpty()) {
            binding.tvServerName.text = st.profileName
            binding.tvServerAddr.text = st.host
            binding.tvServerProto.text = st.protocol.uppercase()
            binding.tvServerProto.isVisible = st.protocol.isNotBlank()
        } else if (engine == Engines.XRAY) {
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
        } else {
            binding.tvServerName.setText(Engines.labelRes(engine))
            binding.tvServerAddr.setText(Engines.descriptionRes(engine))
            binding.tvServerProto.isVisible = false
        }

        if (st.phase != VpnState.Phase.STOPPED) {
            lastErrorShown = ""
        } else if (st.error.isNotEmpty() && st.error != lastErrorShown) {
            lastErrorShown = st.error
            if (st.error == VpnState.ERROR_NEED_PERMISSION) {
                val prepare = VpnService.prepare(this)
                if (prepare != null) {
                    pendingStart = PendingStart(engine, st.profileId.takeIf { it.isNotBlank() })
                    vpnPermissionLauncher.launch(prepare)
                }
            } else {
                Toast.makeText(this, st.error, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun engineColor(engine: String): Int = when (engine) {
        Engines.PSIPHON -> R.color.tile_purple
        Engines.WARP -> R.color.tile_orange
        Engines.TOR -> R.color.tile_teal
        Engines.GEPH -> R.color.tile_red
        else -> R.color.tile_blue
    }

    private fun engineIcon(engine: String): Int = when (engine) {
        Engines.PSIPHON -> R.drawable.ic_shield
        Engines.WARP -> R.drawable.ic_bolt
        Engines.TOR -> R.drawable.ic_globe
        Engines.GEPH -> R.drawable.ic_bolt
        else -> R.drawable.ic_server
    }

    private fun refreshConfigs(manual: Boolean) {
        if (refreshJob?.isActive == true) return
        refreshing = true
        renderTiles()
        refreshJob = lifecycleScope.launch {
            val res = runCatching { ConfigUpdateManager.refresh(this@MainActivity) }.getOrNull()
            refreshing = false
            reloadSelected()
            renderTiles()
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
