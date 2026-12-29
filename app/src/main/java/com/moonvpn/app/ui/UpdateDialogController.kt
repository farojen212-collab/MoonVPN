package com.moonvpn.app.ui

import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.moonvpn.app.R
import com.moonvpn.app.core.Prefs
import com.moonvpn.app.databinding.DialogUpdateBinding
import com.moonvpn.app.update.ApkInstaller
import com.moonvpn.app.update.AppUpdateChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class UpdateDialogController(private val activity: AppCompatActivity) {
    private var dialog: AlertDialog? = null
    private var job: Job? = null

    fun show(info: AppUpdateChecker.ReleaseInfo) {
        dialog?.dismiss()
        val b = DialogUpdateBinding.inflate(LayoutInflater.from(activity))
        b.tvUpdateNotes.text = info.notes.trim().ifBlank { activity.getString(R.string.update_notes_fallback) }
        b.tvUpdateSize.text = if (info.size > 0) activity.getString(R.string.update_size, UiFormat.bytes(info.size)) else ""
        b.tvUpdateSize.isVisible = info.size > 0
        b.btnDownload.setOnClickListener { startDownload(info, b) }
        b.btnLater.setOnClickListener { dialog?.dismiss() }
        b.btnSkip.setOnClickListener {
            Prefs.setSkippedUpdateVersion(activity, info.version)
            dialog?.dismiss()
        }
        val d = MaterialAlertDialogBuilder(activity)
            .setTitle("${activity.getString(R.string.update_title)}  ${info.version}")
            .setView(b.root)
            .setCancelable(true)
            .create()
        dialog = d
        d.show()
    }

    private fun startDownload(info: AppUpdateChecker.ReleaseInfo, b: DialogUpdateBinding) {
        if (!ApkInstaller.canInstall(activity)) {
            Toast.makeText(activity, R.string.install_permission_needed, Toast.LENGTH_LONG).show()
            ApkInstaller.openInstallPermissionSettings(activity)
            return
        }
        if (job?.isActive == true) return
        b.btnDownload.isEnabled = false
        b.pbDownload.isVisible = true
        b.tvProgress.isVisible = true
        b.tvProgress.text = activity.getString(R.string.downloading, 0)
        job = activity.lifecycleScope.launch {
            try {
                val file = AppUpdateChecker.download(activity, info) { done, total ->
                    val pct = if (total > 0) ((done * 100) / total).toInt().coerceIn(0, 100) else 0
                    activity.runOnUiThread {
                        if (dialog?.isShowing == true) {
                            b.pbDownload.progress = pct
                            b.tvProgress.text = activity.getString(R.string.downloading, pct)
                        }
                    }
                }
                dialog?.dismiss()
                Toast.makeText(activity, R.string.confirm_install, Toast.LENGTH_LONG).show()
                if (!ApkInstaller.install(activity, file)) {
                    Toast.makeText(activity, R.string.download_failed, Toast.LENGTH_LONG).show()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                b.btnDownload.isEnabled = true
                b.pbDownload.isVisible = false
                b.tvProgress.isVisible = false
                Toast.makeText(activity, R.string.download_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun dismiss() {
        dialog?.dismiss()
        dialog = null
    }
}
