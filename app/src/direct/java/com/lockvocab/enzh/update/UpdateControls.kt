package com.lockvocab.enzh.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.view.isVisible
import com.lockvocab.enzh.BuildConfig
import com.lockvocab.enzh.databinding.ActivityMainBinding
import com.lockvocab.enzh.ui.MainActivity

internal class UpdateControls(private val host: MainActivity, private val binding: ActivityMainBinding) {
    companion object {
        fun onBoot(context: Context) {
            if (AppUpdates.enabled(context)) AppUpdates.schedule(context, true)
        }
    }

    fun consumeOpenRequest(intent: Intent): Boolean {
        if (!intent.getBooleanExtra(AppUpdates.OPEN_UPDATES, false)) return false
        intent.removeExtra(AppUpdates.OPEN_UPDATES)
        return true
    }

    private var awaitingInstall = false
    private var checking = false

    fun setup() = with(binding) {
        appVersion.text = "LockVocab ${BuildConfig.VERSION_NAME}"
        autoUpdate.isEnabled = !BuildConfig.DEBUG
        autoUpdate.isChecked = AppUpdates.enabled(host)
        autoUpdate.setOnCheckedChangeListener { button, checked ->
            val enabled = AppUpdates.schedule(host, checked)
            if (checked && !enabled) button.isChecked = false
            renderUpdateStatus()
            if (enabled && !host.packageManager.canRequestPackageInstalls()) requestInstallPermission()
        }
        checkUpdate.setOnClickListener { checkForUpdate(false) }
        installUpdate.setOnClickListener {
            if (BuildConfig.DEBUG) {
                runCatching { host.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES))) }
                    .onFailure { Toast.makeText(host, RELEASES, Toast.LENGTH_LONG).show() }
            } else if (host.packageManager.canRequestPackageInstalls()) {
                checkForUpdate(true)
            } else {
                awaitingInstall = true
                requestInstallPermission()
            }
        }
        renderUpdateStatus()
    }

    private fun requestInstallPermission() {
        try {
            host.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${host.packageName}")))
        } catch (_: android.content.ActivityNotFoundException) {
            awaitingInstall = false
            Toast.makeText(host, "Mở Cài đặt hệ thống để cho phép LockVocab cài bản cập nhật.", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderUpdateStatus(message: String? = null) = with(binding) {
        val pending = AppUpdates.pending(host)
        installUpdate.isVisible = pending != null || BuildConfig.DEBUG
        installUpdate.text = if (BuildConfig.DEBUG) "Xem bản chính thức trên GitHub" else "Cài bản 4.0.$pending"
        updateStatus.text = message ?: when {
            BuildConfig.DEBUG -> "Bản thử cài riêng. Tự cập nhật chỉ có ở bản chính thức."
            pending != null -> "Đã có phiên bản mới. Nhấn Cài để kiểm tra và cập nhật."
            autoUpdate.isChecked && !host.packageManager.canRequestPackageInstalls() ->
                "Chưa có quyền cài ứng dụng. Máy sẽ báo khi có bản mới."
            autoUpdate.isChecked -> "Kiểm tra GitHub khoảng 6 giờ một lần trên mạng không tính phí. Chỉ cài bản LockVocab cùng chữ ký. Android có thể yêu cầu xác nhận."
            else -> "Đang tắt. Khi bật, app kiểm tra và yêu cầu cài bản mới từ GitHub. Bạn có thể kiểm tra thủ công mà không cấp quyền cài đặt."
        }
    }

    private fun checkForUpdate(install: Boolean) {
        if (checking) return
        checking = true
        binding.installUpdate.isEnabled = false
        binding.checkUpdate.isEnabled = false
        renderUpdateStatus(if (install) "Đang tải và kiểm tra chữ ký…" else "Đang kiểm tra GitHub…")
        AppUpdates.run(host, background = false, install = install) { message, installer ->
            if (host.isDestroyed || host.isFinishing) return@run
            checking = false
            binding.installUpdate.isEnabled = true
            binding.checkUpdate.isEnabled = true
            renderUpdateStatus(message)
            if (installer != null && host.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                runCatching { host.startActivity(installer) }
                    .onFailure { renderUpdateStatus("Không mở được trình cài đặt của Android.") }
            }
        }
    }

    fun onResume() {
        if (!checking) renderUpdateStatus()
        if (awaitingInstall) {
            awaitingInstall = false
            if (host.packageManager.canRequestPackageInstalls()) checkForUpdate(true)
        }
    }
}
