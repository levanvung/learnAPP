package com.lockvocab.enzh.update

import android.content.Context
import android.content.Intent
import androidx.core.view.isVisible
import com.lockvocab.enzh.BuildConfig
import com.lockvocab.enzh.databinding.ActivityMainBinding
import com.lockvocab.enzh.ui.MainActivity

/** This variant delegates both downloads and installation to the distribution store. */
@Suppress("UNUSED_PARAMETER")
internal class UpdateControls(host: MainActivity, private val binding: ActivityMainBinding) {
    companion object {
        fun onBoot(context: Context) = Unit
    }

    fun consumeOpenRequest(intent: Intent) = false
    fun onResume() = Unit

    fun setup() = with(binding) {
        appVersion.text = "LockVocab ${BuildConfig.VERSION_NAME}"
        autoUpdate.isVisible = false
        checkUpdate.isVisible = false
        installUpdate.isVisible = false
        updateStatus.text = "Để tự động cập nhật, bật tính năng này trong cửa hàng đã cài LockVocab."
    }
}
