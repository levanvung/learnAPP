package com.lockvocab.enzh.ui

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import androidx.core.view.isVisible
import com.lockvocab.enzh.R
import com.lockvocab.enzh.data.OnlineVocabSyncManager
import com.lockvocab.enzh.data.VocabRepository
import com.lockvocab.enzh.databinding.ActivityLockScreenBinding
import com.lockvocab.enzh.model.DailyVocabEntry
import com.lockvocab.enzh.model.DisplayTag
import com.lockvocab.enzh.util.BilingualTtsHelper
import java.time.LocalDate

// Shared by the native overlay, the translucent compatibility window and in-app practice.
internal class StudyCard(
    context: Context,
    private val preview: Boolean = false,
    index: Int = 0,
    state: Bundle? = null,
    private val hideCard: () -> Unit,
    private val unlock: () -> Unit
) {
    private val binding = ActivityLockScreenBinding.inflate(LayoutInflater.from(context))
    val root get() = binding.root
    private val repo = VocabRepository(context.applicationContext)
    private val syncManager = OnlineVocabSyncManager(repo)
    private val speech = lazy { BilingualTtsHelper(root.context.applicationContext) }
    private val tts get() = speech.value
    private val handler = Handler(Looper.getMainLooper())
    private var deck = emptyList<DailyVocabEntry>()
    private var currentIndex = state?.getInt("index") ?: index
    private var isListMode = state?.getBoolean("list") ?: false
    private var slowMode = state?.getBoolean("slow") ?: false
    private var loadedDate = ""
    private var closed = false

    init {
        val dp = context.resources.displayMetrics.density
        val width = context.resources.configuration.screenWidthDp
        binding.tvTag.maxWidth = ((width - 216).coerceIn(60, 240) * dp).toInt()
        // A short shadow separates type from contrasting wallpaper details.
        with(binding) {
            listOf(tvEnglish, tvIpa, tvChinese, tvPinyin, tvVietnamese, tvExampleEn, tvExampleZh,
                tvTag, tvProgress, btnDismissLayer, btnSlowToggle).forEach {
                it.setShadowLayer(2.3f * dp, 0f, .7f * dp, 0x59101a2e)
            }
        }
        setupListeners()
        loadDeck()
    }

    fun refreshDay() {
        if (loadedDate != LocalDate.now().toString()) loadDeck()
    }

    fun save(out: Bundle) {
        out.putInt("index", currentIndex)
        out.putBoolean("slow", slowMode)
        out.putBoolean("list", isListMode)
    }

    fun stopSpeech() {
        if (speech.isInitialized()) tts.stop()
    }

    fun close() {
        closed = true
        handler.removeCallbacksAndMessages(null)
        if (speech.isInitialized()) tts.shutdown()
    }

    private fun loadDeck() {
        loadedDate = LocalDate.now().toString()
        deck = repo.getTodayDeck()
        if (currentIndex !in deck.indices) currentIndex = 0
        renderCurrentCard()
        refreshList()
        syncManager.enrichDeckAsync(deck) { changed ->
            if (changed) handler.post {
                if (!closed) {
                    deck = repo.getTodayDeck()
                    if (currentIndex !in deck.indices) currentIndex = 0
                    renderCurrentCard()
                    refreshList()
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
        btnToggleMode.setOnClickListener {
            setListMode(!isListMode)
            refreshList()
        }
        btnNotifications.isVisible = !preview
        btnNotifications.setOnClickListener {
            hideCard()
            android.widget.Toast.makeText(root.context.applicationContext,
                "Kéo từ góc trên bên trái để xem thông báo.", android.widget.Toast.LENGTH_SHORT).show()
        }
        if (preview) btnDismissLayer.text = "Vuốt lên để về bài học"
        btnDismissLayer.setOnClickListener { unlock() }
    }

    private fun setListMode(show: Boolean) = with(binding) {
        if (isListMode != show) stopSpeech()
        isListMode = show
        cardModeContainer.isVisible = !show
        listModeScroll.isVisible = show
        btnPrev.isVisible = !show
        btnNext.isVisible = !show
        tvProgress.isVisible = !show
        btnToggleMode.contentDescription = if (show) "Xem thẻ" else "Danh sách"
        btnToggleMode.setImageResource(if (show) R.drawable.ic_cards else R.drawable.ic_rows)
    }

    private fun refreshList() {
        if (!isListMode) return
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
        stopSpeech()
        currentIndex = (currentIndex + deck.size + delta) % deck.size
        renderCurrentCard()
        binding.cardModeContainer.scrollTo(0, 0)
        with(binding.vocabCard) {
            animate().cancel()
            translationX = delta * root.resources.displayMetrics.density * 20f
            alpha = .65f
            animate().translationX(0f).alpha(1f).setDuration(190).start()
        }
    }

    private fun renderCurrentCard() = with(binding) {
        val entry = deck.getOrNull(currentIndex) ?: run {
            tvEnglish.text = "Chưa có từ"
            tvVietnamese.text = "Chọn một gói từ trong LockVocab"
            return@with
        }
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

    fun dispatch(event: MotionEvent, forward: (MotionEvent) -> Boolean): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.rawX
                startY = event.rawY
                tracking = true
                val card = binding.cardModeContainer.containsY(startY)
                allowHorizontal = card
                val list = binding.listModeScroll.containsY(startY)
                allowUp = !list && (!card || !binding.cardModeContainer.canScrollVertically(1))
                allowDown = !preview && when {
                    card -> !binding.cardModeContainer.canScrollVertically(-1)
                    list -> !binding.listModeScroll.canScrollVertically(-1)
                    else -> true
                }
                forward(event)
                return true
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> tracking = false
            MotionEvent.ACTION_UP -> if (tracking) {
                tracking = false
                val density = root.resources.displayMetrics.density
                val action = classifySwipe((event.rawX-startX)/density, (event.rawY-startY)/density,
                    allowUp, allowDown, allowHorizontal)
                if (action != Swipe.NONE) {
                    val cancel = MotionEvent.obtain(event)
                    cancel.action = MotionEvent.ACTION_CANCEL
                    forward(cancel)
                    cancel.recycle()
                    when (action) {
                        Swipe.PREVIOUS -> move(-1)
                        Swipe.NEXT -> move(1)
                        Swipe.UNLOCK -> unlock()
                        Swipe.NOTIFICATIONS -> hideCard() // Reveal the native keyguard and its protected notifications.
                        Swipe.NONE -> Unit
                    }
                    return true
                }
            }
        }
        return forward(event)
    }

}
