# LockVocab 4 • Anh – Trung

Bản Android phát triển từ nhánh `master` tại commit [d6d7ce0](https://github.com/levanvung/learnAPP/commit/d6d7ce079f159f1f9d4bc9360956d63d440125fd). Yêu cầu Android 8.0 trở lên. Giao diện dùng font Inter nhúng sẵn, chữ Hán theo font của máy. Giấy phép Inter nằm trong `app/src/main/assets/licenses`.

## Học khi bật màn hình trên Vivo

1. Tải APK từ [GitHub Releases](https://github.com/levanvung/learnAPP/releases/latest). Có thể cài đè lên bản chính thức 4.0.105–4.0.107 để giữ dữ liệu sau khi kiểm tra nguồn tải. Bản 3.x và bản **LockVocab thử** dùng kho dữ liệu riêng. Tắt công tắc học của bản cũ nếu còn cài.
2. Mở **Hôm nay → Học trên màn hình khóa**. Chọn LockVocab trong danh sách **Hiển thị trên ứng dụng khác** và cấp quyền. Trở lại app để kiểm tra trạng thái bên dưới công tắc. Trên Vivo, kiểm tra thêm quyền hiển thị khi khóa, mở cửa sổ từ nền và tự khởi động nếu có.
3. Bấm nút nguồn để khóa rồi bật sáng màn hình khi máy vẫn khóa. Ở chế độ thường, thẻ nổi nằm dưới vùng đồng hồ và chừa khoảng trống cho lối tắt của máy. Viền kính phản sáng theo thao tác chạm. Khi Android cho phép làm mờ cửa sổ, thẻ dùng nền mờ thật. Nếu máy tắt hiệu ứng, thẻ tăng độ đậm để dễ đọc. Màn hình học trong app dùng hình nền mẫu.
4. Nếu máy chặn thẻ nổi, bật **Cài đặt → Màn hình khóa → Chế độ tương thích Vivo**. Chế độ này có thể che đồng hồ và tiện ích gốc. App sẽ dùng đồng hồ Android theo ngôn ngữ, múi giờ và định dạng 12/24 giờ của máy. Vuốt xuống trên thẻ để xem màn hình khóa gốc. Nếu máy dừng dịch vụ khi tắt màn hình, kiểm tra **Cài đặt pin của máy**.

| Thao tác | Kết quả |
| --- | --- |
| Vuốt lên trên thẻ | Android xử lý mở khóa rồi chuyển tới màn hình chính. Máy đã xác thực có thể vào thẳng. Nếu Android yêu cầu, dùng vân tay, khuôn mặt hoặc mã khóa của máy. |
| Kéo từ góc trên bên trái | Mở thông báo trên Vivo khi hai bảng tách riêng. Góc phải mở bảng điều khiển. |
| Chạm ngoài thẻ nổi | Thẻ ẩn khi Android báo lần chạm ngoài. Hệ thống vẫn xử lý thao tác gốc. |
| Kéo thẻ xuống hoặc chạm chuông | Ẩn thẻ đến lần bật màn hình kế tiếp. Máy vẫn khóa. |
| Vuốt ngang | Đổi từ. Dùng nút loa để nghe từng từ và ví dụ. |
| Cuộn ví dụ dài hoặc danh sách | Cuộn nội dung. Để mở khóa, vuốt lên từ hàng điều khiển cố định cuối thẻ. |

Nếu bạn chỉ thấy các nút Wi-Fi, Bluetooth hay độ sáng, thử kéo từ **góc trên bên trái**. Trên máy hỗ trợ gộp hai bảng, vào **Cài đặt của máy → Quản lý hệ thống → Trung tâm điều khiển → Gộp**. Tên mục có thể thay đổi tùy bản OriginOS. LockVocab không tự đổi bố cục của hệ thống.

LockVocab không đọc thông báo của ứng dụng khác. Nội dung nhạy cảm tuân theo cài đặt của Android. Nếu máy tự mở khóa ngay bằng khuôn mặt trước khi bạn kịp nhìn thẻ, thử tùy chọn giữ màn hình khóa sau khi nhận diện trong cài đặt của máy nếu có.

## Phát âm

1. Trong **Cài đặt → Phát âm**, nhấn **Thử tiếng Anh** rồi **Thử tiếng Trung**. Hai nút này dùng câu ví dụ đóng gói sẵn. Nếu cả hai đều im lặng, kiểm tra âm lượng đa phương tiện và đầu ra tai nghe Bluetooth.
2. Bộ 30 từ gốc có 120 đoạn giọng tổng hợp ngoại tuyến, gồm từng từ và ví dụ bằng hai thứ tiếng. Đoạn phát khớp với nội dung và ngôn ngữ. Chạm loa mới sẽ dừng đoạn cũ.
3. Từ tự thêm hoặc nhập từ kho khác dùng bộ đọc Android khi thiếu âm thanh có sẵn. Vào **Giọng đọc của máy** để chọn bộ đọc có hỗ trợ tiếng Anh và tiếng Trung phổ thông. Cài dữ liệu ngoại tuyến nếu bộ đọc hỗ trợ. Ứng dụng đợi bộ đọc sẵn sàng rồi phát lần nhấn mới nhất.

Âm thanh tạo từ [MeloTTS](https://github.com/myshell-ai/MeloTTS) bằng [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx). Tệp mô hình không nằm trong APK. Mỗi tệp trong `assets/voice` có đuôi `.vpack` chứa các đoạn M4A độc lập, mã hóa AAC đơn kênh 24 kHz. Chỉ mục `index.json` lưu số tệp, vị trí byte đầu và số byte của từng đoạn. Gradle giữ các tệp này ở dạng không nén để Android đọc đúng đoạn qua MediaPlayer.

## Quyền và lưu ý khi cài APK

- LockVocab dùng quyền hiển thị trên ứng dụng khác để đặt thẻ nổi khi máy khóa. Chế độ này không cần quyền đọc tin nhắn, danh bạ, nội dung thông báo hay quyền trợ năng. App có thể lấy màu chủ đạo của nền khóa qua Android để điều chỉnh độ tương phản, không chụp màn hình.
- Dịch vụ học chạy nền có thông báo riêng và khởi động lại sau khi bật máy nếu bạn đã bật học. Từ 4.0.107, app bỏ quyền giữ máy thức và quyền xin miễn tối ưu pin trực tiếp.
- Tự động cập nhật qua GitHub là tùy chọn. App chỉ yêu cầu cài bản LockVocab có mã phiên bản cao hơn, cùng tên gói và cùng chứng chỉ ký. Có thể tắt tự động và không cấp quyền cài ứng dụng nếu chỉ muốn học.
- Khi bổ sung phiên âm hoặc nghĩa còn thiếu, từ cần tra có thể được gửi tới DictionaryAPI hoặc MyMemory. Tránh nhập thông tin cá nhân hay dữ liệu nội bộ vào từ vựng.
- Nếu trình quét cảnh báo, dừng cài và xem chi tiết trước khi quyết định. Giữ nguyên tính năng bảo vệ. Đối chiếu SHA-256 của tệp với trường `digest` trong [thông tin bản phát hành](https://api.github.com/repos/levanvung/learnAPP/releases/latest). Chữ ký và mã băm giúp kiểm tra nguồn gốc và tính toàn vẹn, không xác nhận ứng dụng an toàn tuyệt đối.

## Hai kênh cập nhật

- **GitHub** dùng bản `release` và bộ cập nhật trong `app/src/direct`. Cảnh báo cài từ ngoài cửa hàng vẫn có thể xuất hiện. Không tắt trình quét để cài ứng dụng.
- **Cửa hàng** dùng bản `store`. Lệnh `gradle bundleStore -PbuildNumber=108` tạo AAB chưa ký. Kênh này không chứa bộ tải APK của GitHub, hai quyền cài gói, trình nhận kết quả cài hay tác vụ cập nhật riêng. Cửa hàng sẽ quản lý việc cập nhật khi có bản được duyệt và người dùng bật cập nhật tự động.
- Quy trình GitHub hiện tại chỉ đăng APK. Để chuyển sang cửa hàng, chủ ứng dụng cần tài khoản nhà phát triển, kiểm tra yêu cầu phát hành, ký bản tải lên và gửi duyệt. Trước khi chuyển kênh, kiểm tra tính tương thích của chứng chỉ ký ứng dụng và chọn mã phiên bản cao hơn bản đang cài. Lệnh tạo AAB không đăng ứng dụng.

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
