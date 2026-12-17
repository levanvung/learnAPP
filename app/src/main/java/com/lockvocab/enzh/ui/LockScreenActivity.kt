package com.lockvocab.enzh.ui

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.lockvocab.enzh.R
import com.lockvocab.enzh.data.OnlineVocabSyncManager
import com.lockvocab.enzh.data.VocabRepository
import com.lockvocab.enzh.databinding.ActivityLockScreenBinding
import com.lockvocab.enzh.model.DailyVocabEntry
import com.lockvocab.enzh.model.DisplayTag
import com.lockvocab.enzh.util.BilingualTtsHelper
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

class LockScreenActivity : AppCompatActivity() {
    companion object {
        const val PREVIEW_INDEX = "preview_index"
        // Service and activities run on the process main thread.
        internal var showingLock = false
            private set
    }
    private val preview by lazy { intent.hasExtra(PREVIEW_INDEX) }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private lateinit var binding: ActivityLockScreenBinding
    private lateinit var repo: VocabRepository
    private lateinit var syncManager: OnlineVocabSyncManager
    private lateinit var tts: BilingualTtsHelper
    private var deck = emptyList<DailyVocabEntry>()
    private var currentIndex = 0
    private var isListMode = false
    private var slowMode = false
    private var unlocking = false
    private var loadedDate = ""
    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            val now = Date()
            binding.tvLockClock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
            binding.tvLockDate.text = SimpleDateFormat("EEEE, d 'tháng' M", Locale("vi", "VN"))
                .format(now).replaceFirstChar { it.uppercase() }
            clockHandler.postDelayed(this, 60000L - now.time % 60000L)
        }
    }
    private val userPresent = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_USER_PRESENT && !keyguard.isKeyguardLocked) {
                if (unlocking) goHome() else finish()
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(!preview)
        } else if (!preview) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        binding = ActivityLockScreenBinding.inflate(layoutInflater)
        setContentView(binding.root)
        edgeToEdge(binding.rootContainer)
        repo = VocabRepository(this)
        syncManager = OnlineVocabSyncManager(repo)
        tts = BilingualTtsHelper(this)
        currentIndex = savedInstanceState?.getInt("index") ?: intent.getIntExtra(PREVIEW_INDEX, 0)
        slowMode = savedInstanceState?.getBoolean("slow") ?: false
        isListMode = savedInstanceState?.getBoolean("list") ?: false
        if (!preview) {
            showingLock = true
            ContextCompat.registerReceiver(this, userPresent, IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        setupListeners()
        loadDeck()
    }

    private fun loadDeck() {
        loadedDate = LocalDate.now().toString()
        deck = repo.getTodayDeck()
        if (currentIndex !in deck.indices) currentIndex = 0
        renderCurrentCard()
        renderList()
        syncManager.enrichDeckAsync(deck) { changed ->
            if (changed) runOnUiThread {
                if (!isFinishing && !isDestroyed) {
                    deck = repo.getTodayDeck()
                    if (currentIndex !in deck.indices) currentIndex = 0
                    renderCurrentCard()
                    renderList()
                }
            }
        }
    }

    private fun setupListeners() = with(binding) {
        btnPrev.setOnClickListener { move(-1) }
        btnNext.setOnClickListener { move(1) }
        btnSpeakEn.setOnClickListener { deck.getOrNull(currentIndex)?.item?.let { tts.speakEnglish(it.en, slowMode) } }
        btnSpeakZh.setOnClickListener { deck.getOrNull(currentIndex)?.item?.let { tts.speakChinese(it.zh, slowMode) } }
        btnSpeakExampleEn.setOnClickListener { deck.getOrNull(currentIndex)?.item?.let { tts.speakEnglish(it.exampleEn, slowMode) } }
        btnSpeakExampleZh.setOnClickListener { deck.getOrNull(currentIndex)?.item?.let { tts.speakChinese(it.exampleZh, slowMode) } }
        fun speed() { btnSlowToggle.text = if (slowMode) "0,7×" else "1×" }
        speed()
        btnSlowToggle.setOnClickListener { slowMode = !slowMode; speed() }
        btnToggleMode.setOnClickListener { setListMode(!isListMode) }
        btnNotifications.isVisible = !preview
        btnNotifications.setOnClickListener { finish() }
        if (preview) btnDismissLayer.text = "Vuốt lên để về bài học"
        btnDismissLayer.setOnClickListener { requestUnlock() }
    }

    private fun setListMode(show: Boolean) = with(binding) {
        isListMode = show
        cardModeContainer.isVisible = !show
        listModeScroll.isVisible = show
        pageControls.isVisible = !show
        btnToggleMode.text = if (show) "Xem thẻ" else "Danh sách"
        btnToggleMode.setCompoundDrawablesRelativeWithIntrinsicBounds(
            if (show) R.drawable.ic_cards else R.drawable.ic_rows, 0, 0, 0
        )
    }

    private fun renderList() {
        binding.listContainer.showWords(deck, tts, { slowMode }) { index ->
            currentIndex = index
            setListMode(false)
            renderCurrentCard()
            binding.cardModeContainer.scrollTo(0, 0)
        }
        setListMode(isListMode)
    }

    private fun move(delta: Int) {
        if (deck.isEmpty()) return
        currentIndex = (currentIndex + deck.size + delta) % deck.size
        renderCurrentCard()
        binding.cardModeContainer.scrollTo(0, 0)
        with(binding.vocabCard) {
            animate().cancel()
            translationX = delta * resources.displayMetrics.density * 20f
            alpha = .65f
            animate().translationX(0f).alpha(1f).setDuration(190).start()
        }
    }

    private fun renderCurrentCard() = with(binding) {
        val entry = deck.getOrNull(currentIndex) ?: return@with
        val item = entry.item
        tvProgress.text = "${currentIndex + 1} / ${deck.size}"
        val fresh = entry.tag == DisplayTag.TODAY_NEW
        val tag = if (fresh) "Từ mới" else "Ôn lần ${item.reviewCount}"
        tvTag.text = "$tag  ·  ${item.pack}"
        tvTag.setBackgroundResource(if (fresh) R.drawable.bg_tag_today else R.drawable.bg_tag_review)
        tvEnglish.text = item.en
        tvIpa.text = item.ipa.ifBlank { "Nhấn loa để nghe" }
        tvChinese.text = item.zh
        tvPinyin.text = item.pinyin
        tvPinyin.isVisible = item.pinyin.isNotBlank()
        tvVietnamese.text = item.vi.ifBlank { "Đang tải nghĩa tiếng Việt…" }
        tvExampleEn.text = item.exampleEn
        tvExampleZh.text = item.exampleZh
        tvExampleEnRow.isVisible = item.exampleEn.isNotBlank()
        tvExampleZhRow.isVisible = item.exampleZh.isNotBlank()
        Unit
    }

    private var startX = 0f
    private var startY = 0f
    private var tracking = false
    private var allowUp = false
    private var allowDown = false
    private var allowHorizontal = false
    private fun View.containsY(y: Float): Boolean {
        val pos = IntArray(2)
        getLocationOnScreen(pos)
        return isShown && y >= pos[1] && y < pos[1] + height
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.rawX
                startY = event.rawY
                tracking = startY >= binding.rootContainer.paddingTop
                val card = binding.cardModeContainer.containsY(startY)
                allowHorizontal = card
                allowUp = binding.btnDismissLayer.containsY(startY) ||
                    binding.pageControls.containsY(startY) ||
                    (!isListMode && !binding.cardModeContainer.canScrollVertically(1))
                allowDown = !preview && (binding.clockArea.containsY(startY) ||
                    (card && !binding.cardModeContainer.canScrollVertically(-1)) ||
                    (isListMode && !binding.listModeScroll.canScrollVertically(-1)))
                super.dispatchTouchEvent(event)
                return true
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> tracking = false
            MotionEvent.ACTION_UP -> if (tracking) {
                tracking = false
                val density = resources.displayMetrics.density
                val action = classifySwipe((event.rawX-startX)/density, (event.rawY-startY)/density,
                    allowUp, allowDown, allowHorizontal)
                if (action != Swipe.NONE) {
                    val cancel = MotionEvent.obtain(event)
                    cancel.action = MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                    when (action) {
                        Swipe.PREVIOUS -> move(-1)
                        Swipe.NEXT -> move(1)
                        Swipe.UNLOCK -> requestUnlock()
                        Swipe.NOTIFICATIONS -> finish() // Reveal the native keyguard and its protected notifications.
                        Swipe.NONE -> Unit
                    }
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }

    private fun requestUnlock() {
        if (preview) return finish()
        if (unlocking || isFinishing) return
        if (!keyguard.isKeyguardLocked) return goHome()
        unlocking = true
        keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = goHome()
            override fun onDismissCancelled() { unlocking = false }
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
        outState.putInt("index", currentIndex)
        outState.putBoolean("slow", slowMode)
        outState.putBoolean("list", isListMode)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (loadedDate != LocalDate.now().toString()) loadDeck()
    }
    override fun onResume() {
        super.onResume()
        if (loadedDate != LocalDate.now().toString()) loadDeck()
        clockHandler.post(clockRunnable)
    }
    override fun onPause() {
        clockHandler.removeCallbacks(clockRunnable)
        super.onPause()
    }
    override fun onDestroy() {
        if (!preview) {
            showingLock = false
            unregisterReceiver(userPresent)
        }
        tts.shutdown()
        super.onDestroy()
    }
}
