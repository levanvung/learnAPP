package com.lockvocab.enzh.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lockvocab.enzh.data.VocabRepository
import com.lockvocab.enzh.update.UpdateControls

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            UpdateControls.onBoot(context)
            val repo = VocabRepository(context)
            if (repo.isServiceEnabled) {
                LockScreenService.start(context)
            }
        }
    }
}
