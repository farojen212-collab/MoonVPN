package com.moonvpn.app.ui

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.moonvpn.app.R
import com.moonvpn.app.core.ConfigStore
import com.moonvpn.app.core.Engines
import com.moonvpn.app.core.Prefs
import com.moonvpn.app.databinding.ActivityAppsBinding
import com.moonvpn.app.databinding.ItemAppBinding
import com.moonvpn.app.service.MoonVpnService
import com.moonvpn.app.service.VpnState

class AppsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityAppsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAppsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnBack.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        binding.containerBuiltin.removeAllViews()
        for (app in ExternalApps.BUILT_IN) {
            binding.containerBuiltin.addView(buildEmbeddedRow(app, binding.containerBuiltin))
        }
        binding.containerExternal.removeAllViews()
        for (app in ExternalApps.EXTERNAL) {
            binding.containerExternal.addView(buildExternalRow(app, binding.containerExternal))
        }
    }

    private fun buildEmbeddedRow(app: ExternalApps.App, parent: android.view.ViewGroup): View {
        val row = ItemAppBinding.inflate(layoutInflater, parent, false)
        bindCommon(row, app)
        val engine = app.engine ?: Engines.XRAY
        val active = Engines.engine(this) == engine
        row.tvAppBadge.isVisible = true
        row.tvAppBadge.setText(if (active) R.string.apps_active else R.string.apps_free_badge)
        row.tvAppBadge.setTextColor(ContextCompat.getColor(this, if (active) R.color.accent else R.color.green))
        row.btnAppAction.setText(R.string.apps_use)
        row.btnAppAction.isEnabled = !active
        row.btnAppAction.setOnClickListener {
            if (!Engines.available(this, engine)) {
                android.widget.Toast.makeText(
                    this,
                    getString(R.string.err_engine_unavailable, getString(Engines.labelRes(engine))),
                    android.widget.Toast.LENGTH_LONG
                ).show()
                return@setOnClickListener
            }
            Prefs.setEngine(this, engine)
            if (VpnState.status.value.isActive) {
                val profileId = if (engine == Engines.XRAY) {
                    ConfigStore.findSelected(this)?.id ?: Prefs.selectedId(this).takeIf { it.isNotBlank() }
                } else {
                    null
                }
                MoonVpnService.start(this, engine, profileId)
            }
            finish()
        }
        return row.root
    }

    private fun buildExternalRow(app: ExternalApps.App, parent: android.view.ViewGroup): View {
        val row = ItemAppBinding.inflate(layoutInflater, parent, false)
        bindCommon(row, app)
        row.tvAppBadge.isVisible = true
        row.tvAppBadge.setText(app.badgeRes)
        val free = app.badgeRes == R.string.apps_free_badge
        row.tvAppBadge.setTextColor(ContextCompat.getColor(this, if (free) R.color.green else R.color.amber))
        when (app.kind) {
            ExternalApps.Kind.INSTALLABLE -> {
                val installed = ExternalApps.installedPackage(this, app)
                row.btnAppAction.setText(if (installed != null) R.string.apps_open else R.string.apps_install)
                row.btnAppAction.setOnClickListener {
                    if (installed != null) {
                        if (!ExternalApps.openPackage(this, installed)) showInstallDialog(app)
                    } else {
                        showInstallDialog(app)
                    }
                }
            }
            else -> {
                row.btnAppAction.isVisible = false
            }
        }
        return row.root
    }

    private fun bindCommon(row: ItemAppBinding, app: ExternalApps.App) {
        row.appBg.background = ContextCompat.getDrawable(this, R.drawable.bg_tile)?.mutate()
        row.appBg.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, app.colorRes))
        row.appIcon.setImageResource(app.iconRes)
        row.tvAppName.setText(app.nameRes)
        row.tvAppDesc.setText(app.descRes)
    }

    private fun showInstallDialog(app: ExternalApps.App) {
        val name = getString(app.nameRes)
        val builder = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.apps_install_title, name))
            .setMessage(getString(R.string.apps_install_msg, name))
            .setPositiveButton(R.string.apps_google_play) { _, _ -> ExternalApps.openPlay(this, name) }
            .setNegativeButton(R.string.apps_close, null)
        if (app.website != null) {
            builder.setNeutralButton(R.string.apps_website) { _, _ -> ExternalApps.openUrl(this, app.website) }
        }
        builder.show()
    }
}
