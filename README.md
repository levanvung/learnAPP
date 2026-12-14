# LockVocab Anh - Trung (v3.0 – Kho Gói Từ Vựng Mở HSK & Oxford)

## Nâng cấp chính ở bản v3.0
1. **Menu tải trực tiếp 8 gói từ vựng mở chuẩn ngay trong app (không cần gõ tay):**
   - **HSK 2.0 Cấp 1 (150 từ)** & **Cấp 2 (150 từ)** từ `drkameleon/complete-hsk-vocabulary`.
   - **HSK 3.0 Cấp 1 (~500 từ)**, **Cấp 2 (~770 từ)**, **Cấp 3 (~970 từ)** từ `drkameleon/complete-hsk-vocabulary`.
   - **Oxford 3000/5000 (A1–A2, B1, B2)** từ `dnizfor/vocabulary-flashcard-dataset` (có sẵn Anh + Hán tự giản thể + Nghĩa Việt + Định nghĩa).
2. **Tự sinh Pinyin có dấu 100% offline (`PinyinConverter`):**
   - Sử dụng `android.icu.text.Transliterator("Han-Latin")` có sẵn trên Android 10+ (Vivo X300 Ultra chạy mượt không cần mạng) để tự chuyển mọi Hán tự từ gói Oxford hoặc từ tự thêm sang Pinyin chuẩn.
3. **Tự động bổ sung IPA & Nghĩa Việt cho bộ từ hôm nay (`Auto-Enrich`):**
   - Chỉ gọi Free Dictionary API (lấy IPA + câu ví dụ) và MyMemory API (dịch nghĩa Việt cho gói HSK) đúng cho ~5–9 từ xuất hiện trong ngày rồi lưu đệm vĩnh viễn trên máy, tránh bị giới hạn tốc độ API.
4. **Bộ lọc gói từ đang học:** Chuyển qua lại giữa `Tất cả kho từ`, `HSK 3.0 – Cấp 1`, `Oxford 3000 – Trình độ B1/B2`, hoặc kho Google Sheets cá nhân ngay trên màn hình chính.
