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
    // Keep the top third free for the lock screen, and a strip for fingerprint / shortcuts.
    val height = minOf(490 * dp, screen * .53f).toInt()
    val offset = ((screen - height) * .20f).toInt()
}

// A card-sized window. The status bar, native clock, and space below the card
// belong to the system. Never draw a full-screen overlay above other applications.
internal class StudyWindow private constructor(
    context: Context, private val dismissCard: () -> Unit, unlock: () -> Unit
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

    private val card = StudyCard(this.context, hideCard = dismissCard, unlock = unlock)
    // A valid non-focusable overlay never receives focus. Only fall back if the view is hidden.
    val presented get() = isShowing && card.root.isAttachedToWindow &&
        card.root.windowVisibility == android.view.View.VISIBLE && card.root.isShown

    init {
        setCancelable(false)
        setCanceledOnTouchOutside(false)
        val box = CardBounds(context)
        val dp = context.resources.displayMetrics.density
        requireNotNull(window).apply {
            setType(LayoutParams.TYPE_APPLICATION_OVERLAY)
            setGravity(Gravity.CENTER)
            setBackgroundDrawable(GradientDrawable().apply {
                cornerRadius = dp * STUDY_RADIUS_DP
                setColor(Color.argb(2, 244, 250, 255))
            })
            clearFlags(LayoutParams.FLAG_DIM_BEHIND)
            addFlags(LayoutParams.FLAG_NOT_TOUCH_MODAL or LayoutParams.FLAG_NOT_FOCUSABLE or
                LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
            setSoftInputMode(LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
            attributes = attributes.apply { y = box.offset }
            if (Build.VERSION.SDK_INT >= 31) setBackgroundBlurRadius((25 * dp).toInt().coerceAtMost(105))
        }
        setContentView(card.root)
        // PhoneWindow applies its floating layout defaults when it installs the decor.
        requireNotNull(window).setLayout(box.width, box.height)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // System UI owns the original touch. Discard the one outside signal without
        // using coordinates, so the card stays out of the notification shade.
        if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            dismissCard()
            return false
        }
        return card.dispatch(ev) { super.dispatchTouchEvent(it) }
    }

    fun release() {
        card.close()
        if (isShowing) dismiss()
    }
}
