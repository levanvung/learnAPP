package com.lockvocab.enzh.ui

import android.graphics.*
import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.appcompat.app.AppCompatActivity
import com.lockvocab.enzh.R
import kotlin.math.max

internal fun AppCompatActivity.edgeToEdge(content: View) {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    WindowCompat.getInsetsController(window, window.decorView).run {
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = false
        show(WindowInsetsCompat.Type.statusBars())
    }
    ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
        val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or
            WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
        v.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        insets
    }
}

// Render the wallpaper once per size. Its low-resolution copy is shared by all frosted panels.
class TideView(context: Context, attrs: AttributeSet) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val area = Rect()
    private var wallpaper: Bitmap? = null
    private var blurred: Bitmap? = null
    private val origin = IntArray(2)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        area.set(0, 0, w, h)
        val scene = Bitmap.createBitmap(max(1,w/2), max(1,h/2), Bitmap.Config.ARGB_8888)
        val c = Canvas(scene)
        c.scale(scene.width/400f, scene.height/860f)
        fun wash(x: Float, y: Float, r: Float, color: String) {
            val tone = Color.parseColor(color)
            paint.shader = RadialGradient(x, y, r, tone, tone and 0xffffff, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, paint)
        }
        c.drawColor(Color.rgb(7, 16, 42))
        wash(370f, 112f, 380f, "#534EBF")
        wash(25f, 314f, 320f, "#137BAD")
        wash(392f, 730f, 370f, "#46288F")
        fun wave(y: Float, offset: Float, c1: String, c2: String, c3: String) {
            val path = Path().apply {
                moveTo(-5f, y)
                cubicTo(175f, y + offset, 240f, y - offset, 405f, y - 147f)
                lineTo(405f, 865f)
                lineTo(-5f, 865f)
                close()
            }
            paint.shader = LinearGradient(32f, y, 376f, y - 155f,
                intArrayOf(Color.parseColor(c1), Color.parseColor(c2), Color.parseColor(c3)),
                null, Shader.TileMode.CLAMP)
            c.drawPath(path, paint)
            paint.shader = LinearGradient(80f,y-230f,140f,y+165f,0x00ffffff,0xb2081235.toInt(),Shader.TileMode.CLAMP)
            c.drawPath(path, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 0.65f
            paint.shader = LinearGradient(20f, y, 360f, y-190f, 0x0affffff, 0x70cfebff, Shader.TileMode.CLAMP)
            c.drawPath(path, paint)
            paint.style = Paint.Style.FILL
        }
        wave(255f, 190f, "#0C638A", "#329DE1", "#A49DFF")
        wave(402f, -184f, "#57E2EA", "#2750B9", "#251361")
        wave(676f, 142f, "#1A529D", "#534BD6", "#AC95FF")
        wave(804f, -216f, "#186C97", "#121B66", "#523A9D")
        wash(55f, 20f, 310f, "#AB03122C")
        wash(132f, 899f, 240f, "#E0071432")
        paint.shader = null
        wallpaper = scene
        blurred = Bitmap.createScaledBitmap(scene, 13, 27, true)
    }

    override fun onDraw(canvas: Canvas) {
        wallpaper?.let { canvas.drawBitmap(it, null, area, paint) }
    }

    fun backdrop(canvas: Canvas, xy: IntArray) {
        val image = blurred ?: return
        getLocationInWindow(origin)
        canvas.save()
        canvas.translate((origin[0]-xy[0]).toFloat(), (origin[1]-xy[1]).toFloat())
        canvas.drawBitmap(image, null, area, paint)
        canvas.restore()
    }
}

class FrostedPanel(context: Context, attrs: AttributeSet) : LinearLayout(context, attrs) {
    private val xy = IntArray(2)
    private val path = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bounds = RectF()
    private val dp = resources.displayMetrics.density
    private val radius = 28 * dp
    init {
        setWillNotDraw(false)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        bounds.set(dp/2, dp/2, w-dp/2, h-dp/2)
        path.reset()
        path.addRoundRect(bounds, radius, radius, Path.Direction.CW)
        fill.shader = LinearGradient(0f, 0f, w*.4f, h.toFloat(),
            intArrayOf(0x553e5681, 0x96081432.toInt(), 0xb4101b3e.toInt()), null, Shader.TileMode.CLAMP)
        rim.style = Paint.Style.STROKE
        rim.strokeWidth = dp
        rim.shader = LinearGradient(0f,0f,w.toFloat(),h.toFloat(),
            intArrayOf(0xa6ffffff.toInt(),0x44ddedff,0x16ffffff,0x62d9ebff), null, Shader.TileMode.CLAMP)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.clipPath(path)
        getLocationInWindow(xy)
        val tide = rootView.findViewById<TideView>(R.id.tide)
        if (tide != null && tide.isShown) {
            tide.backdrop(canvas, xy)
            canvas.drawRoundRect(bounds, radius, radius, fill)
        } else {
            // Maintain contrast even on white wallpapers and devices with window blur disabled.
            canvas.drawColor(0x81101C30.toInt())
            fill.alpha = 128
            canvas.drawRoundRect(bounds, radius, radius, fill)
            fill.alpha = 255
        }
        canvas.restore()
        canvas.drawRoundRect(bounds, radius, radius, rim)
    }
}
