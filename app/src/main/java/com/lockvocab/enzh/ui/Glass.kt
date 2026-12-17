package com.lockvocab.enzh.ui

import android.animation.ValueAnimator
import android.app.WallpaperManager
import android.graphics.*
import android.os.Build
import android.view.MotionEvent
import android.view.WindowManager
import androidx.core.graphics.ColorUtils
import java.util.concurrent.Executors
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
        wash(394f, 470f, 270f, "#AAFA70AE")
        wash(28f, 612f, 220f, "#980CD3E0")
        wash(55f, 20f, 310f, "#AB03122C")
        wash(132f, 899f, 240f, "#E0071432")
        paint.shader = null
        wallpaper = scene
        blurred = Bitmap.createScaledBitmap(scene, 18, 39, true)
    }

    override fun onDraw(canvas: Canvas) {
        wallpaper?.let { canvas.drawBitmap(it, null, area, paint) }
    }

    fun backdrop(canvas: Canvas, xy: IntArray, sharp: Boolean = false) {
        val image = (if (sharp) wallpaper else blurred) ?: return
        getLocationInWindow(origin)
        canvas.save()
        canvas.translate((origin[0]-xy[0]).toFloat(), (origin[1]-xy[1]).toFloat())
        canvas.drawBitmap(image, null, area, paint)
        canvas.restore()
    }
}

internal const val STUDY_RADIUS_DP = 34f

/** The OS supplies an accent color, never a bitmap or screen capture. */
private object LockTone {
    val worker = Executors.newSingleThreadExecutor()
    fun read(context: Context): Int? {
        if (Build.VERSION.SDK_INT < 27) return null
        return runCatching {
            val manager = WallpaperManager.getInstance(context)
            val colors = manager.getWallpaperColors(WallpaperManager.FLAG_LOCK)
                ?: manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            colors?.primaryColor?.toArgb()
        }.getOrNull()
    }
}

class FrostedPanel(context: Context, attrs: AttributeSet) : LinearLayout(context, attrs) {
    private val xy = IntArray(2)
    private val path = Path()
    private val edge = Path()
    private val bounds = RectF()
    private val core = RectF()
    private val dp = resources.displayMetrics.density
    private val study get() = id == R.id.studyGlass
    private val radius get() = (if (study) STUDY_RADIUS_DP else 28f) * dp
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val veil = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG)
    private val inner = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lens = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flare = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glintMatrix = Matrix()
    private var tone: Int? = null
    private var blurAvailable = false
    private var intensity = 0f
    private var release: ValueAnimator? = null

    init { setWillNotDraw(false) }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!study || rootView.findViewById<TideView>(R.id.tide)?.isShown == true) return
        if (Build.VERSION.SDK_INT >= 31) {
            blurAvailable = context.getSystemService(WindowManager::class.java).isCrossWindowBlurEnabled
        }
        val app = context.applicationContext
        LockTone.worker.execute {
            val color = LockTone.read(app) ?: return@execute
            post {
                if (isAttachedToWindow) {
                    tone = color
                    updateVeil()
                    invalidate()
                }
            }
        }
    }

    override fun onDetachedFromWindow() {
        release?.cancel()
        intensity = 0f
        super.onDetachedFromWindow()
    }

    private fun updateVeil() {
        val accent = tone ?: 0xff8baccc.toInt()
        val dark = ColorUtils.blendARGB(Color.rgb(8, 17, 31), accent, .09f)
        val bright = ColorUtils.calculateLuminance(accent) > .46
        val opacity = when {
            !blurAvailable -> 157
            bright -> 142
            tone == null -> 127
            else -> 102
        }
        veil.color = ColorUtils.setAlphaComponent(dark, opacity)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        if (w <= 0 || h <= 0) return
        val width = w.toFloat()
        val height = h.toFloat()
        val clamp = Shader.TileMode.CLAMP
        val r = radius
        bounds.set(.8f*dp, .8f*dp, width-.8f*dp, height-.8f*dp)
        path.reset()
        path.addRoundRect(bounds, r, r, Path.Direction.CW)
        core.set(bounds)
        core.inset(3.6f*dp, 3.6f*dp)
        edge.set(path)
        edge.addRoundRect(core, r-3.6f*dp, r-3.6f*dp, Path.Direction.CCW)
        updateVeil()
        fill.shader = LinearGradient(0f, 0f, width * .42f, height, intArrayOf(
            0x35ffffff, 0x0cdbedff, 0x040a142a, 0x110c1937, 0x22ceebff
        ), floatArrayOf(0f, .19f, .42f, .88f, 1f), clamp)
        // Two opposing specular reflections follow the continuous curve of the glass.
        val reflection = LinearGradient(0f, 0f, width, height, intArrayOf(
            0xfaffffff.toInt(), 0xafffffff.toInt(), 0x39d8ecff, 0x18e8f6ff,
            0x76fcffff, 0x23cdeaff, 0x92ebfaff.toInt(), 0xffffffff.toInt()
        ), floatArrayOf(0f,.13f,.28f,.45f,.54f,.72f,.89f,1f), clamp)
        rim.style = Paint.Style.STROKE
        rim.strokeWidth = (if (study) 1.35f else .96f) * dp
        rim.shader = reflection
        inner.style = Paint.Style.STROKE
        inner.strokeWidth = dp * .8f
        inner.shader = LinearGradient(0f, 0f, width*.22f, height, intArrayOf(
            0x6affffff, 0x18efffff, 0x03192b46, 0x46a5c9e0, 0x85ffffff.toInt()
        ), null, clamp)
        lens.shader = LinearGradient(width, 0f, 0f, height, intArrayOf(
            0x66ffffff, 0x0fddffff, 0x33162235, 0x20d2f4ff, 0x6affffff
        ), null, clamp)
        flare.shader = RadialGradient(width*.13f, -height*.20f, width*.87f,
            intArrayOf(0x2effffff, 0x12fffaff, 0x00f5fcff), null, clamp)
        glow.shader = RadialGradient(0f, 0f, dp * 144, intArrayOf(
            0x46ffffff, 0x21c8f7ff, 0x00ffffff), null, clamp)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (study) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    release?.cancel()
                    glintMatrix.setTranslate(event.x, event.y)
                    glow.shader?.setLocalMatrix(glintMatrix)
                    intensity = 1f
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    release?.cancel()
                    release = ValueAnimator.ofFloat(intensity, 0f).apply {
                        duration = 320
                        addUpdateListener { intensity = it.animatedValue as Float; invalidate() }
                        start()
                    }
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val r = radius
        val tide = rootView.findViewById<TideView>(R.id.tide)
        canvas.save()
        canvas.clipPath(path)
        if (tide != null && tide.isShown) {
            // Sample only our own in-app art. The edge uses a magnified, sharper
            // image while the center uses the low-resolution diffuse background.
            getLocationInWindow(xy)
            tide.backdrop(canvas, xy)
            if (study) {
                canvas.save()
                canvas.clipPath(edge)
                canvas.scale(1.16f, 1.12f, width / 2f, height / 2f)
                tide.backdrop(canvas, xy, sharp = true)
                canvas.restore()
            }
            canvas.drawColor(if (study) 0x4811253c else 0x79091632)
        } else {
            canvas.drawPaint(veil)
        }
        canvas.drawPaint(fill)
        canvas.drawPaint(flare)
        if (intensity > 0f) {
            glow.alpha = (intensity * 255).toInt()
            canvas.drawPaint(glow)
        }
        canvas.restore()
        if (study) {
            canvas.drawPath(edge, lens)
            canvas.drawRoundRect(core, r-3.6f*dp, r-3.6f*dp, inner)
        }
        canvas.drawRoundRect(bounds, r, r, rim)
    }
}
