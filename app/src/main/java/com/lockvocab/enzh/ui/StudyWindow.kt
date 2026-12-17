package com.lockvocab.enzh.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager.LayoutParams

internal class CardBounds(context: Context) {
    private val metrics = context.resources.displayMetrics
    private val dp = metrics.density
    private val screen = metrics.heightPixels
    val width = (metrics.widthPixels - 28 * dp).coerceAtMost(440 * dp).toInt()
    val height = minOf(506 * dp, maxOf(396 * dp, screen * .59f), screen * .80f).toInt()
    val offset = minOf(52 * dp, (screen - height) * .15f).toInt()
}

// A card-sized window. The status bar, native clock, and space below the card
// belong to the system. Never draw a full-screen overlay above other applications.
internal class StudyWindow private constructor(
    context: Context, hide: () -> Unit, unlock: () -> Unit
) : Dialog(context, com.lockvocab.enzh.R.style.Theme_LockVocab_Card) {
    companion object {
        fun create(service: Context, hide: () -> Unit, unlock: () -> Unit): StudyWindow {
            val context = if (Build.VERSION.SDK_INT >= 30) {
                val display = service.getSystemService(DisplayManager::class.java)
                    .getDisplay(Display.DEFAULT_DISPLAY) ?: error("No display")
                service.createDisplayContext(display)
                    .createWindowContext(LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            } else service
            return StudyWindow(context, hide, unlock)
        }
    }

    private val card = StudyCard(this.context, hideCard = hide, unlock = unlock)
    private var receivedFocus = false
    val presented get() = receivedFocus && isShowing && card.root.isShown

    init {
        setCancelable(false)
        setCanceledOnTouchOutside(false)
        val box = CardBounds(context)
        val dp = context.resources.displayMetrics.density
        requireNotNull(window).apply {
            setType(LayoutParams.TYPE_APPLICATION_OVERLAY)
            setGravity(Gravity.CENTER)
            setBackgroundDrawable(GradientDrawable().apply {
                cornerRadius = dp * 28
                setColor(Color.TRANSPARENT)
            })
            clearFlags(LayoutParams.FLAG_DIM_BEHIND)
            addFlags(LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_ALT_FOCUSABLE_IM)
            setSoftInputMode(LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            attributes = attributes.apply { y = box.offset }
            if (Build.VERSION.SDK_INT >= 31) setBackgroundBlurRadius((22 * dp).toInt().coerceAtMost(110))
        }
        setContentView(card.root)
        // PhoneWindow applies its floating layout defaults when it installs the decor.
        requireNotNull(window).setLayout(box.width, box.height)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Some ROMs attach overlay views but never present them above the keyguard.
        // Release key focus as soon as WindowManager acknowledges the window.
        if (hasFocus && !receivedFocus) {
            receivedFocus = true
            window?.addFlags(LayoutParams.FLAG_NOT_FOCUSABLE)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean =
        card.dispatch(ev) { super.dispatchTouchEvent(it) }

    fun release() {
        card.close()
        if (isShowing) dismiss()
    }
}
