package com.lockvocab.enzh.util

import android.icu.text.Transliterator
import android.os.Build

object PinyinConverter {

    private var hanToLatin: Transliterator? = null

    fun toPinyin(hanzi: String): String {
        val clean = hanzi.trim()
        if (clean.isBlank()) return ""
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return ""

        return try {
            if (hanToLatin == null) {
                hanToLatin = Transliterator.getInstance("Han-Latin")
            }
            hanToLatin?.transliterate(clean)
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                ?: ""
        } catch (_: Exception) {
            ""
        }
    }
}
