package com.lockvocab.enzh.data

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.reflect.TypeToken
import com.lockvocab.enzh.model.AutoLookupResult
import com.lockvocab.enzh.model.DailyVocabEntry
import com.lockvocab.enzh.model.OpenPackFormat
import com.lockvocab.enzh.model.OpenVocabPack
import com.lockvocab.enzh.model.SyncResult
import com.lockvocab.enzh.model.VocabItem
import com.lockvocab.enzh.util.PinyinConverter
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class OnlineVocabSyncManager(private val repo: VocabRepository) {

    private val executor = Executors.newSingleThreadExecutor()
    private val enrichExecutor = Executors.newSingleThreadExecutor()
    private val gson = Gson()

    /**
     * Downloads a built-in open-source pack from GitHub (HSK 2.0/3.0 or Oxford 3000/5000),
     * merges into local storage, switches active pack filter, and enriches today's deck.
     */
    fun downloadOpenPackAsync(pack: OpenVocabPack, onComplete: (SyncResult) -> Unit) {
        executor.execute {
            val result = downloadOpenPackBlocking(pack)
            onComplete(result)
        }
    }

    private fun downloadOpenPackBlocking(pack: OpenVocabPack): SyncResult {
        return try {
            val body = httpGetWithRedirects(pack.url)
            if (body.isBlank()) {
                return SyncResult(false, message = "Không tải được dữ liệu từ GitHub.")
            }

            val parsed = when (pack.format) {
                OpenPackFormat.HSK_DRKAMELEON -> parseDrKameleonHsk(body, pack.title)
                OpenPackFormat.OXFORD_DNIZFOR -> parseOxfordDnizfor(body, pack.title, pack.levelFilter)
            }

            if (parsed.isEmpty()) {
                return SyncResult(false, message = "Gói '${pack.title}' không có từ phù hợp.")
            }

            val (added, updated, total) = repo.mergeOnlineVocab(parsed)
            repo.selectedPackFilter = pack.title
            // Refresh today's deck so the newly downloaded pack is immediately active
            val todayDeck = repo.refreshTodayDeckForCurrentFilter()
            // Enrich ONLY today's ~5-9 words immediately (IPA + Vietnamese meaning + Pinyin)
            enrichItemsBlocking(todayDeck.map { it.item })

            repo.lastSyncTimeMillis = System.currentTimeMillis()
            repo.lastSyncSummary = "Đã tải '${pack.title}': +$added mới (Tổng $total)"

            SyncResult(
                success = true,
                addedCount = added,
                updatedCount = updated,
                totalCount = total,
                message = "Tải xong ${pack.title}! +$added từ mới (Tổng kho: $total từ). Đã chuyển màn hình khóa sang gói này."
            )
        } catch (e: Exception) {
            SyncResult(false, message = "Lỗi tải gói '${pack.title}': ${e.localizedMessage ?: "Kiểm tra kết nối mạng"}")
        }
    }

    /**
     * Enriches any item in today's active deck that is missing IPA, Pinyin, or Vietnamese meaning.
     * Runs only for the few words shown today (~5-9 words) and caches results permanently offline.
     */
    fun enrichDeckAsync(entries: List<DailyVocabEntry>, onUpdated: (Boolean) -> Unit) {
        val itemsToCheck = entries.map { it.item }.filter {
            it.ipa.isBlank() || it.vi.isBlank() || it.vi.startsWith("(Đang") || it.pinyin.isBlank()
        }
        if (itemsToCheck.isEmpty()) {
            onUpdated(false)
            return
        }
        enrichExecutor.execute {
            val changed = enrichItemsBlocking(itemsToCheck)
            onUpdated(changed)
        }
    }

    private fun enrichItemsBlocking(items: List<VocabItem>): Boolean {
        var anyChanged = false
        for (item in items) {
            var newIpa = item.ipa
            var newPinyin = item.pinyin
            var newVi = item.vi
            var newExEn = item.exampleEn

            // 1. Offline Pinyin via Android ICU if missing
            if (newPinyin.isBlank() && item.zh.isNotBlank()) {
                val py = PinyinConverter.toPinyin(item.zh)
                if (py.isNotBlank()) newPinyin = py
            }

            // 2. IPA & Example via Free Dictionary API (use primary English keyword)
            if (newIpa.isBlank() && item.en.isNotBlank()) {
                val primaryWord = extractPrimaryEnglishLookupWord(item.en)
                if (primaryWord.isNotBlank()) {
                    val (fetchedIpa, fetchedEx) = fetchDictionaryIpaAndExample(primaryWord)
                    if (fetchedIpa.isNotBlank()) newIpa = fetchedIpa
                    if (newExEn.isBlank() && fetchedEx.isNotBlank()) newExEn = fetchedEx
                }
            }

            // 3. Vietnamese meaning via MyMemory API (mostly needed for HSK packs)
            if (newVi.isBlank() || newVi.startsWith("(Đang")) {
                val translatedVi = if (item.zh.isNotBlank()) {
                    fetchMyMemoryTranslation(URLEncoder.encode(item.zh, "UTF-8"), "zh-CN|vi")
                } else {
                    ""
                }.ifBlank {
                    val primaryEn = item.en.substringBefore(";").substringBefore(",").trim()
                    if (primaryEn.isNotBlank()) {
                        fetchMyMemoryTranslation(URLEncoder.encode(primaryEn, "UTF-8"), "en|vi")
                    } else ""
                }
                if (translatedVi.isNotBlank()) {
                    newVi = translatedVi
                }
            }

            if (newIpa != item.ipa || newPinyin != item.pinyin || newVi != item.vi || newExEn != item.exampleEn) {
                repo.updateEnrichedFields(
                    id = item.id,
                    ipa = newIpa,
                    pinyin = newPinyin,
                    vi = newVi,
                    exampleEn = newExEn
                )
                anyChanged = true
            }
        }
        return anyChanged
    }

    private fun extractPrimaryEnglishLookupWord(enText: String): String {
        // e.g. "to like; to be fond of" -> "like", "hobby" -> "hobby"
        val firstChunk = enText
            .substringBefore(";")
            .substringBefore(",")
            .substringBefore("(")
            .trim()
            .removePrefix("to ")
            .removePrefix("a ")
            .removePrefix("an ")
            .trim()
        // Only query Free Dictionary for single-word or short 2-word expressions
        val words = firstChunk.split(Regex("\s+")).filter { it.matches(Regex("[A-Za-z-]+")) }
        return if (words.size == 1) words.first() else ""
    }

    /**
     * Parses drkameleon/complete-hsk-vocabulary JSON:
     * [{"simplified":"爱好","forms":[{"transcriptions":{"pinyin":"ài hào"},"meanings":["to like; ..."]}]}]
     */
    private fun parseDrKameleonHsk(jsonText: String, packName: String): List<VocabItem> {
        val root = JsonParser.parseString(jsonText)
        if (!root.isJsonArray) return emptyList()
        val result = mutableListOf<VocabItem>()

        root.asJsonArray.forEachIndexed { idx, el ->
            if (!el.isJsonObject) return@forEachIndexed
            val obj = el.asJsonObject
            val zh = obj.optStr("simplified")
            if (zh.isBlank()) return@forEachIndexed

            var pinyin = ""
            var enMeaning = ""
            val forms = obj.getAsJsonArray("forms")
            if (forms != null && forms.size() > 0) {
                val form0 = forms[0].asJsonObject
                pinyin = form0.getAsJsonObject("transcriptions")?.optStr("pinyin") ?: ""
                val meanings = form0.getAsJsonArray("meanings")
                if (meanings != null && meanings.size() > 0) {
                    val cleanList = mutableListOf<String>()
                    for (m in meanings) {
                        val s = m.asString.trim()
                        if (s.isNotBlank() && !s.startsWith("CL:") && !s.startsWith("variant of")) {
                            cleanList.add(s)
                        }
                        if (cleanList.size >= 2) break
                    }
                    enMeaning = cleanList.joinToString("; ")
                    if (enMeaning.isBlank()) {
                        enMeaning = meanings[0].asString.trim()
                    }
                }
            }

            if (pinyin.isBlank()) {
                pinyin = PinyinConverter.toPinyin(zh)
            }
            val displayEn = enMeaning.substringBefore(";").trim().ifBlank { enMeaning }
            if (displayEn.isNotBlank()) {
                result.add(
                    VocabItem(
                        id = idx + 1,
                        en = displayEn.replaceFirstChar { it.uppercase() },
                        ipa = "",
                        zh = zh,
                        pinyin = pinyin,
                        vi = "", // Will be auto-translated for today's active deck
                        exampleEn = if (enMeaning.length > displayEn.length) "EN: $enMeaning" else "",
                        exampleZh = "",
                        pack = packName
                    )
                )
            }
        }
        return result
    }

    /**
     * Parses dnizfor/vocabulary-flashcard-dataset data/data.json (Oxford 3000/5000 A1-C1).
     * Each entry has: word, mean, type, level, translations (array of {code/lang, translation/text}).
     */
    private fun parseOxfordDnizfor(
        jsonText: String,
        packName: String,
        levelFilter: Set<String>
    ): List<VocabItem> {
        val root = JsonParser.parseString(jsonText)
        val arr = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject && root.asJsonObject.has("data") -> root.asJsonObject.getAsJsonArray("data")
            root.isJsonObject && root.asJsonObject.has("items") -> root.asJsonObject.getAsJsonArray("items")
            else -> return emptyList()
        }

        val result = mutableListOf<VocabItem>()
        arr.forEachIndexed { idx, el ->
            if (!el.isJsonObject) return@forEachIndexed
            val obj = el.asJsonObject
            val level = obj.optStr("level").uppercase()
            if (levelFilter.isNotEmpty() && level !in levelFilter) return@forEachIndexed

            val en = obj.optStr("word")
            if (en.isBlank()) return@forEachIndexed
            val meanEn = obj.optStr("mean")
            val pos = obj.optStr("type")

            var zh = ""
            var vi = ""

            val transEl = obj.get("translations")
            if (transEl != null) {
                when {
                    transEl.isJsonArray -> {
                        for (t in transEl.asJsonArray) {
                            if (!t.isJsonObject) continue
                            val tObj = t.asJsonObject
                            val (code, text) = extractTranslationPair(tObj)
                            when (code.lowercase()) {
                                "zh-cn", "zh", "zh_cn", "chinese" -> if (zh.isBlank()) zh = text
                                "vi", "vn", "vietnamese" -> if (vi.isBlank()) vi = text
                            }
                        }
                    }
                    transEl.isJsonObject -> {
                        val tMap = transEl.asJsonObject
                        zh = tMap.optStr("zh-CN").ifBlank { tMap.optStr("zh") }
                        vi = tMap.optStr("vi")
                    }
                }
            }

            if (zh.isNotBlank() || vi.isNotBlank()) {
                val pinyin = if (zh.isNotBlank()) PinyinConverter.toPinyin(zh) else ""
                val displayPos = if (pos.isNotBlank()) "($pos) " else ""
                result.add(
                    VocabItem(
                        id = idx + 1,
                        en = en.replaceFirstChar { it.uppercase() },
                        ipa = "", // Auto-enriched for today's active deck via Free Dictionary API
                        zh = zh.ifBlank { "—" },
                        pinyin = pinyin,
                        vi = vi.ifBlank { "" },
                        exampleEn = if (meanEn.isNotBlank()) "$displayPos$meanEn" else "",
                        exampleZh = "CEFR $level • Oxford",
                        pack = packName
                    )
                )
            }
        }
        return result
    }

    private fun extractTranslationPair(tObj: JsonObject): Pair<String, String> {
        val codeKeys = listOf("code", "lang", "language", "languageCode", "langCode", "locale")
        val textKeys = listOf("translation", "text", "value", "word", "meaning", "translatedText")

        var code = ""
        var text = ""
        for (k in codeKeys) {
            val v = tObj.optStr(k)
            if (v.isNotBlank()) {
                code = v
                break
            }
        }
        for (k in textKeys) {
            val v = tObj.optStr(k)
            if (v.isNotBlank()) {
                text = v
                break
            }
        }
        // Fallback if schema uses a single { "zh-CN": "..." } object inside array
        if (code.isBlank() && tObj.size() == 1) {
            val entry = tObj.entrySet().first()
            code = entry.key
            text = entry.value.takeIf { it.isJsonPrimitive }?.asString?.trim() ?: ""
        }
        return code to text
    }

    fun syncFromUrlAsync(rawUrl: String, onComplete: (SyncResult) -> Unit) {
        executor.execute {
            val result = syncFromUrlBlocking(rawUrl)
            onComplete(result)
        }
    }

    fun syncFromUrlBlocking(rawUrl: String): SyncResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            return SyncResult(false, message = "Vui lòng nhập link Google Sheets hoặc JSON/CSV.")
        }
        if (!trimmed.startsWith("https://")) {
            return SyncResult(false, message = "Link online phải bắt đầu bằng https://")
        }

        return try {
            val resolvedUrl = normalizeSourceUrl(trimmed)
            val body = httpGetWithRedirects(resolvedUrl)
            if (body.isBlank()) {
                return SyncResult(false, message = "Nguồn online trả về dữ liệu trống.")
            }

            val parsedItems = if (body.trimStart().startsWith("[") || body.trimStart().startsWith("{")) {
                parseCustomJsonDeck(body)
            } else {
                parseCsvDeck(body)
            }

            if (parsedItems.isEmpty()) {
                return SyncResult(
                    false,
                    message = "Không đọc được từ nào. Kiểm tra quyền chia sẻ công khai và tên cột (en, ipa, zh, pinyin, vi)."
                )
            }

            val (added, updated, total) = repo.mergeOnlineVocab(parsedItems)
            repo.onlineSourceUrl = trimmed
            repo.lastSyncTimeMillis = System.currentTimeMillis()
            repo.lastSyncSummary = "Đồng bộ link: +$added mới, cập nhật $updated (Tổng $total)"

            SyncResult(
                success = true,
                addedCount = added,
                updatedCount = updated,
                totalCount = total,
                message = "Đồng bộ thành công! +$added từ mới, cập nhật $updated từ (Tổng kho: $total từ)."
            )
        } catch (e: Exception) {
            SyncResult(false, message = "Lỗi đồng bộ: ${e.localizedMessage ?: "Không thể kết nối mạng"}")
        }
    }

    fun normalizeSourceUrl(url: String): String {
        val sheetRegex = Regex("https://docs\.google\.com/spreadsheets/d/([a-zA-Z0-9-_]+)")
        val match = sheetRegex.find(url)
        if (match != null && !url.contains("output=csv") && !url.contains("format=csv")) {
            val sheetId = match.groupValues[1]
            val gidMatch = Regex("[#&?]gid=(\d+)").find(url)
            val gidParam = if (gidMatch != null) "&gid=${gidMatch.groupValues[1]}" else ""
            return "https://docs.google.com/spreadsheets/d/$sheetId/export?format=csv$gidParam"
        }
        if (url.startsWith("https://github.com/") && url.contains("/blob/")) {
            return url
                .replace("https://github.com/", "https://raw.githubusercontent.com/")
                .replace("/blob/", "/")
        }
        return url
    }

    private fun httpGetWithRedirects(startUrl: String, maxRedirects: Int = 5): String {
        var currentUrl = startUrl
        repeat(maxRedirects) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 20000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "LockVocabENZH/3.0 (Android)")
                setRequestProperty("Accept", "application/json, text/csv, text/plain, */*")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Chuyển hướng không hợp lệ (HTTP $code)")
                }
                currentUrl = location
                return@repeat
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("Máy chủ báo lỗi HTTP $code")
            }
            val text = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            conn.disconnect()
            return text.removePrefix("﻿")
        }
        throw IllegalStateException("Quá nhiều lần chuyển hướng HTTP.")
    }

    private fun parseCustomJsonDeck(jsonText: String): List<VocabItem> {
        val root = JsonParser.parseString(jsonText)
        val arrayElement = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject && root.asJsonObject.has("items") -> root.asJsonObject.getAsJsonArray("items")
            root.isJsonObject && root.asJsonObject.has("vocab") -> root.asJsonObject.getAsJsonArray("vocab")
            else -> return emptyList()
        }
        val type = object : TypeToken<List<VocabItem>>() {}.type
        val rawList: List<VocabItem> = gson.fromJson(arrayElement, type) ?: emptyList()
        return rawList.filter { it.en.isNotBlank() && it.zh.isNotBlank() }.map {
            it.copy(
                pinyin = it.pinyin.ifBlank { PinyinConverter.toPinyin(it.zh) },
                pack = it.pack.ifBlank { "Link Online" }
            )
        }
    }

    private fun parseCsvDeck(csvText: String): List<VocabItem> {
        val rows = parseRfc4180Csv(csvText)
        if (rows.isEmpty()) return emptyList()

        val firstRowLower = rows.first().map { it.trim().lowercase() }
        val hasHeader = firstRowLower.any { it in setOf("en", "english", "zh", "chinese", "vi", "vietnamese") }

        val colMap = mutableMapOf<String, Int>()
        if (hasHeader) {
            firstRowLower.forEachIndexed { idx, name ->
                when (name) {
                    "en", "english", "tieng anh", "word" -> colMap["en"] = idx
                    "ipa", "phonetic", "pronunciation" -> colMap["ipa"] = idx
                    "zh", "chinese", "hanzi", "tieng trung", "cn" -> colMap["zh"] = idx
                    "pinyin", "py" -> colMap["pinyin"] = idx
                    "vi", "vietnamese", "meaning", "nghia" -> colMap["vi"] = idx
                    "exampleen", "example_en", "ex_en" -> colMap["exampleEn"] = idx
                    "examplezh", "example_zh", "ex_zh" -> colMap["exampleZh"] = idx
                }
            }
        }

        val dataRows = if (hasHeader) rows.drop(1) else rows
        val items = mutableListOf<VocabItem>()

        dataRows.forEachIndexed { i, cols ->
            fun col(key: String, fallbackIdx: Int): String {
                val idx = colMap[key] ?: fallbackIdx
                return cols.getOrNull(idx)?.trim() ?: ""
            }
            val en = col("en", 0)
            val ipa = col("ipa", 1)
            val zh = col("zh", 2)
            val pinyin = col("pinyin", 3).ifBlank { PinyinConverter.toPinyin(zh) }
            val vi = col("vi", 4)
            val exEn = col("exampleEn", 5)
            val exZh = col("exampleZh", 6)

            if (en.isNotBlank() && zh.isNotBlank()) {
                items.add(
                    VocabItem(
                        id = i + 1,
                        en = en,
                        ipa = ipa,
                        zh = zh,
                        pinyin = pinyin,
                        vi = vi,
                        exampleEn = exEn,
                        exampleZh = exZh,
                        pack = "Google Sheets"
                    )
                )
            }
        }
        return items
    }

    private fun parseRfc4180Csv(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0

        while (i < input.length) {
            val c = input[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < input.length && input[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                    }
                    '' -> {
                        if (i + 1 < input.length && input[i + 1] == '
') i++
                        currentRow.add(field.toString())
                        field.setLength(0)
                        if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '
' -> {
                        currentRow.add(field.toString())
                        field.setLength(0)
                        if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
        }
        return rows
    }

    fun autoLookupEnglishWordAsync(word: String, onResult: (AutoLookupResult) -> Unit) {
        executor.execute {
            val clean = word.trim()
            if (clean.isBlank()) {
                onResult(AutoLookupResult(error = "Hãy nhập từ tiếng Anh trước khi tra."))
                return@execute
            }
            try {
                val (ipa, exEn) = fetchDictionaryIpaAndExample(clean)
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val zh = fetchMyMemoryTranslation(encoded, "en|zh-CN")
                val pinyin = if (zh.isNotBlank()) PinyinConverter.toPinyin(zh) else ""
                val vi = fetchMyMemoryTranslation(encoded, "en|vi")

                onResult(AutoLookupResult(ipa = ipa, zh = zh, pinyin = pinyin, vi = vi, exampleEn = exEn))
            } catch (e: Exception) {
                onResult(AutoLookupResult(error = "Không tra được online: ${e.localizedMessage}"))
            }
        }
    }

    private fun fetchDictionaryIpaAndExample(word: String): Pair<String, String> {
        return try {
            val encoded = URLEncoder.encode(word.lowercase(), "UTF-8")
            val dictJson = httpGetWithRedirects("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded")
            val arr = JsonParser.parseString(dictJson).asJsonArray
            if (arr.size() == 0) return "" to ""

            val entry = arr[0].asJsonObject
            var ipa = entry.optStr("phonetic")
            if (ipa.isBlank() && entry.has("phonetics")) {
                for (p in entry.getAsJsonArray("phonetics")) {
                    val txt = p.asJsonObject.optStr("text")
                    if (txt.isNotBlank()) {
                        ipa = txt
                        break
                    }
                }
            }
            var exEn = ""
            if (entry.has("meanings")) {
                outer@ for (m in entry.getAsJsonArray("meanings")) {
                    val defs = m.asJsonObject.getAsJsonArray("definitions") ?: continue
                    for (d in defs) {
                        val ex = d.asJsonObject.optStr("example")
                        if (ex.isNotBlank()) {
                            exEn = ex
                            break@outer
                        }
                    }
                }
            }
            ipa to exEn
        } catch (_: Exception) {
            "" to ""
        }
    }

    private fun fetchMyMemoryTranslation(encodedText: String, langPair: String): String {
        return try {
            val json = httpGetWithRedirects(
                "https://api.mymemory.translated.net/get?q=$encodedText&langpair=$langPair"
            )
            val root = JsonParser.parseString(json).asJsonObject
            val translated = root.getAsJsonObject("responseData")?.optStr("translatedText") ?: ""
            // Guard against rate-limit warning messages returned as translation text
            if (translated.uppercase().contains("MYMEMORY WARNING")) "" else translated
        } catch (_: Exception) {
            ""
        }
    }

    private fun JsonObject.optStr(key: String): String {
        val el: JsonElement = this.get(key) ?: return ""
        return if (el.isJsonPrimitive) el.asString.trim() else ""
    }
}
