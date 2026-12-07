# SnapVocab 📚

**SnapVocab** là ứng dụng Android hỗ trợ người dùng quản lý và học từ vựng tiếng Anh thông qua các bộ từ vựng cá nhân.

Ứng dụng được phát triển bằng Kotlin trên Android Studio, sử dụng Room Database để lưu trữ dữ liệu cục bộ và áp dụng kiến trúc MVVM nhằm tổ chức mã nguồn rõ ràng, dễ bảo trì và mở rộng.

## ✨ Chức năng

### Đã hoàn thành
- **Quét camera bằng AI**: chụp hoặc chọn ảnh từ thư viện, ML Kit Image Labeling nhận diện vật thể (chạy trên máy, miễn phí), gợi ý từ tiếng Anh kèm độ tin cậy.
- **Dịch & tra từ tự động**: nghĩa tiếng Việt (ML Kit Translation offline, dự phòng bằng MyMemory API), phiên âm IPA và câu ví dụ (Free Dictionary API).
- **Phát âm** từ tiếng Anh bằng Text-To-Speech.
- **Bộ thẻ**: tạo / sửa / xóa, chọn biểu tượng, tìm kiếm, lọc Tất cả / Cần ôn / Đã thuộc, thống kê số từ.
- **Từ vựng**: thêm / sửa / xóa, chống trùng từ trong cùng bộ, kiểm tra dữ liệu đầu vào, lưu kèm ảnh đã chụp.
- **Flashcard**: lật thẻ, đánh dấu Đã thuộc / Chưa thuộc, tổng kết cuối lượt, ôn lại từ chưa thuộc.
- **Trang chủ**: tiến độ học, từ vừa khám phá, thanh điều hướng 5 tab theo Figma.
- Lưu trữ cục bộ bằng Room (có migration v1 → v2).

### Đang phát triển
- Đăng nhập / đăng ký, hồ sơ cá nhân.
- Quiz trắc nghiệm, thống kê tiến độ theo ngày.

## 🛠 Công nghệ sử dụng

| Công nghệ | Mục đích |
|---|---|
| Kotlin + XML (ViewBinding) | Ngôn ngữ và giao diện |
| Material 3 | Thành phần giao diện (card, chip, text field, bottom nav) |
| Room / SQLite | Lưu trữ cục bộ |
| MVVM (ViewModel + Repository) | Kiến trúc |
| Kotlin Coroutines & Flow | Xử lý bất đồng bộ, dữ liệu phản ứng |
| CameraX | Xem trước và chụp ảnh |
| ML Kit Image Labeling | AI nhận diện vật thể trên thiết bị |
| ML Kit Translation | Dịch Anh → Việt offline |
| Free Dictionary API | Phiên âm IPA, ví dụ (gọi API qua HttpURLConnection) |
| MyMemory Translation API | Dịch dự phòng khi chưa có model offline |
| TextToSpeech | Phát âm |

## 🏗 Cấu trúc thư mục

```text
com.finalexam.snapvocab
├── data
│   ├── local        (entity, dao, model, SnapVocabDatabase, DatabaseProvider)
│   ├── remote       (DictionaryApi, TranslateApi)
│   ├── repository   (DeckRepository, WordRepository)
│   └── ServiceLocator.kt
├── ui
│   ├── camera       (ScanActivity – quét ảnh)
│   ├── common       (Nav, Dialogs, BottomNavHelper)
│   ├── deck         (danh sách bộ thẻ)
│   ├── flashcard    (ôn tập)
│   ├── home         (trang chủ)
│   └── wordbook     (từ trong bộ thẻ, thêm/sửa từ)
├── utils            (ImageUtils, Speaker, FlowExt, TaskExt, SaveResult)
├── viewmodel        (Home, Deck, Word, WordEditor, Flashcard, Scan + AppViewModelFactory)
└── MainActivity.kt  (màn khởi động)
```

## 🚀 Cài đặt và chạy ứng dụng

1. Cài Android Studio bản mới (project dùng AGP 9.3, Gradle 9.5, compileSdk 37; Gradle tự tải JDK 17).
2. Clone repository:

```bash
git clone https://github.com/USERNAME/SnapVocab.git
```

3. Mở project bằng Android Studio.
4. Chờ Gradle Sync hoàn tất.
5. Kết nối thiết bị Android hoặc khởi chạy Emulator.
6. Nhấn **Run** để chạy ứng dụng.
7. Lần quét đầu tiên cần Internet để tải model dịch và gọi API từ điển. Trên máy ảo, camera sau hiển thị một phòng khách ảo để thử quét.

Thay `USERNAME` bằng tên tài khoản GitHub của bạn.

## 📱 Thông tin dự án

- **Tên dự án:** SnapVocab
- **Nền tảng:** Android
- **Ngôn ngữ:** Kotlin
- **Giao diện:** XML
- **Kiến trúc:** MVVM
- **Cơ sở dữ liệu:** Room Database
- **Application ID:** `com.finalexam.snapvocab`

## 👨‍💻 Trạng thái phát triển

SnapVocab hiện đang trong quá trình phát triển. Các chức năng quản lý bộ từ và từ vựng đã được triển khai. Những chức năng học tập và thống kê sẽ tiếp tục được hoàn thiện trong các giai đoạn tiếp theo.

---

*SnapVocab – Learn vocabulary, one word at a time.*
