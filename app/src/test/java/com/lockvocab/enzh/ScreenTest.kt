package com.lockvocab.enzh

import android.app.Activity
import android.app.job.JobScheduler
import android.app.job.JobInfo
import com.lockvocab.enzh.update.AppUpdates
import android.app.KeyguardManager
import android.view.MotionEvent
import org.robolectric.Shadows.shadowOf
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.TextView
import com.lockvocab.enzh.ui.MainActivity
import com.lockvocab.enzh.ui.StudyPreviewActivity
import com.lockvocab.enzh.ui.LockScreenActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h860dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenTest {
    private fun render(activity: Activity, file: String) {
        val root = activity.findViewById<View>(android.R.id.content)
        val display = root.resources.displayMetrics
        val width = display.widthPixels
        val height = display.heightPixels
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, width, height)
        val image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(image))
        if (file == "lock") {
            // Transparent above and below the glass, translucent behind the words.
            assertEquals(0, android.graphics.Color.alpha(image.getPixel(width/20, height/10)))
            assertEquals(0, android.graphics.Color.alpha(image.getPixel(width/2, height-1)))
            assertTrue(android.graphics.Color.alpha(image.getPixel(width/20, height/2)) in 1..254)
            assertFalse(activity.findViewById<View>(R.id.tide).isShown)
            val flags = activity.window.attributes.flags
            assertTrue(flags and android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER != 0)
            assertTrue(flags and android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND == 0)
        }
        System.getProperty("renderDir")?.let { dir ->
            File(dir, "$file.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        image.recycle()
    }

    @Test fun mainTabsAndPreview() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val main = controller.get()
        render(main, "today")
        assertEquals("5",main.findViewById<TextView>(R.id.todayCount).text.toString())
        main.findViewById<View>(R.id.navLibrary).performClick()
        assertTrue(main.findViewById<View>(R.id.libraryTab).isShown)
        render(main, "library")
        main.findViewById<View>(R.id.navSettings).performClick()
        assertTrue(main.findViewById<View>(R.id.settingsTab).isShown)
        render(main, "settings")
        assertTrue(main.findViewById<View>(R.id.navSettings).width > 0)
        assertTrue(main.findViewById<View>(R.id.settingsTab).height > main.resources.displayMetrics.heightPixels / 2)
        assertEquals("5", main.findViewById<TextView>(R.id.dailyNewCount).text.toString())
        repeat(25) { main.findViewById<View>(R.id.moreNew).performClick() }
        assertEquals("20", main.findViewById<TextView>(R.id.dailyNewCount).text.toString())
        controller.pause().stop().destroy()
    }

    @Test fun cardListAndPreviewExit() {
        val intent = Intent(RuntimeEnvironment.getApplication(), StudyPreviewActivity::class.java)
            .putExtra(LockScreenActivity.PREVIEW_INDEX, 0)
        val controller = Robolectric.buildActivity(StudyPreviewActivity::class.java, intent).setup()
        val activity = controller.get()
        render(activity, "preview")
        assertTrue(activity.findViewById<View>(R.id.tide).isShown)
        activity.findViewById<View>(R.id.btnNext).performClick()
        assertEquals("2 / 5",activity.findViewById<TextView>(R.id.tvProgress).text.toString())
        activity.findViewById<View>(R.id.btnToggleMode).performClick()
        assertTrue(activity.findViewById<View>(R.id.listModeScroll).isShown)
        render(activity,"rows")
        activity.findViewById<View>(R.id.btnDismissLayer).performClick()
        assertTrue(activity.isFinishing)
        controller.pause().stop().destroy()
    }

    private fun verticalSwipe(activity: Activity, start: Int, end: Int) {
        val dp = activity.resources.displayMetrics.density
        listOf(MotionEvent.ACTION_DOWN to start, MotionEvent.ACTION_MOVE to (start + end)/2,
            MotionEvent.ACTION_UP to end).forEachIndexed { i, (action, y) ->
            val touch = MotionEvent.obtain(0, i * 80L, action, 155 * dp, y * dp, 0)
            activity.dispatchTouchEvent(touch)
            touch.recycle()
        }
    }

    @Test fun compatibilityClockFollowsPhoneAndLeavesRoomForStudy() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        val key = android.provider.Settings.System.TIME_12_24
        val original = android.provider.Settings.System.getString(resolver, key)
        try {
            for (format in listOf("12", "24")) {
                android.provider.Settings.System.putString(resolver, key, format)
                val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
                val activity = controller.get()
                render(activity, "time$format")
                val time = activity.findViewById<android.widget.TextClock>(R.id.systemTime)
                val date = activity.findViewById<android.widget.TextClock>(R.id.systemDate)
                assertEquals(format == "24", time.is24HourModeEnabled)
                assertTrue(time.text.isNotBlank() && date.text.isNotBlank())
                val slot = activity.findViewById<View>(R.id.cardSlot)
                assertTrue(time.bottom <= slot.top)
                assertTrue(slot.height > 0)
                controller.pause().stop().destroy()
            }
        } finally {
            android.provider.Settings.System.putString(resolver, key, original)
        }
    }

    @Test fun noUnneededPowerOrPrivateDataPermissions() {
        val app = RuntimeEnvironment.getApplication()
        val permissions = app.packageManager.getPackageInfo(app.packageName,
            android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toSet()
        assertTrue(android.Manifest.permission.SYSTEM_ALERT_WINDOW in permissions)
        for (name in listOf("WAKE_LOCK", "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "READ_SMS",
                "READ_CONTACTS", "ACCESS_FINE_LOCATION", "RECORD_AUDIO", "CAMERA")) {
            assertFalse(name, "android.permission.$name" in permissions)
        }
    }

    @Test fun swipeUpRequiresAndroidSuccess() {
        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()
        val guard = shadowOf(activity.getSystemService(KeyguardManager::class.java))
        guard.setIsKeyguardSecure(true)
        guard.setKeyguardLocked(true)
        render(activity, "lock")
        verticalSwipe(activity, 818, 635)
        assertFalse(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
        guard.setKeyguardLocked(false)
        assertTrue(activity.isFinishing)
        assertTrue(shadowOf(activity).nextStartedActivity.hasCategory(Intent.CATEGORY_HOME))
        controller.pause().stop().destroy()
    }

    @Test fun pullDownPreservesDeviceLock() {
        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()
        val guard = activity.getSystemService(KeyguardManager::class.java)
        shadowOf(guard).setKeyguardLocked(true)
        render(activity,"locked")
        verticalSwipe(activity, 65, 220)
        assertTrue(activity.isFinishing)
        assertTrue(guard.isKeyguardLocked)
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.pause().stop().destroy()
    }

    @Test
    @Config(qualifiers = "w320dp-h570dp-xhdpi")
    fun smallScreen() {
        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()
        render(activity, "small")
        assertTrue(activity.findViewById<View>(R.id.btnDismissLayer).isShown)
        assertTrue(activity.findViewById<View>(R.id.cardModeContainer).height > 0)
        controller.pause().stop().destroy()
    }

    @Test fun updatesAreOptInAndUseUnmeteredNetwork() {
        val app = RuntimeEnvironment.getApplication()
        val jobs = app.getSystemService(JobScheduler::class.java)
        assertFalse(AppUpdates.enabled(app))
        assertEquals(!BuildConfig.DEBUG, AppUpdates.schedule(app, true))
        if (!BuildConfig.DEBUG) {
            val job = jobs.allPendingJobs.single { it.service.className.endsWith("UpdateJob") }
            assertTrue(job.isPeriodic)
            assertTrue(job.isPersisted)
            assertEquals(JobInfo.NETWORK_TYPE_UNMETERED, job.networkType)
            assertEquals(21600000L, job.intervalMillis)
        }
        AppUpdates.schedule(app, false)
        assertFalse(AppUpdates.enabled(app))
        assertFalse(jobs.allPendingJobs.any { it.service.className.endsWith("UpdateJob") })
    }

    @Test fun unlockedDeviceReturnsToHomeOnSwipe() {
        val controller = Robolectric.buildActivity(LockScreenActivity::class.java).setup()
        val activity = controller.get()
        shadowOf(activity.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        render(activity, "unlocked")
        verticalSwipe(activity,818,640)
        assertTrue(shadowOf(activity).nextStartedActivity.hasCategory(Intent.CATEGORY_HOME))
        assertTrue(activity.isFinishing)
        controller.pause().stop().destroy()
    }
}
