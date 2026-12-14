# LockVocab Anh - Trung (v3.1 Fixed)

Đã sửa triệt để lỗi biên dịch `:app:compileDebugKotlin` (lỗi ký tự thoát `\n`, `\r`, `\\s+`, `\\d+`, `\\.` trong mã nguồn Kotlin).

## Build APK trên GitHub Actions
1. Giải nén file ZIP và thay thế toàn bộ mã nguồn trong repo GitHub của bạn (nhánh `main`).
2. Vào tab **Actions** -> chạy workflow **Build LockVocab APK (v3.1 Fixed)**.
3. Tải artifact **LockVocabENZH-v3.1-APK** lấy file `app-debug.apk` cài lên Vivo X300 Ultra.
