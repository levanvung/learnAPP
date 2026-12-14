package com.lockvocab.enzh.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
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

    private lateinit var binding: ActivityLockScreenBinding
    private lateinit var repo: VocabRepository
    private lateinit var syncManager: OnlineVocabSyncManager
    private lateinit var tts: BilingualTtsHelper

    private var deck: List<DailyVocabEntry> = emptyList()
    private var currentIndex: Int = 0
    private var isListMode: Boolean = false
    private var slowMode: Boolean = false
    private var loadedDate: String = ""

    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClock()
            clockHandler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureShowOnLockScreen()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityLockScreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { view, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(
                view.paddingLeft,
                sysBars.top + 24,
                view.paddingRight,
                sysBars.bottom + 24
            )
            insets
        }

        repo = VocabRepository(this)
        syncManager = OnlineVocabSyncManager(repo)
        tts = BilingualTtsHelper(this)

        loadDeck()
        setupListeners()
        updateClock()
    }

    private fun configureShowOnLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(false)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    }

    private fun loadDeck(keepIndex: Boolean = false) {
        loadedDate = LocalDate.now().toString()
        deck = repo.getTodayDeck()
        if (!keepIndex || currentIndex >= deck.size) {
            currentIndex = 0
        }
        renderCurrentCard()
        renderFullList()

        // Silently fetch missing IPA / Vietnamese meaning for today's words and cache permanently
        syncManager.enrichDeckAsync(deck) { changed ->
            if (changed) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        deck = repo.getTodayDeck()
                        renderCurrentCard()
                        renderFullList()
                    }
                }
            }
        }
    }

    private fun setupListeners() {
        binding.btnPrev.setOnClickListener {
            if (deck.isEmpty()) return@setOnClickListener
            currentIndex = if (currentIndex > 0) currentIndex - 1 else deck.lastIndex
            renderCurrentCard()
        }

        binding.btnNext.setOnClickListener {
            if (deck.isEmpty()) return@setOnClickListener
            currentIndex = (currentIndex + 1) % deck.size
            renderCurrentCard()
        }

        binding.btnSpeakEn.setOnClickListener {
            deck.getOrNull(currentIndex)?.let { tts.speakEnglish(it.item.en, slow = slowMode) }
        }

        binding.btnSpeakZh.setOnClickListener {
            deck.getOrNull(currentIndex)?.let { tts.speakChinese(it.item.zh, slow = slowMode) }
        }

        binding.btnSpeakExampleEn.setOnClickListener {
            deck.getOrNull(currentIndex)?.let {
                if (it.item.exampleEn.isNotBlank()) tts.speakEnglish(it.item.exampleEn, slow = slowMode)
            }
        }

        binding.btnSpeakExampleZh.setOnClickListener {
            deck.getOrNull(currentIndex)?.let {
                if (it.item.exampleZh.isNotBlank()) tts.speakChinese(it.item.exampleZh, slow = slowMode)
            }
        }

        binding.btnSlowToggle.setOnClickListener {
            slowMode = !slowMode
            binding.btnSlowToggle.text = if (slowMode) "Tốc độ: Chậm 0.7x" else "Tốc độ: Chuẩn 1.0x"
        }

        binding.btnToggleMode.setOnClickListener {
            isListMode = !isListMode
            binding.cardModeContainer.visibility = if (isListMode) View.GONE else View.VISIBLE
            binding.listModeScroll.visibility = if (isListMode) View.VISIBLE else View.GONE
            binding.btnToggleMode.text = if (isListMode) "Chế độ Thẻ" else "Xem tất cả (${deck.size})"
        }

        binding.btnDismissLayer.setOnClickListener {
            finish()
            overridePendingTransition(0, 0)
        }
    }

    @SuppressLint("SetTextI18n")
    private fun renderCurrentCard() {
        val entry = deck.getOrNull(currentIndex) ?: return
        val item = entry.item

        binding.tvProgress.text = "${currentIndex + 1} / ${deck.size}"
        if (entry.tag == DisplayTag.TODAY_NEW) {
            binding.tvTag.text = "HÔM NAY • ${item.pack}"
            binding.tvTag.setBackgroundResource(R.drawable.bg_tag_today)
        } else {
            binding.tvTag.text = "ÔN TẬP LẦN ${item.reviewCount} • ${item.pack}"
            binding.tvTag.setBackgroundResource(R.drawable.bg_tag_review)
        }

        binding.tvEnglish.text = item.en
        binding.tvIpa.text = item.ipa.ifBlank { "Bấm 🔊 để nghe phát âm" }
        binding.tvChinese.text = item.zh
        binding.tvPinyin.text = item.pinyin.ifBlank { "—" }
        binding.tvVietnamese.text = item.vi.ifBlank { "(Đang tải nghĩa tiếng Việt...)" }

        binding.tvExampleEn.text = item.exampleEn.ifBlank { "—" }
        binding.tvExampleZh.text = item.exampleZh.ifBlank { "—" }
        binding.btnToggleMode.text = if (isListMode) "Chế độ Thẻ" else "Xem tất cả (${deck.size})"
    }

    @SuppressLint("SetTextI18n")
    private fun renderFullList() {
        binding.listContainer.removeAllViews()
        deck.forEachIndexed { idx, entry ->
            val itemView = layoutInflater.inflate(R.layout.item_lock_vocab_row, binding.listContainer, false)
            val tvBadge = itemView.findViewById<TextView>(R.id.tvRowBadge)
            val tvMain = itemView.findViewById<TextView>(R.id.tvRowMain)
            val tvSub = itemView.findViewById<TextView>(R.id.tvRowSub)
            val btnRowEn = itemView.findViewById<TextView>(R.id.btnRowEn)
            val btnRowZh = itemView.findViewById<TextView>(R.id.btnRowZh)

            tvBadge.text = if (entry.tag == DisplayTag.TODAY_NEW) "MỚI" else "ÔN"
            tvBadge.setBackgroundResource(
                if (entry.tag == DisplayTag.TODAY_NEW) R.drawable.bg_tag_today else R.drawable.bg_tag_review
            )
            tvMain.text = "${entry.item.en}  •  ${entry.item.zh}"
            val subIpa = entry.item.ipa.ifBlank { "" }
            val subPy = entry.item.pinyin.ifBlank { "" }
            val phonLine = listOf(subIpa, subPy).filter { it.isNotBlank() }.joinToString("  |  ")
            val viLine = entry.item.vi.ifBlank { "(Đang tải nghĩa Việt...)" }
            tvSub.text = if (phonLine.isNotBlank()) "$phonLine
$viLine" else viLine

            btnRowEn.setOnClickListener { tts.speakEnglish(entry.item.en, slow = slowMode) }
            btnRowZh.setOnClickListener { tts.speakChinese(entry.item.zh, slow = slowMode) }
            itemView.setOnClickListener {
                currentIndex = idx
                isListMode = false
                binding.cardModeContainer.visibility = View.VISIBLE
                binding.listModeScroll.visibility = View.GONE
                renderCurrentCard()
            }

            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
            binding.listContainer.addView(itemView, lp)
        }
    }

    private fun updateClock() {
        val now = Date()
        binding.tvLockClock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        binding.tvLockDate.text = SimpleDateFormat("EEEE, dd/MM/yyyy", Locale("vi", "VN")).format(now)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (loadedDate != LocalDate.now().toString()) {
            loadDeck()
        }
    }

    override fun onResume() {
        super.onResume()
        if (loadedDate != LocalDate.now().toString()) {
            loadDeck()
        }
        clockHandler.post(clockRunnable)
    }

    override fun onPause() {
        super.onPause()
        clockHandler.removeCallbacks(clockRunnable)
    }

    override fun onDestroy() {
        super.onDestroy()
        tts.shutdown()
    }
}
