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
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.lockvocab.enzh.util.BilingualTtsHelper
import com.lockvocab.enzh.R
import com.lockvocab.enzh.BuildConfig
import com.lockvocab.enzh.update.AppUpdates
import com.lockvocab.enzh.update.RELEASES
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
    private lateinit var tts: BilingualTtsHelper
    private var currentTab = 0
    private var renderingControls = false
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

        edgeToEdge(binding.rootContainer)
        tts = BilingualTtsHelper(this)
        repo = VocabRepository(this)
        syncManager = OnlineVocabSyncManager(repo)

        requestNotificationPermissionIfNeeded()
        renderOpenPacksMenu()
        setupControls()
        setupUpdates()
        selectTab(savedInstanceState?.getInt("tab") ?: 0)
        openUpdateSection()
        refreshUi()

        if (repo.shouldAutoSyncNow()) {
            triggerOnlineSync(repo.onlineSourceUrl, silent = true)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("tab", currentTab)
        super.onSaveInstanceState(outState)
    }

    private fun selectTab(index: Int): Unit = with(binding) {
        currentTab = index
        val tabs = listOf(todayTab, libraryTab, settingsTab)
        val buttons = listOf(navToday, navLibrary, navSettings)
        tabs.forEachIndexed { i, page ->
            page.isVisible = i == index
            buttons[i].isSelected = i == index
            buttons[i].setTextColor(getColor(if (i == index) R.color.accent_cyan else R.color.text_secondary))
            buttons[i].setOnClickListener { selectTab(i) }
        }
        currentFocus?.clearFocus()
        androidx.core.view.WindowCompat.getInsetsController(window, root)
            .hide(androidx.core.view.WindowInsetsCompat.Type.ime())
    }

    private fun study(index: Int) {
        startActivity(Intent(this, StudyPreviewActivity::class.java)
            .putExtra(LockScreenActivity.PREVIEW_INDEX, index))
    }

    override fun onDestroy() {
        tts.shutdown()
        super.onDestroy()
    }

    private var awaitingInstall = false
    private var checking = false

    private fun setupUpdates() = with(binding) {
        appVersion.text = "LockVocab ${BuildConfig.VERSION_NAME}"
        autoUpdate.isEnabled = !BuildConfig.DEBUG
        autoUpdate.isChecked = AppUpdates.enabled(this@MainActivity)
        autoUpdate.setOnCheckedChangeListener { button, checked ->
            val enabled = AppUpdates.schedule(this@MainActivity, checked)
            if (checked && !enabled) button.isChecked = false
            renderUpdateStatus()
            if (enabled && !packageManager.canRequestPackageInstalls()) requestInstallPermission()
        }
        checkUpdate.setOnClickListener { checkForUpdate(false) }
        installUpdate.setOnClickListener {
            if (BuildConfig.DEBUG) {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES))) }
                    .onFailure { Toast.makeText(this@MainActivity, RELEASES, Toast.LENGTH_LONG).show() }
            } else if (packageManager.canRequestPackageInstalls()) {
                checkForUpdate(true)
            } else {
                awaitingInstall = true
                requestInstallPermission()
            }
        }
        renderUpdateStatus()
    }

    private fun requestInstallPermission() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
        } catch (_: android.content.ActivityNotFoundException) {
            awaitingInstall = false
            Toast.makeText(this, "Mở Cài đặt hệ thống để cho phép LockVocab cài bản cập nhật.", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderUpdateStatus(message: String? = null) = with(binding) {
        val pending = AppUpdates.pending(this@MainActivity)
        installUpdate.isVisible = pending != null || BuildConfig.DEBUG
        installUpdate.text = if (BuildConfig.DEBUG) "Xem bản chính thức trên GitHub" else "Cài bản 4.0.$pending"
        updateStatus.text = message ?: when {
            BuildConfig.DEBUG -> "Bản thử cài riêng. Tự cập nhật chỉ có ở bản chính thức."
            pending != null -> "Đã có phiên bản mới. Nhấn Cài để kiểm tra và cập nhật."
            autoUpdate.isChecked && !packageManager.canRequestPackageInstalls() ->
                "Chưa có quyền cài ứng dụng. Máy sẽ báo khi có bản mới."
            else -> "Kiểm tra GitHub khoảng 6 giờ một lần trên mạng không tính phí. Android có thể yêu cầu xác nhận."
        }
    }

    private fun checkForUpdate(install: Boolean) {
        if (checking) return
        checking = true
        binding.installUpdate.isEnabled = false
        binding.checkUpdate.isEnabled = false
        renderUpdateStatus(if (install) "Đang tải và kiểm tra chữ ký…" else "Đang kiểm tra GitHub…")
        AppUpdates.run(this, background = false, install = install) { message, installer ->
            if (isDestroyed || isFinishing) return@run
            checking = false
            binding.installUpdate.isEnabled = true
            binding.checkUpdate.isEnabled = true
            renderUpdateStatus(message)
            if (installer != null && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                runCatching { startActivity(installer) }
                    .onFailure { renderUpdateStatus("Không mở được trình cài đặt của Android.") }
            }
        }
    }

    private fun openUpdateSection() {
        if (intent.getBooleanExtra(AppUpdates.OPEN_UPDATES, false)) {
            intent.removeExtra(AppUpdates.OPEN_UPDATES)
            selectTab(2)
            binding.settingsTab.post { binding.checkUpdate.requestRectangleOnScreen(
                android.graphics.Rect(0, 0, binding.checkUpdate.width, binding.checkUpdate.height), true) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openUpdateSection()
    }

    override fun onResume() {
        super.onResume()
        if (repo.isServiceEnabled) LockScreenService.start(this)
        refreshUi()
        if (!checking) renderUpdateStatus()
        if (awaitingInstall) {
            awaitingInstall = false
            if (packageManager.canRequestPackageInstalls()) checkForUpdate(true)
        }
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
        val available = repo.getAvailablePackNames().toSet()
        OpenPackCatalog.packs.forEach { pack ->
            val row = layoutInflater.inflate(R.layout.item_open_pack_row, binding.openPacksContainer, false)
            val tvTitle = row.findViewById<TextView>(R.id.tvPackTitle)
            val tvSub = row.findViewById<TextView>(R.id.tvPackSubtitle)
            val btnDownload = row.findViewById<TextView>(R.id.btnDownloadPack)

            tvTitle.text = pack.title
            tvSub.text = pack.subtitle

            val isAlreadyLoaded = pack.title in available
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

            binding.openPacksContainer.addView(row)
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

    private fun openOverlaySettings() {
        val settings = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        runCatching { startActivity(settings) }.recoverCatching {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
        }.onFailure {
            Toast.makeText(this, "Vào Cài đặt của máy, cho phép LockVocab hiển thị trên ứng dụng khác.",
                Toast.LENGTH_LONG).show()
        }
    }

    private fun renderLockStatus() = with(binding) {
        val enabled = repo.isServiceEnabled
        val permission = Settings.canDrawOverlays(this@MainActivity)
        allowLockOverlay.isVisible = enabled && !permission
        lockStatus.text = when {
            !enabled -> "Bật để học mỗi khi màn hình khóa sáng lên."
            !permission -> "Cần quyền hiển thị trên ứng dụng khác. Chọn LockVocab trong danh sách của máy."
            repo.lockCompatibility -> "Đang dùng chế độ tương thích. Khóa máy rồi bật màn hình để thử."
            else -> "Khóa máy rồi bật màn hình để thử. Nếu thẻ bị ẩn, vào Cài đặt → Chế độ tương thích Vivo."
        }
    }

    private fun setupControls() {
        binding.allowLockOverlay.setOnClickListener { openOverlaySettings() }
        binding.compatibilityMode.isChecked = repo.lockCompatibility
        binding.compatibilityMode.setOnCheckedChangeListener { _, enabled ->
            repo.lockCompatibility = enabled
            renderLockStatus()
        }
        binding.switchLockService.setOnCheckedChangeListener { _, isChecked ->
            if (renderingControls) return@setOnCheckedChangeListener
            repo.isServiceEnabled = isChecked
            renderLockStatus()
            if (isChecked) {
                LockScreenService.start(this)
                if (!Settings.canDrawOverlays(this)) openOverlaySettings()
            } else {
                LockScreenService.stop(this)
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
            study(0)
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

        binding.btnOverlayPermission.setOnClickListener { openOverlaySettings() }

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

        binding.addFromLibrary.setOnClickListener { showAddWordDialog() }
        binding.btnAddWord.setOnClickListener {
            showAddWordDialog()
        }

        binding.btnSimulateNextDay.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Chuyển bộ từ?")
                .setMessage("Các từ mới hôm nay sẽ chuyển vào nhóm ôn tập.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Chuyển") { _, _ -> nextDeck() }.show()
        }

        fun stepper(label: TextView, minus: View, plus: View, min: Int, value: Int) {
            label.text = value.toString()
            minus.setOnClickListener { label.text = (label.text.toString().toInt() - 1).coerceAtLeast(min).toString() }
            plus.setOnClickListener { label.text = (label.text.toString().toInt() + 1).coerceAtMost(20).toString() }
        }
        with(binding) {
            stepper(dailyNewCount, lessNew, moreNew, 1, repo.dailyNewCount)
            stepper(dailyReviewCount, lessReview, moreReview, 0, repo.dailyReviewCount)
        }
        binding.btnSaveQuota.setOnClickListener {
            repo.dailyNewCount = binding.dailyNewCount.text.toString().toInt()
            repo.dailyReviewCount = binding.dailyReviewCount.text.toString().toInt()
            Toast.makeText(this, "Đã lưu mục tiêu cho bộ từ tiếp theo.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun nextDeck() {
        val nextDeck = repo.getTodayDeck(forceSimulateNextDay = true)
        refreshUi()
        syncManager.enrichDeckAsync(nextDeck) { changed ->
            if (changed) runOnUiThread { refreshUi() }
        }
        selectTab(0)
    }

    private fun triggerOnlineSync(url: String, silent: Boolean) {
        if (!silent) {
            binding.btnSyncOnline.isEnabled = false
            binding.btnSyncOnline.text = "Đang đồng bộ..."
        }
        syncManager.syncFromUrlAsync(url) { result ->
            runOnUiThread {
                binding.btnSyncOnline.isEnabled = true
                binding.btnSyncOnline.text = "Đồng bộ ngay"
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
        renderingControls = true
        binding.switchLockService.isChecked = repo.isServiceEnabled
        renderLockStatus()
        binding.switchAutoSync.isChecked = repo.isAutoSyncDaily
        renderingControls = false
        if (binding.etOnlineUrl.text.isNullOrBlank() && repo.onlineSourceUrl.isNotBlank()) {
            binding.etOnlineUrl.setText(repo.onlineSourceUrl)
        }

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
        binding.tvStats.text = "$total từ   ·   $learned đã gặp   ·   $reviewHits lượt ôn"
        binding.todayDate.text = SimpleDateFormat("EEEE, d 'tháng' M", Locale("vi", "VN"))
            .format(Date()).replaceFirstChar { it.uppercase() }
        binding.todayCount.text = deck.count { it.tag == DisplayTag.TODAY_NEW }.toString()
        binding.reviewCount.text = deck.count { it.tag == DisplayTag.RANDOM_REVIEW }.toString()
        binding.seenCount.text = learned.toString()
        binding.tvCount.text = "${deck.size} từ"
        binding.todayRows.showWords(deck, tts, { false }, ::study)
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
        val btnAutoLookup = dialogView.findViewById<TextView>(R.id.btnAutoLookup)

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
                    btnAutoLookup.text = "Tra từ tự động"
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
