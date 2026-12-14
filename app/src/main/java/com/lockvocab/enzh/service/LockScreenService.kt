package com.lockvocab.enzh.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.lockvocab.enzh.R
import com.lockvocab.enzh.data.OnlineVocabSyncManager
import com.lockvocab.enzh.data.VocabRepository
import com.lockvocab.enzh.ui.LockScreenActivity
import com.lockvocab.enzh.ui.MainActivity

class LockScreenService : Service() {

    companion object {
        private const val CHANNEL_ID = "lock_vocab_channel"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, LockScreenService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LockScreenService::class.java))
        }
    }

    private var isReceiverRegistered = false
    private lateinit var repo: VocabRepository
    private lateinit var syncManager: OnlineVocabSyncManager

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    if (repo.shouldAutoSyncNow()) {
                        syncManager.syncFromUrlAsync(repo.onlineSourceUrl) { }
                    }
                    // Proactively enrich today's deck in background when screen turns off
                    val todayDeck = repo.getTodayDeck()
                    syncManager.enrichDeckAsync(todayDeck) { }
                    launchLockScreenOverlay(context)
                }
                Intent.ACTION_SCREEN_ON -> {
                    val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                    if (keyguardManager.isKeyguardLocked) {
                        launchLockScreenOverlay(context)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        repo = VocabRepository(this)
        syncManager = OnlineVocabSyncManager(repo)

        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        registerScreenReceiver()
        repo.isServiceEnabled = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        super.onDestroy()
        if (isReceiverRegistered) {
            unregisterReceiver(screenReceiver)
            isReceiverRegistered = false
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerScreenReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        isReceiverRegistered = true
    }

    private fun launchLockScreenOverlay(context: Context) {
        val lockIntent = Intent(context, LockScreenActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }
        try {
            context.startActivity(lockIntent)
        } catch (_: Exception) {
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Lớp phủ từ vựng màn hình khóa",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Giữ lớp từ vựng Anh - Trung hiển thị trên màn hình khóa Vivo"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openMainIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openMainIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vocab_notif)
            .setContentTitle("LockVocab Anh - Trung đang bật")
            .setContentText("Hiển thị từ vựng hôm nay trên màn hình khóa")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pendingIntent)
            .build()
    }
}
