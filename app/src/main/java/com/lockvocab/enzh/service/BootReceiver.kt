package com.lockvocab.enzh.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lockvocab.enzh.data.VocabRepository

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            val repo = VocabRepository(context)
            if (repo.isServiceEnabled) {
                LockScreenService.start(context)
            }
        }
    }
}
