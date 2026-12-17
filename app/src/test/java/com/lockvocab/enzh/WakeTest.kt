package com.lockvocab.enzh

import android.app.KeyguardManager
import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager.LayoutParams
import android.widget.TextView
import com.lockvocab.enzh.data.VocabRepository
import com.lockvocab.enzh.service.LockScreenService
import com.lockvocab.enzh.ui.LockScreenActivity
import com.lockvocab.enzh.ui.MainActivity
import com.lockvocab.enzh.ui.StudyWindow
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowSettings
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WakeTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val guard get() = shadowOf(app.getSystemService(KeyguardManager::class.java))
    private val main get() = shadowOf(Looper.getMainLooper())
    private fun receive(action: String) {
        app.sendBroadcast(Intent(action))
        main.idle()
    }

    private fun wake() {
        receive(Intent.ACTION_SCREEN_OFF)
        guard.setKeyguardLocked(true)
        receive(Intent.ACTION_SCREEN_ON)
    }

    private fun start(compatibility: Boolean = false) = run {
        VocabRepository(app).apply {
            isServiceEnabled = true
            isAutoSyncDaily = false
            lockCompatibility = compatibility
        }
        ShadowSettings.setCanDrawOverlays(true)
        guard.setKeyguardLocked(false)
        shadowOf(app.getSystemService(PowerManager::class.java)).setIsInteractive(true)
        Robolectric.buildService(LockScreenService::class.java).create()
    }

    @Test fun nativeCardIsBoundedAndClearedAfterUnlockAndSleep() {
        val controller = start()
        wake()
        val dialog = ShadowDialog.getLatestDialog() as StudyWindow
        assertTrue(dialog.isShowing)
        // The keyguard keeps focus. A visible card must not start a second window.
        assertNull(dialog.findViewById<View>(R.id.systemTime))
        main.idleFor(Duration.ofMillis(750))
        assertTrue(dialog.presented)
        assertNull(shadowOf(app).nextStartedActivity)
        val p = dialog.window!!.attributes
        assertEquals(LayoutParams.TYPE_APPLICATION_OVERLAY, p.type)
        assertEquals(0, p.flags and LayoutParams.FLAG_DIM_BEHIND)
        assertTrue(p.flags and LayoutParams.FLAG_NOT_TOUCH_MODAL != 0)
        assertTrue(p.flags and LayoutParams.FLAG_NOT_FOCUSABLE != 0)
        assertTrue("width = ${p.width} / ${app.resources.displayMetrics.widthPixels}", p.width in 1 until app.resources.displayMetrics.widthPixels)
        assertTrue("height = ${p.height} / ${app.resources.displayMetrics.heightPixels}", p.height in 1 until app.resources.displayMetrics.heightPixels)
        val height = app.resources.displayMetrics.heightPixels
        val top = (height - p.height) / 2 + p.y
        assertTrue(top >= height * .32f)
        assertTrue(height - top - p.height >= height * .13f)
        assertTrue(dialog.findViewById<TextView>(R.id.tvEnglish).text.isNotEmpty())
        receive(Intent.ACTION_SCREEN_ON)
        assertSame(dialog, ShadowDialog.getLatestDialog())
        guard.setKeyguardLocked(false)
        receive(Intent.ACTION_USER_PRESENT)
        assertFalse(dialog.isShowing)
        wake()
        val next = ShadowDialog.getLatestDialog()
        assertNotSame(dialog, next)
        assertTrue(next.isShowing)
        receive(Intent.ACTION_SCREEN_OFF)
        main.idleFor(Duration.ofSeconds(1))
        assertFalse(next.isShowing)
        assertNull(shadowOf(app).nextStartedActivity)
        controller.destroy()
    }

    @Test fun nativeSwipeHandsOffToSystemOnce() {
        val controller = start()
        wake()
        val dialog = ShadowDialog.getLatestDialog() as StudyWindow
        val dp = app.resources.displayMetrics.density
        listOf(MotionEvent.ACTION_DOWN to 460, MotionEvent.ACTION_MOVE to 405,
            MotionEvent.ACTION_UP to 340).forEachIndexed { i, (action, y) ->
            val touch = MotionEvent.obtain(0, i * 70L, action, 165 * dp, y * dp, 0)
            dialog.dispatchTouchEvent(touch)
            touch.recycle()
        }
        assertFalse(dialog.isShowing)
        val intent = shadowOf(app).nextStartedActivity
        assertTrue(intent.getBooleanExtra(LockScreenActivity.UNLOCK, false))
        assertTrue(app.getSystemService(KeyguardManager::class.java).isKeyguardLocked)
        val activity = Robolectric.buildActivity(LockScreenActivity::class.java, intent).setup()
        activity.get().onWindowFocusChanged(true)
        assertNull(shadowOf(app).nextStartedActivity)
        guard.setKeyguardLocked(false)
        assertTrue(shadowOf(activity.get()).nextStartedActivity.hasCategory(Intent.CATEGORY_HOME))
        assertTrue(activity.get().isFinishing)
        main.idleFor(Duration.ofSeconds(1))
        assertNull(shadowOf(app).nextStartedActivity)
        activity.pause().stop().destroy()
        controller.destroy()
    }

    @Test fun repeatedWakesAndDelayedLockOnlyShowOnceWhileLocked() {
        val controller = start(compatibility = true)
        receive(Intent.ACTION_SCREEN_ON)
        main.idleFor(Duration.ofSeconds(1))
        assertNull(shadowOf(app).nextStartedActivity)
        receive(Intent.ACTION_SCREEN_OFF)
        receive(Intent.ACTION_SCREEN_ON)
        guard.setKeyguardLocked(true)
        main.idleFor(Duration.ofSeconds(1))
        repeat(3) {
            val launch = shadowOf(app).nextStartedActivity
            assertEquals(LockScreenActivity::class.java.name, launch.component?.className)
            assertFalse(launch.getBooleanExtra(LockScreenActivity.UNLOCK, true))
            receive(Intent.ACTION_SCREEN_ON)
            assertNull(shadowOf(app).nextStartedActivity)
            if (it < 2) wake()
        }
        VocabRepository(app).isServiceEnabled = false
        wake()
        assertNull(shadowOf(app).nextStartedActivity)
        controller.destroy()
    }

    @Test fun hiddenOverlayFallsBackAndSwipeDownDoesNotRelaunch() {
        val controller = start()
        wake()
        val dialog = ShadowDialog.getLatestDialog() as StudyWindow
        dialog.findViewById<View>(R.id.btnNotifications).performClick()
        main.idleFor(Duration.ofSeconds(1))
        assertFalse(dialog.isShowing)
        assertNull(shadowOf(app).nextStartedActivity)
        wake()
        val hidden = ShadowDialog.getLatestDialog() as StudyWindow
        hidden.window!!.decorView.visibility = View.INVISIBLE
        main.idleFor(Duration.ofSeconds(1))
        assertFalse(hidden.isShowing)
        assertEquals(LockScreenActivity::class.java.name, shadowOf(app).nextStartedActivity.component?.className)
        controller.destroy()
    }

    @Test fun outsideTapLetsSystemHandleItsOwnPanel() {
        val controller = start()
        wake()
        val dialog = ShadowDialog.getLatestDialog() as StudyWindow
        assertTrue(dialog.window!!.attributes.flags and LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH != 0)
        val outside = MotionEvent.obtain(0, 0, MotionEvent.ACTION_OUTSIDE, 0f, 0f, 0)
        assertFalse(dialog.dispatchTouchEvent(outside))
        outside.recycle()
        main.idleFor(Duration.ofSeconds(1))
        assertFalse(dialog.isShowing)
        assertTrue(app.getSystemService(KeyguardManager::class.java).isKeyguardLocked)
        assertNull(shadowOf(app).nextStartedActivity)
        controller.destroy()
    }

    @Test fun compatibilityWindowReleasesWhenSystemTakesFocus() {
        guard.setKeyguardLocked(true)
        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()
        activity.onWindowFocusChanged(true)
        activity.onWindowFocusChanged(false)
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(app).nextStartedActivity)
        assertTrue(app.getSystemService(KeyguardManager::class.java).isKeyguardLocked)
        controller.pause().stop().destroy()
    }

    @Test fun permissionPromptAndReturnAreVisible() {
        ShadowSettings.setCanDrawOverlays(false)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val main = controller.get()
        main.findViewById<View>(R.id.switchLockService).performClick()
        val request = shadowOf(main).nextStartedActivity
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, request.action)
        assertEquals(main.packageName, request.data?.schemeSpecificPart)
        assertTrue(main.findViewById<View>(R.id.allowLockOverlay).isShown)
        controller.pause()
        ShadowSettings.setCanDrawOverlays(true)
        controller.resume()
        assertFalse(main.findViewById<View>(R.id.allowLockOverlay).isShown)
        assertTrue(VocabRepository(app).isServiceEnabled)
        controller.pause().stop().destroy()
    }
}
