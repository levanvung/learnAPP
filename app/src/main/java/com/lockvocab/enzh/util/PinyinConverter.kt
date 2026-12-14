package com.lockvocab.enzh.util

import android.icu.text.Transliterator
import android.os.Build

object PinyinConverter {

    private var hanToLatin: Transliterator? = null

    /**
     * Converts Simplified/Traditional Chinese characters into tone-marked Pinyin
     * 100% offline using Android's built-in ICU Transliterator (API 29+).
     */
    fun toPinyin(hanzi: String): String {
        val clean = hanzi.trim()
        if (clean.isBlank()) return ""
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return ""

        return try {
            if (hanToLatin == null) {
                hanToLatin = Transliterator.getInstance("Han-Latin")
            }
            hanToLatin?.transliterate(clean)
                ?.replace(Regex("\s+"), " ")
                ?.trim()
                ?: ""
        } catch (_: Exception) {
            ""
        }
    }
}
