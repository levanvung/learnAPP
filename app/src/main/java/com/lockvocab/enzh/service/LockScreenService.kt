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
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import com.lockvocab.enzh.ui.StudyWindow
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.lockvocab.enzh.R
import com.lockvocab.enzh.data.OnlineVocabSyncManager
import com.lockvocab.enzh.data.VocabRepository
import com.lockvocab.enzh.ui.LockScreenActivity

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

    private val handler = Handler(Looper.getMainLooper())
    private val guard by lazy { getSystemService(KeyguardManager::class.java) }
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private var handledWake = false
    private var floating: StudyWindow? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    clearWindow()
                    handledWake = false
                    if (repo.shouldAutoSyncNow()) {
                        syncManager.syncFromUrlAsync(repo.onlineSourceUrl) { }
                    }
                }
                Intent.ACTION_SCREEN_ON -> onWake()
                Intent.ACTION_USER_PRESENT -> {
                    handledWake = true
                    clearWindow()
                }
            }
        }
    }

    private fun clearWindow() {
        handler.removeCallbacksAndMessages(null)
        val old = floating
        floating = null
        old?.release()
    }

    private fun canStudy() = repo.isServiceEnabled && power.isInteractive && guard.isKeyguardLocked

    private fun onWake() {
        if (handledWake || !repo.isServiceEnabled) return
        handledWake = true
        // The lock state can lag SCREEN_ON on some phones. Cancel all attempts on sleep/unlock.
        if (canStudy()) presentCard() else handler.postDelayed({
            if (canStudy()) presentCard()
        }, 350)
    }

    private fun presentCard() {
        if (!Settings.canDrawOverlays(this) || repo.lockCompatibility) {
            launchLockScreenOverlay(false)
            return
        }
        try {
            val dialog = StudyWindow.create(this, hide = ::clearWindow, unlock = {
                // Start the user-requested system flow while the overlay is still visible.
                launchLockScreenOverlay(true)
                clearWindow()
            })
            floating = dialog
            dialog.show()
            handler.postDelayed({
                if (floating === dialog && !dialog.presented) {
                    clearWindow()
                    if (canStudy()) launchLockScreenOverlay(false)
                }
            }, 650)
        } catch (e: RuntimeException) {
            Log.w("LockVocab", "Lock screen overlay unavailable", e)
            clearWindow()
            if (canStudy()) launchLockScreenOverlay(false)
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
        if (canStudy()) onWake()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        clearWindow()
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
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        isReceiverRegistered = true
    }

    private fun lockIntent(unlock: Boolean) = Intent(this, LockScreenActivity::class.java).apply {
        putExtra(LockScreenActivity.UNLOCK, unlock)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
    }

    private fun launchLockScreenOverlay(unlock: Boolean) {
        try {
            startActivity(lockIntent(unlock))
        } catch (e: RuntimeException) {
            Log.w("LockVocab", "Lock screen activity unavailable", e)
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
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            lockIntent(false),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vocab_notif)
            .setContentTitle("LockVocab Anh - Trung đang bật")
            .setContentText("Chạm để hiện thẻ học hôm nay")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pendingIntent)
            .build()
    }
}
