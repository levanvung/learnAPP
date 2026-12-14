package com.lockvocab.enzh.model

data class VocabItem(
    val id: Int,
    val en: String,
    val ipa: String,
    val zh: String,
    val pinyin: String,
    val vi: String,
    val exampleEn: String = "",
    val exampleZh: String = "",
    val pack: String = "Gói mặc định",
    var firstShownDate: String? = null,
    var reviewCount: Int = 0,
    var lastReviewedDate: String? = null
)

enum class DisplayTag {
    TODAY_NEW,
    RANDOM_REVIEW
}

data class DailyVocabEntry(
    val item: VocabItem,
    val tag: DisplayTag
)

enum class OpenPackFormat {
    HSK_DRKAMELEON,
    OXFORD_DNIZFOR
}

data class OpenVocabPack(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val format: OpenPackFormat,
    val levelFilter: Set<String> = emptySet()
)

data class SyncResult(
    val success: Boolean,
    val addedCount: Int = 0,
    val updatedCount: Int = 0,
    val totalCount: Int = 0,
    val message: String = ""
)

data class AutoLookupResult(
    val ipa: String = "",
    val zh: String = "",
    val pinyin: String = "",
    val vi: String = "",
    val exampleEn: String = "",
    val error: String? = null
)
