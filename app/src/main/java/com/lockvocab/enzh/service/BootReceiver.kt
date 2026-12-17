package com.lockvocab.enzh.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lockvocab.enzh.data.VocabRepository
import com.lockvocab.enzh.update.AppUpdates

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            if (AppUpdates.enabled(context)) AppUpdates.schedule(context, true)
            val repo = VocabRepository(context)
            if (repo.isServiceEnabled) {
                LockScreenService.start(context)
            }
        }
    }
}
