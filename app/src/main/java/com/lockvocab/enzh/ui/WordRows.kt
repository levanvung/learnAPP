package com.lockvocab.enzh.ui

import android.view.LayoutInflater
import android.widget.LinearLayout
import com.lockvocab.enzh.R
import com.lockvocab.enzh.databinding.ItemLockVocabRowBinding
import com.lockvocab.enzh.model.DailyVocabEntry
import com.lockvocab.enzh.model.DisplayTag
import com.lockvocab.enzh.util.BilingualTtsHelper

internal fun LinearLayout.showWords(
    deck: List<DailyVocabEntry>,
    tts: BilingualTtsHelper,
    slow: () -> Boolean,
    select: (Int) -> Unit
) {
    removeAllViews()
    val inflater = LayoutInflater.from(context)
    deck.forEachIndexed { idx, entry ->
        val word = entry.item
        val fresh = entry.tag == DisplayTag.TODAY_NEW
        val row = ItemLockVocabRowBinding.inflate(inflater, this, false)
        row.tvRowBadge.text = if (fresh) "Mới" else "Ôn lại"
        row.tvRowBadge.setBackgroundResource(if (fresh) R.drawable.bg_tag_today else R.drawable.bg_tag_review)
        row.tvRowMain.text = listOf(word.en, word.zh).filter(String::isNotBlank).joinToString("  ·  ")
        val sounds = listOf(word.ipa, word.pinyin).filter(String::isNotBlank).joinToString("  ·  ")
        row.tvRowSub.text = listOf(sounds, word.vi).filter(String::isNotBlank).joinToString("\n")
        row.btnRowEn.setOnClickListener { tts.speakEnglish(word.en, slow()) }
        row.btnRowZh.setOnClickListener { tts.speakChinese(word.zh, slow()) }
        row.root.setOnClickListener { select(idx) }
        addView(row.root)
    }
}
