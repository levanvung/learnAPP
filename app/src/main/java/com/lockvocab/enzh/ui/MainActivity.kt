package com.lockvocab.enzh.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.lockvocab.enzh.R
import com.lockvocab.enzh.data.OnlineVocabSyncManager
import com.lockvocab.enzh.data.OpenPackCatalog
import com.lockvocab.enzh.data.VocabRepository
import com.lockvocab.enzh.databinding.ActivityMainBinding
import com.lockvocab.enzh.model.DisplayTag
import com.lockvocab.enzh.model.OpenVocabPack
import com.lockvocab.enzh.service.LockScreenService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repo: VocabRepository
    private lateinit var syncManager: OnlineVocabSyncManager
    private var isUpdatingSpinner = false
    private var activeDownloadingPackId: String? = null

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        refreshUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repo = VocabRepository(this)
        syncManager = OnlineVocabSyncManager(repo)

        requestNotificationPermissionIfNeeded()
        renderOpenPacksMenu()
        setupControls()
        refreshUi()

        if (repo.shouldAutoSyncNow()) {
            triggerOnlineSync(repo.onlineSourceUrl, silent = true)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun renderOpenPacksMenu() {
        binding.openPacksContainer.removeAllViews()
        OpenPackCatalog.packs.forEach { pack ->
            val row = layoutInflater.inflate(R.layout.item_open_pack_row, binding.openPacksContainer, false)
            val tvTitle = row.findViewById<TextView>(R.id.tvPackTitle)
            val tvSub = row.findViewById<TextView>(R.id.tvPackSubtitle)
            val btnDownload = row.findViewById<Button>(R.id.btnDownloadPack)

            tvTitle.text = pack.title
            tvSub.text = pack.subtitle

            val isAlreadyLoaded = repo.getAvailablePackNames().contains(pack.title)
            val isDownloading = activeDownloadingPackId == pack.id
            btnDownload.isEnabled = activeDownloadingPackId == null
            btnDownload.text = when {
                isDownloading -> "Đang tải..."
                isAlreadyLoaded -> "Cập nhật"
                else -> "Tải về"
            }

            btnDownload.setOnClickListener {
                downloadPack(pack)
            }

            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 10 }
            binding.openPacksContainer.addView(row, lp)
        }
    }

    private fun downloadPack(pack: OpenVocabPack) {
        activeDownloadingPackId = pack.id
        renderOpenPacksMenu()
        Toast.makeText(this, "Đang tải gói ${pack.title} từ GitHub...", Toast.LENGTH_SHORT).show()

        syncManager.downloadOpenPackAsync(pack) { result ->
            runOnUiThread {
                activeDownloadingPackId = null
                renderOpenPacksMenu()
                refreshUi()
                Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun setupControls() {
        binding.switchLockService.setOnCheckedChangeListener { _, isChecked ->
            repo.isServiceEnabled = isChecked
            if (isChecked) {
                LockScreenService.start(this)
                Toast.makeText(this, "Đã bật lớp từ vựng màn hình khóa!", Toast.LENGTH_SHORT).show()
            } else {
                LockScreenService.stop(this)
                Toast.makeText(this, "Đã tắt lớp từ vựng màn hình khóa.", Toast.LENGTH_SHORT).show()
            }
        }

        binding.spinnerPackFilter.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (isUpdatingSpinner) return
                val selected = parent?.getItemAtPosition(position)?.toString() ?: return
                if (selected != repo.selectedPackFilter) {
                    repo.selectedPackFilter = selected
                    val newDeck = repo.refreshTodayDeckForCurrentFilter()
                    refreshUi()
                    syncManager.enrichDeckAsync(newDeck) { changed ->
                        if (changed) runOnUiThread { refreshUi() }
                    }
                    Toast.makeText(this@MainActivity, "Đã chuyển sang học: $selected", Toast.LENGTH_SHORT).show()
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        binding.switchAutoSync.setOnCheckedChangeListener { _, isChecked ->
            repo.isAutoSyncDaily = isChecked
        }

        binding.btnSyncOnline.setOnClickListener {
            val url = binding.etOnlineUrl.text.toString().trim()
            triggerOnlineSync(url, silent = false)
        }

        binding.btnPreviewLockScreen.setOnClickListener {
            startActivity(Intent(this, LockScreenActivity::class.java))
        }

        binding.btnVivoPermissions.setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
            Toast.makeText(
                this,
                "Vào Quyền -> Bật 'Hiển thị trên màn hình khóa' & 'Cửa sổ bật lên nền'",
                Toast.LENGTH_LONG
            ).show()
        }

        binding.btnOverlayPermission.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        binding.btnBatteryUnrestricted.setOnClickListener {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                @SuppressLint("BatteryLife")
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Đã tắt tối ưu pin cho app rồi!", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnAddWord.setOnClickListener {
            showAddWordDialog()
        }

        binding.btnSimulateNextDay.setOnClickListener {
            val nextDeck = repo.getTodayDeck(forceSimulateNextDay = true)
            refreshUi()
            syncManager.enrichDeckAsync(nextDeck) { changed ->
                if (changed) runOnUiThread { refreshUi() }
            }
            Toast.makeText(
                this,
                "Đã chuyển sang ngày tiếp theo: Từ cũ đã vào kho Ôn tập ngẫu nhiên!",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.btnSaveQuota.setOnClickListener {
            val newCnt = binding.etDailyNewCount.text.toString().toIntOrNull() ?: 5
            val revCnt = binding.etDailyReviewCount.text.toString().toIntOrNull() ?: 4
            repo.dailyNewCount = newCnt
            repo.dailyReviewCount = revCnt
            Toast.makeText(
                this,
                "Đã lưu: $newCnt từ mới/ngày + $revCnt từ ôn tập ngẫu nhiên/ngày",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun triggerOnlineSync(url: String, silent: Boolean) {
        if (!silent) {
            binding.btnSyncOnline.isEnabled = false
            binding.btnSyncOnline.text = "Đang đồng bộ..."
        }
        syncManager.syncFromUrlAsync(url) { result ->
            runOnUiThread {
                binding.btnSyncOnline.isEnabled = true
                binding.btnSyncOnline.text = "Đồng bộ Link (Google Sheets / JSON)"
                renderOpenPacksMenu()
                refreshUi()
                if (!silent || result.success) {
                    Toast.makeText(this, result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun refreshUi() {
        binding.switchLockService.isChecked = repo.isServiceEnabled
        binding.switchAutoSync.isChecked = repo.isAutoSyncDaily
        if (binding.etOnlineUrl.text.isNullOrBlank() && repo.onlineSourceUrl.isNotBlank()) {
            binding.etOnlineUrl.setText(repo.onlineSourceUrl)
        }
        binding.etDailyNewCount.setText(repo.dailyNewCount.toString())
        binding.etDailyReviewCount.setText(repo.dailyReviewCount.toString())

        // Update Pack Filter Spinner
        isUpdatingSpinner = true
        val packNames = repo.getAvailablePackNames()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, packNames)
        binding.spinnerPackFilter.adapter = adapter
        val targetPos = packNames.indexOf(repo.selectedPackFilter).coerceAtLeast(0)
        binding.spinnerPackFilter.setSelection(targetPos)
        isUpdatingSpinner = false

        val lastTimeStr = if (repo.lastSyncTimeMillis > 0L) {
            SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(repo.lastSyncTimeMillis))
        } else {
            "Chưa đồng bộ"
        }
        binding.tvSyncStatus.text = "${repo.lastSyncSummary} • $lastTimeStr"

        val deck = repo.getTodayDeck()
        val (total, learned, reviewHits) = repo.getStats()
        binding.tvStats.text = "Kho từ: $total từ  •  Đã học: $learned  •  Lượt ôn: $reviewHits"

        val todayNew = deck.filter { it.tag == DisplayTag.TODAY_NEW }
        val todayRev = deck.filter { it.tag == DisplayTag.RANDOM_REVIEW }

        val sb = StringBuilder()
        sb.append("📌 TỪ HÔM NAY (duy trì 24h):
")
        if (todayNew.isEmpty()) {
            sb.append("  (Đã học hết kho từ mới — hãy tải thêm gói HSK / Oxford ở trên!)
")
        } else {
            todayNew.forEach {
                val ipaTxt = if (it.item.ipa.isNotBlank()) " ${it.item.ipa}" else ""
                val pyTxt = if (it.item.pinyin.isNotBlank()) " (${it.item.pinyin})" else ""
                val viTxt = it.item.vi.ifBlank { "(đang tự dịch...)" }
                sb.append("• ${it.item.en}$ipaTxt — ${it.item.zh}$pyTxt: $viTxt
")
            }
        }

        sb.append("
🔁 ÔN TẬP NGẪU NHIÊN TỪ CÁC NGÀY TRƯỚC:
")
        if (todayRev.isEmpty()) {
            sb.append("  (Chưa có từ ngày trước — ngày mai sẽ tự động xuất hiện ngẫu nhiên)
")
        } else {
            todayRev.forEach {
                val pyTxt = if (it.item.pinyin.isNotBlank()) " (${it.item.pinyin})" else ""
                sb.append("• ${it.item.en} — ${it.item.zh}$pyTxt: ${it.item.vi}
")
            }
        }
        binding.tvTodaySummary.text = sb.toString().trim()
    }

    private fun showAddWordDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_vocab, null)
        val etEn = dialogView.findViewById<EditText>(R.id.etEn)
        val etIpa = dialogView.findViewById<EditText>(R.id.etIpa)
        val etZh = dialogView.findViewById<EditText>(R.id.etZh)
        val etPinyin = dialogView.findViewById<EditText>(R.id.etPinyin)
        val etVi = dialogView.findViewById<EditText>(R.id.etVi)
        val etExEn = dialogView.findViewById<EditText>(R.id.etExEn)
        val etExZh = dialogView.findViewById<EditText>(R.id.etExZh)
        val btnAutoLookup = dialogView.findViewById<Button>(R.id.btnAutoLookup)

        btnAutoLookup.setOnClickListener {
            val word = etEn.text.toString().trim()
            if (word.isBlank()) {
                Toast.makeText(this, "Nhập từ tiếng Anh trước để tra tự động!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnAutoLookup.isEnabled = false
            btnAutoLookup.text = "Đang tra online..."
            syncManager.autoLookupEnglishWordAsync(word) { res ->
                runOnUiThread {
                    btnAutoLookup.isEnabled = true
                    btnAutoLookup.text = "Tra IPA, Hán tự, Pinyin & Nghĩa Việt tự động"
                    if (res.error != null) {
                        Toast.makeText(this, res.error, Toast.LENGTH_SHORT).show()
                    } else {
                        if (res.ipa.isNotBlank()) etIpa.setText(res.ipa)
                        if (res.zh.isNotBlank()) etZh.setText(res.zh)
                        if (res.pinyin.isNotBlank()) etPinyin.setText(res.pinyin)
                        if (res.vi.isNotBlank()) etVi.setText(res.vi)
                        if (res.exampleEn.isNotBlank()) etExEn.setText(res.exampleEn)
                        Toast.makeText(this, "Đã điền đủ IPA, Hán tự, Pinyin & Nghĩa Việt!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        AlertDialog.Builder(this)
            .setTitle("Thêm từ vựng Anh - Trung")
            .setView(dialogView)
            .setPositiveButton("Lưu từ") { _, _ ->
                val en = etEn.text.toString().trim()
                val zh = etZh.text.toString().trim()
                val vi = etVi.text.toString().trim()
                if (en.isEmpty() || zh.isEmpty() || vi.isEmpty()) {
                    Toast.makeText(this, "Vui lòng nhập ít nhất Tiếng Anh, Hán tự và Nghĩa Việt", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                repo.addCustomVocab(
                    en = en,
                    ipa = etIpa.text.toString(),
                    zh = zh,
                    pinyin = etPinyin.text.toString(),
                    vi = vi,
                    exampleEn = etExEn.text.toString(),
                    exampleZh = etExZh.text.toString()
                )
                refreshUi()
                Toast.makeText(this, "Đã thêm '$en / $zh' vào kho từ!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
}
