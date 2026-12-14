package com.lockvocab.enzh.data

import com.lockvocab.enzh.model.OpenPackFormat
import com.lockvocab.enzh.model.OpenVocabPack

object OpenPackCatalog {

    private const val HSK_BASE =
        "https://raw.githubusercontent.com/drkameleon/complete-hsk-vocabulary/main/wordlists/exclusive"

    private const val OXFORD_URL =
        "https://raw.githubusercontent.com/dnizfor/vocabulary-flashcard-dataset/main/data/data.json"

    val packs: List<OpenVocabPack> = listOf(
        OpenVocabPack(
            id = "hsk2_1",
            title = "HSK 2.0 – Cấp 1 (150 từ)",
            subtitle = "Tiếng Trung cơ bản nhập môn + Pinyin + Nghĩa Anh (tự dịch Việt)",
            url = "$HSK_BASE/old/1.json",
            format = OpenPackFormat.HSK_DRKAMELEON
        ),
        OpenVocabPack(
            id = "hsk2_2",
            title = "HSK 2.0 – Cấp 2 (150 từ)",
            subtitle = "Tiếng Trung sơ cấp giao tiếp + Pinyin + Nghĩa Anh",
            url = "$HSK_BASE/old/2.json",
            format = OpenPackFormat.HSK_DRKAMELEON
        ),
        OpenVocabPack(
            id = "hsk3_1",
            title = "HSK 3.0 – Cấp 1 (~500 từ)",
            subtitle = "Chuẩn HSK mới cấp 1 (Hán tự, Pinyin có dấu, Tiếng Anh)",
            url = "$HSK_BASE/new/1.json",
            format = OpenPackFormat.HSK_DRKAMELEON
        ),
        OpenVocabPack(
            id = "hsk3_2",
            title = "HSK 3.0 – Cấp 2 (~770 từ)",
            subtitle = "Chuẩn HSK mới cấp 2 (mở rộng đời sống & công việc)",
            url = "$HSK_BASE/new/2.json",
            format = OpenPackFormat.HSK_DRKAMELEON
        ),
        OpenVocabPack(
            id = "hsk3_3",
            title = "HSK 3.0 – Cấp 3 (~970 từ)",
            subtitle = "Chuẩn HSK mới cấp 3 (trung cấp)",
            url = "$HSK_BASE/new/3.json",
            format = OpenPackFormat.HSK_DRKAMELEON
        ),
        OpenVocabPack(
            id = "ox_a1a2",
            title = "Oxford 3000 – A1 & A2",
            subtitle = "Tiếng Anh nền tảng + sẵn Hán tự + Nghĩa Việt + Pinyin offline",
            url = OXFORD_URL,
            format = OpenPackFormat.OXFORD_DNIZFOR,
            levelFilter = setOf("A1", "A2")
        ),
        OpenVocabPack(
            id = "ox_b1",
            title = "Oxford 3000 – Trình độ B1",
            subtitle = "Tiếng Anh trung cấp B1 + sẵn Hán tự + Nghĩa Việt + Pinyin offline",
            url = OXFORD_URL,
            format = OpenPackFormat.OXFORD_DNIZFOR,
            levelFilter = setOf("B1")
        ),
        OpenVocabPack(
            id = "ox_b2",
            title = "Oxford 3000/5000 – Trình độ B2",
            subtitle = "Tiếng Anh B2 nâng cao + sẵn Hán tự + Nghĩa Việt + Pinyin offline",
            url = OXFORD_URL,
            format = OpenPackFormat.OXFORD_DNIZFOR,
            levelFilter = setOf("B2")
        )
    )
}
