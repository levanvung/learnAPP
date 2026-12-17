# LockVocab 4 • Anh – Trung

Bản Android phát triển từ nhánh `master` tại commit [d6d7ce0](https://github.com/levanvung/learnAPP/commit/d6d7ce079f159f1f9d4bc9360956d63d440125fd). Yêu cầu Android 8.0 trở lên. Giao diện dùng font Inter nhúng sẵn, chữ Hán theo font của máy. Giấy phép Inter nằm trong `app/src/main/assets/licenses`.

## Dùng thử trên Vivo

1. Tắt công tắc học màn hình khóa trong bản cũ để tránh hai lớp học chồng lên nhau. Giữ app cũ nếu còn dữ liệu cần dùng.
2. Cài APK có đuôi `preview`. Bản **LockVocab thử** có kho dữ liệu riêng. Bản thử không thể tự chuyển thành bản phát hành và không có quyền cài APK khác.
3. Vào **Hôm nay → Bắt đầu học** để xem thẻ. Chạm một từ trong danh sách để mở thẳng từ đó. Nhấn loa để nghe, chạm nút tốc độ để chuyển giữa tốc độ thường và chậm. Vuốt ngang để đổi từ. Phần ví dụ dài có thể cuộn dọc.
4. Vào **Cài đặt** trong app để mở trang quyền của Vivo. Cho phép hiển thị trên màn hình khóa và hiển thị trên ứng dụng khác nếu máy yêu cầu. Bật quyền chạy nền hoặc tự khởi động nếu Vivo chặn hiển thị sau khi tắt màn hình. Tên tùy chọn tùy phiên bản hệ điều hành.
5. Bật **Hôm nay → Học trên màn hình khóa** rồi tắt và bật màn hình để thử. Ở màn hình học mở từ trong app, vuốt lên chỉ quay lại bài học.

| Trên màn hình khóa thật | Kết quả mong đợi |
| --- | --- |
| Vuốt lên từ dòng “Vuốt lên để mở khóa” phía trên thanh điều hướng | Android xử lý mở khóa và chuyển tới Home sau khi thành công. Máy đã được xác thực có thể vào thẳng. Nếu cần xác thực, dùng phương thức Android hiển thị. Hủy xác thực thì máy vẫn khóa. |
| Kéo từ mép trên cùng | Android xử lý bảng thông báo theo thiết lập của máy. |
| Kéo đồng hồ xuống hoặc chạm chuông | Đóng lớp học để hiện thông báo trên màn hình khóa gốc. Thao tác này không tự bung toàn bộ bảng thông báo. Nếu cần, kéo tiếp từ mép trên. |
| Vuốt lên trong danh sách dài | Cuộn danh sách. Dùng vùng cố định dưới cùng để mở khóa. |

Nếu Vivo ẩn nội dung, hãy kiểm tra cài đặt thông báo trên màn hình khóa của máy và từng ứng dụng. LockVocab không xin quyền đọc thông báo của ứng dụng khác. Việc ẩn nội dung nhạy cảm do Android và từng ứng dụng quyết định.

## Phát hành tự động cho chủ repo

Bản phát hành cần một khóa ký cố định. Quy trình 3.1 dùng APK debug nên không thể giả định còn khóa ký cũ. Không xóa ứng dụng cũ để xử lý lỗi chữ ký khi chưa sao lưu dữ liệu. Bản cài riêng không tự chuyển dữ liệu giữa các ứng dụng.

### Cách nhanh trên Windows với gói ZIP

1. Giải nén toàn bộ gói. Máy cần Python 3.9+, Git, GitHub CLI (`gh`) và JDK 17 có `keytool` trong PATH. Dùng `gh auth login --hostname github.com --scopes workflow` để đăng nhập tài khoản có quyền với [levanvung/learnAPP](https://github.com/levanvung/learnAPP). Nếu đã đăng nhập nhưng thiếu quyền sửa workflow, dùng `gh auth refresh -h github.com -s workflow`. Chạy `gh auth setup-git` nếu dùng HTTPS.
2. Chạy `Bat-dau.cmd` ở thư mục ngoài cùng. Chương trình hỏi trước khi tạo và đẩy nhánh riêng `feature/lockvocab-glass`. Nó dùng bản vá `changes.patch` đã đóng gói. Nếu đã sửa thêm file trong thư mục mã nguồn, hãy dùng Git trực tiếp. Chương trình dừng nếu nhánh gốc đã đổi.
3. Nếu không còn khóa ký cũ, chọn tạo khóa mới để dùng gói riêng `com.lockvocab.enzh.glass`. Mật khẩu chỉ nhập trên máy. Chương trình lưu khóa tại `%USERPROFILE%\.lockvocab\lockvocab.p12` và gửi file khóa cùng mật khẩu qua GitHub CLI vào Actions Secrets của repo sau khi bạn xác nhận. Hãy sao lưu khóa và mật khẩu ở nơi an toàn. Không đưa khóa vào mã nguồn, không gửi qua chat. Nếu đã có cấu hình, chương trình giữ nguyên.
4. Kiểm tra [thay đổi của nhánh](https://github.com/levanvung/learnAPP/compare/master...feature/lockvocab-glass), tạo Pull Request và hợp nhất vào `master` khi sẵn sàng công bố APK. Chỉ người có quyền tin cậy mới nên được sửa nhánh mặc định và workflow phát hành.
5. Kiểm tra [GitHub Actions](https://github.com/levanvung/learnAPP/actions/workflows/build-apk.yml). Khi thành công, tải APK đầu tiên từ [GitHub Releases](https://github.com/levanvung/learnAPP/releases/latest). Tắt lớp học của bản thử và cài bản chính thức. Vào **Cài đặt → Cập nhật ứng dụng → Tự động cập nhật**, cấp quyền cài bản cập nhật nếu đồng ý. Cho phép thông báo để nhận yêu cầu xác nhận.

### Khi đã có khóa cũ hoặc cần cấu hình thủ công

Giữ nguyên mã gói và khóa của bản đang cài nếu muốn cập nhật tại chỗ. Dùng [Actions Secrets](https://github.com/levanvung/learnAPP/settings/secrets/actions) và [Actions Variables](https://github.com/levanvung/learnAPP/settings/variables/actions).

| Tên | Giá trị |
| --- | --- |
| Secret `LOCKVOCAB_KEYSTORE_B64` | File khóa JKS hoặc PKCS12 mã hóa Base64, một dòng |
| Secret `LOCKVOCAB_PASSWORD` | Mật khẩu kho khóa |
| Secret `LOCKVOCAB_ALIAS` | Tên khóa nếu khác `lockvocab` |
| Secret `LOCKVOCAB_KEY_PASSWORD` | Mật khẩu khóa riêng nếu khác mật khẩu kho |
| Variable `LOCKVOCAB_SEPARATE` | Đặt `true` nếu cài riêng với đuôi `.glass`. Để trống hoặc `false` để giữ `com.lockvocab.enzh` |

Trên PowerShell, dùng `[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\duong-dan\lockvocab.p12")) | gh secret set LOCKVOCAB_KEYSTORE_B64 -R levanvung/learnAPP` rồi nhập các bí mật khác trong trang Actions Secrets. Không đổi loại gói và khóa sau lần phát hành đầu.

Nếu đã có bản clone sạch, tạo nhánh bằng `git switch -c feature/lockvocab-glass`, sau đó chạy `git apply --3way --index ../changes.patch` với đúng đường dẫn bản vá. Kiểm tra xung đột, commit và đẩy nhánh. Nếu đã đưa mã lên nhánh mặc định trước khi tạo các bí mật, chạy lại workflow bằng **Run workflow**.

## Nguyên tắc cập nhật

- Khi có push lên nhánh mặc định `master` hoặc `main`, GitHub Actions kiểm thử và tạo bản thử. Khi đủ bí mật, job release ký APK và công bố GitHub Release trên repo công khai. Pull Request chỉ kiểm thử, không ký phát hành.
- Phiên bản tăng theo `100 + GITHUB_RUN_NUMBER`. Giữ tên file workflow để duy trì bộ đếm. Bản mới cần có mã phiên bản cao hơn bản đã cài.
- Sau khi bật tự động, JobScheduler kiểm tra khoảng 6 giờ/lần khi có mạng không tính phí theo phân loại của Android. Máy có thể trì hoãn khi tiết kiệm pin. Có thể nhấn **Kiểm tra phiên bản** và **Cài bản mới** để làm ngay.
- Trên Android 12 trở lên, nếu có quyền và hệ điều hành cho phép, app yêu cầu Android tự cập nhật. Nếu hệ thống cần xác nhận, app báo về bản mới. Android 8–11 yêu cầu cài thủ công. Khi cài, app kiểm tra nguồn tải, kích thước, SHA-256, mã gói, mã phiên bản và chứng chỉ ký. Không nhận APK từ URL tùy ý.
- Đồng bộ kho từ trong tab Kho từ là tính năng riêng. Kênh cập nhật ứng dụng dùng GitHub Releases dành cho bản ngoài cửa hàng.
- Sau lần cài đầu, thử đẩy một thay đổi nhỏ lên nhánh mặc định và đợi Actions hoàn thành. Mở màn hình cập nhật, xác minh phiên bản mới cao hơn, cài và kiểm tra mục tiêu học cùng kho từ có còn nguyên.

## Build và kiểm thử

Cần JDK 17, Gradle 8.7, SDK 35 và build-tools 34.0.0. Dùng Gradle đã cài trên máy. Repo gốc không có đầy đủ Gradle Wrapper.

```sh
gradle testDebugUnitTest testReleaseUnitTest assembleDebug
gradle assembleRelease -PbuildNumber=105 -PseparateInstall=true
```

Để ký bản release tại máy, đặt `LOCKVOCAB_KEYSTORE` là đường dẫn tuyệt đối đến file khóa. Cung cấp các biến môi trường mật khẩu và alias như bảng trên. Nếu thiếu khóa, Gradle chỉ tạo bản release chưa ký. Không chia sẻ APK ký tạm để làm kênh cập nhật lâu dài.

Tài liệu kỹ thuật [KeyguardManager](https://developer.android.com/reference/android/app/KeyguardManager#requestDismissKeyguard(android.app.Activity,%20android.app.KeyguardManager.KeyguardDismissCallback)), [PackageInstaller](https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams#setRequireUserAction(int)), [ký ứng dụng Android](https://developer.android.com/studio/publish/app-signing) và [GitHub Releases API](https://docs.github.com/en/rest/releases/releases).
