package com.lockvocab.enzh.ui

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.lockvocab.enzh.databinding.ActivityStudyHostBinding

// Used for the in-app preview, for Android's dismissal flow, and as a translucent
// fallback on devices whose keyguard hides TYPE_APPLICATION_OVERLAY windows.
open class LockScreenActivity : AppCompatActivity() {
    companion object {
        const val PREVIEW_INDEX = "preview_index"
        const val UNLOCK = "unlock_from_card"
    }

    private val preview get() = this is StudyPreviewActivity
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private lateinit var card: StudyCard
    private var unlocking = false
    private var pendingSwipe = false
    private var wasFocused = false
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    unlocking = false
                    finish()
                }
                Intent.ACTION_USER_PRESENT -> if (unlocking && !keyguard.isKeyguardLocked) goHome()
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(!preview)
            setTurnScreenOn(false)
        } else if (!preview) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        if (!preview) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            if (Build.VERSION.SDK_INT >= 31) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply {
                    blurBehindRadius = (5 * resources.displayMetrics.density).toInt()
                }
            }
            ContextCompat.registerReceiver(this, receiver, IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
                addAction(Intent.ACTION_USER_PRESENT)
            }, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        val host = ActivityStudyHostBinding.inflate(layoutInflater)
        setContentView(host.root)
        edgeToEdge(host.rootContainer)
        host.tide.isVisible = preview
        card = StudyCard(this, preview, intent.getIntExtra(PREVIEW_INDEX, 0),
            savedInstanceState, hideCard = ::finish, unlock = ::requestUnlock)
        val box = CardBounds(this)
        val datePattern = DateFormat.getBestDateTimePattern(resources.configuration.locales[0], "EEEEdMMM")
        host.systemDate.format12Hour = datePattern
        host.systemDate.format24Hour = datePattern
        host.systemDate.isVisible = resources.configuration.screenHeightDp >= 440
        host.cardSlot.addView(card.root, FrameLayout.LayoutParams(box.width, box.height, Gravity.CENTER))
        pendingSwipe = !preview && savedInstanceState == null && intent.getBooleanExtra(UNLOCK, false)
        // Keep the wallpaper visible without flashing a second card during the handoff.
        host.rootContainer.isVisible = !pendingSwipe
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) wasFocused = true
        // Release the occluding compatibility activity when the system shade takes focus.
        // Never interfere with a pending Android authentication prompt.
        if (!hasFocus && wasFocused && !preview && !unlocking && !pendingSwipe &&
            !isFinishing && !isChangingConfigurations && keyguard.isKeyguardLocked) {
            finish()
            return
        }
        if (hasFocus && pendingSwipe && !isFinishing) {
            pendingSwipe = false
            requestUnlock()
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean =
        card.dispatch(event) { super.dispatchTouchEvent(it) }

    private fun requestUnlock() {
        if (preview) return finish()
        if (unlocking || isFinishing || isDestroyed) return
        if (!keyguard.isKeyguardLocked) return goHome()
        unlocking = true
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = goHome()
            override fun onDismissCancelled() {
                unlocking = false
                findViewById<android.view.View>(com.lockvocab.enzh.R.id.rootContainer).isVisible = true
            }
            override fun onDismissError() {
                unlocking = false
                if (!keyguard.isKeyguardLocked) goHome() else {
                    Toast.makeText(this@LockScreenActivity, "Hãy mở khóa bằng hệ thống.", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        })
    }

    private fun goHome() {
        if (isFinishing || isDestroyed) return
        unlocking = false
        try {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: android.content.ActivityNotFoundException) {
            // Some managed devices have no launcher.
        } catch (_: SecurityException) {
            // Let Android resume the previous task on restricted devices.
        }
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        card.save(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        card.refreshDay()
        if (!preview && intent.getBooleanExtra(UNLOCK, false)) {
            if (hasWindowFocus()) requestUnlock() else pendingSwipe = true
        }
    }

    override fun onResume() {
        super.onResume()
        card.refreshDay()
    }

    override fun onPause() {
        card.stopSpeech()
        super.onPause()
    }

    override fun onDestroy() {
        if (!preview) unregisterReceiver(receiver)
        card.close()
        super.onDestroy()
    }
}

// A separate component keeps a suspended in-app study session out of the lock task.
class StudyPreviewActivity : LockScreenActivity()
