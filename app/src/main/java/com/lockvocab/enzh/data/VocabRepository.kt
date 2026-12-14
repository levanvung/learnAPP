package com.lockvocab.enzh.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.lockvocab.enzh.model.DailyVocabEntry
import com.lockvocab.enzh.model.DisplayTag
import com.lockvocab.enzh.model.VocabItem
import java.time.LocalDate
import kotlin.random.Random

class VocabRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    companion object {
        const val FILTER_ALL = "Tất cả kho từ"
        private const val PREFS_NAME = "lock_vocab_enzh_prefs"
        private const val KEY_ALL_VOCAB = "all_vocab_json"
        private const val KEY_ACTIVE_DATE = "active_date"
        private const val KEY_TODAY_NEW_IDS = "today_new_ids"
        private const val KEY_TODAY_REVIEW_IDS = "today_review_ids"
        private const val KEY_DAILY_NEW_COUNT = "daily_new_count"
        private const val KEY_DAILY_REVIEW_COUNT = "daily_review_count"
        private const val KEY_SERVICE_ENABLED = "service_enabled"
        private const val KEY_ONLINE_URL = "online_source_url"
        private const val KEY_AUTO_SYNC_DAILY = "auto_sync_daily"
        private const val KEY_LAST_SYNC_TIME = "last_sync_time"
        private const val KEY_LAST_SYNC_SUMMARY = "last_sync_summary"
        private const val KEY_SELECTED_PACK = "selected_pack_filter"
    }

    var dailyNewCount: Int
        get() = prefs.getInt(KEY_DAILY_NEW_COUNT, 5).coerceIn(1, 20)
        set(value) = prefs.edit().putInt(KEY_DAILY_NEW_COUNT, value.coerceIn(1, 20)).apply()

    var dailyReviewCount: Int
        get() = prefs.getInt(KEY_DAILY_REVIEW_COUNT, 4).coerceIn(0, 20)
        set(value) = prefs.edit().putInt(KEY_DAILY_REVIEW_COUNT, value.coerceIn(0, 20)).apply()

    var isServiceEnabled: Boolean
        get() = prefs.getBoolean(KEY_SERVICE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SERVICE_ENABLED, value).apply()

    var onlineSourceUrl: String
        get() = prefs.getString(KEY_ONLINE_URL, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ONLINE_URL, value.trim()).apply()

    var isAutoSyncDaily: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SYNC_DAILY, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SYNC_DAILY, value).apply()

    var lastSyncTimeMillis: Long
        get() = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SYNC_TIME, value).apply()

    var lastSyncSummary: String
        get() = prefs.getString(KEY_LAST_SYNC_SUMMARY, "Chưa tải gói online (đang dùng 30 từ mặc định)") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_SYNC_SUMMARY, value).apply()

    var selectedPackFilter: String
        get() = prefs.getString(KEY_SELECTED_PACK, FILTER_ALL) ?: FILTER_ALL
        set(value) = prefs.edit().putString(KEY_SELECTED_PACK, value).apply()

    @Synchronized
    fun getAllVocab(): MutableList<VocabItem> {
        val savedJson = prefs.getString(KEY_ALL_VOCAB, null)
        if (!savedJson.isNullOrBlank()) {
            val type = object : TypeToken<MutableList<VocabItem>>() {}.type
            return gson.fromJson(savedJson, type) ?: mutableListOf()
        }
        val defaults = loadDefaultFromAssets()
        saveAllVocab(defaults)
        return defaults
    }

    private fun loadDefaultFromAssets(): MutableList<VocabItem> {
        val jsonText = context.assets.open("default_vocab.json").bufferedReader().use { it.readText() }
        val type = object : TypeToken<MutableList<VocabItem>>() {}.type
        return gson.fromJson(jsonText, type) ?: mutableListOf()
    }

    @Synchronized
    private fun saveAllVocab(list: List<VocabItem>) {
        prefs.edit().putString(KEY_ALL_VOCAB, gson.toJson(list)).apply()
    }

    fun getAvailablePackNames(): List<String> {
        val packs = getAllVocab().map { it.pack.ifBlank { "Gói mặc định" } }.distinct().sorted()
        return listOf(FILTER_ALL) + packs
    }

    @Synchronized
    fun mergeOnlineVocab(incoming: List<VocabItem>): Triple<Int, Int, Int> {
        val current = getAllVocab()
        val keyToIndex = mutableMapOf<String, Int>()
        current.forEachIndexed { idx, item ->
            keyToIndex[dedupeKey(item.en, item.zh)] = idx
        }

        var nextId = (current.maxOfOrNull { it.id } ?: 0) + 1
        var added = 0
        var updated = 0

        for (raw in incoming) {
            val key = dedupeKey(raw.en, raw.zh)
            val existingIdx = keyToIndex[key]
            if (existingIdx != null) {
                val old = current[existingIdx]
                val merged = old.copy(
                    ipa = raw.ipa.ifBlank { old.ipa },
                    pinyin = raw.pinyin.ifBlank { old.pinyin },
                    vi = raw.vi.ifBlank { old.vi },
                    exampleEn = raw.exampleEn.ifBlank { old.exampleEn },
                    exampleZh = raw.exampleZh.ifBlank { old.exampleZh },
                    pack = raw.pack.ifBlank { old.pack }
                )
                if (merged != old) {
                    current[existingIdx] = merged
                    updated++
                }
            } else {
                val newItem = VocabItem(
                    id = nextId++,
                    en = raw.en.trim(),
                    ipa = raw.ipa.trim(),
                    zh = raw.zh.trim(),
                    pinyin = raw.pinyin.trim(),
                    vi = raw.vi.trim(),
                    exampleEn = raw.exampleEn.trim(),
                    exampleZh = raw.exampleZh.trim(),
                    pack = raw.pack.ifBlank { "Gói Online" }
                )
                current.add(newItem)
                keyToIndex[key] = current.lastIndex
                added++
            }
        }

        saveAllVocab(current)
        return Triple(added, updated, current.size)
    }

    @Synchronized
    fun updateEnrichedFields(id: Int, ipa: String, pinyin: String, vi: String, exampleEn: String) {
        val all = getAllVocab()
        val idx = all.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val old = all[idx]
            all[idx] = old.copy(
                ipa = ipa.ifBlank { old.ipa },
                pinyin = pinyin.ifBlank { old.pinyin },
                vi = vi.ifBlank { old.vi },
                exampleEn = exampleEn.ifBlank { old.exampleEn }
            )
            saveAllVocab(all)
        }
    }

    private fun dedupeKey(en: String, zh: String): String {
        return "${en.trim().lowercase()}|${zh.trim()}"
    }

    fun shouldAutoSyncNow(): Boolean {
        if (!isAutoSyncDaily || onlineSourceUrl.isBlank()) return false
        val twelveHoursMs = 12L * 60L * 60L * 1000L
        return (System.currentTimeMillis() - lastSyncTimeMillis) > twelveHoursMs
    }

    @Synchronized
    fun addCustomVocab(
        en: String,
        ipa: String,
        zh: String,
        pinyin: String,
        vi: String,
        exampleEn: String = "",
        exampleZh: String = ""
    ): VocabItem {
        val all = getAllVocab()
        val nextId = (all.maxOfOrNull { it.id } ?: 0) + 1
        val item = VocabItem(
            id = nextId,
            en = en.trim(),
            ipa = ipa.trim(),
            zh = zh.trim(),
            pinyin = pinyin.trim(),
            vi = vi.trim(),
            exampleEn = exampleEn.trim(),
            exampleZh = exampleZh.trim(),
            pack = "Tự thêm"
        )
        all.add(0, item)
        saveAllVocab(all)
        return item
    }

    /**
     * Re-picks today's deck using the newly selected pack filter (e.g., right after downloading HSK 3.0 or Oxford B2).
     */
    fun refreshTodayDeckForCurrentFilter(): List<DailyVocabEntry> {
        prefs.edit().remove(KEY_ACTIVE_DATE).apply()
        return getTodayDeck(forceSimulateNextDay = false)
    }

    @Synchronized
    fun getTodayDeck(forceSimulateNextDay: Boolean = false): List<DailyVocabEntry> {
        val today = LocalDate.now().toString()
        val savedDate = prefs.getString(KEY_ACTIVE_DATE, null)
        val allVocab = getAllVocab()
        val vocabById = allVocab.associateBy { it.id }

        if (!forceSimulateNextDay && savedDate == today) {
            val todayNewIds = getIntList(KEY_TODAY_NEW_IDS)
            val todayReviewIds = getIntList(KEY_TODAY_REVIEW_IDS)
            if (todayNewIds.isNotEmpty() || todayReviewIds.isNotEmpty()) {
                val result = mutableListOf<DailyVocabEntry>()
                todayNewIds.mapNotNull { vocabById[it] }
                    .forEach { result.add(DailyVocabEntry(it, DisplayTag.TODAY_NEW)) }
                todayReviewIds.mapNotNull { vocabById[it] }
                    .forEach { result.add(DailyVocabEntry(it, DisplayTag.RANDOM_REVIEW)) }
                if (result.isNotEmpty()) return result
            }
        }

        val activeFilter = selectedPackFilter
        val filteredPool = if (activeFilter == FILTER_ALL) {
            allVocab
        } else {
            allVocab.filter { it.pack == activeFilter }.ifEmpty { allVocab }
        }

        val effectiveDate = if (forceSimulateNextDay) {
            val prevNewIds = getIntList(KEY_TODAY_NEW_IDS).toSet()
            val yesterday = LocalDate.now().minusDays(1).toString()
            allVocab.forEach { item ->
                if (item.id in prevNewIds && item.firstShownDate == today) {
                    item.firstShownDate = yesterday
                }
            }
            today
        } else {
            today
        }

        // 1. Pick today's new words (locked for 24h)
        val unseen = filteredPool.filter { it.firstShownDate == null }
        val chosenNew = unseen.shuffled(Random(System.currentTimeMillis())).take(dailyNewCount)
        chosenNew.forEach { item ->
            item.firstShownDate = effectiveDate
        }

        // 2. Pick random review words from previous days
        val reviewPool = filteredPool.filter {
            it.firstShownDate != null && it.firstShownDate != effectiveDate
        }
        val chosenReview = reviewPool
            .sortedBy { it.reviewCount }
            .groupBy { it.reviewCount }
            .values
            .flatMap { it.shuffled(Random(System.nanoTime())) }
            .take(dailyReviewCount)

        chosenReview.forEach { item ->
            item.reviewCount += 1
            item.lastReviewedDate = effectiveDate
        }

        saveAllVocab(allVocab)
        saveIntList(KEY_TODAY_NEW_IDS, chosenNew.map { it.id })
        saveIntList(KEY_TODAY_REVIEW_IDS, chosenReview.map { it.id })
        prefs.edit().putString(KEY_ACTIVE_DATE, effectiveDate).apply()

        val result = mutableListOf<DailyVocabEntry>()
        chosenNew.forEach { result.add(DailyVocabEntry(it, DisplayTag.TODAY_NEW)) }
        chosenReview.forEach { result.add(DailyVocabEntry(it, DisplayTag.RANDOM_REVIEW)) }

        if (result.isEmpty() && filteredPool.isNotEmpty()) {
            filteredPool.shuffled().take(dailyNewCount).forEach {
                result.add(DailyVocabEntry(it, DisplayTag.RANDOM_REVIEW))
            }
        }
        return result
    }

    fun getStats(): Triple<Int, Int, Int> {
        val all = getAllVocab()
        val total = all.size
        val learned = all.count { it.firstShownDate != null }
        val reviewed = all.sumOf { it.reviewCount }
        return Triple(total, learned, reviewed)
    }

    private fun saveIntList(key: String, list: List<Int>) {
        prefs.edit().putString(key, list.joinToString(",")).apply()
    }

    private fun getIntList(key: String): List<Int> {
        val raw = prefs.getString(key, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
    }
}
