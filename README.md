# SnapVocab 📚

**SnapVocab** là ứng dụng Android hỗ trợ người dùng quản lý và học từ vựng tiếng Anh thông qua các bộ từ vựng cá nhân.

Ứng dụng được phát triển bằng Kotlin trên Android Studio, sử dụng Room Database để lưu trữ dữ liệu cục bộ và áp dụng kiến trúc MVVM nhằm tổ chức mã nguồn rõ ràng, dễ bảo trì và mở rộng.

## ✨ Chức năng

### Đã hoàn thành
- Tạo, xem, chỉnh sửa và xóa bộ từ vựng.
- Thêm, xem, chỉnh sửa và xóa từ vựng trong từng bộ.
- Lưu trữ dữ liệu cục bộ bằng Room Database.
- Dữ liệu vẫn được giữ lại sau khi đóng và mở lại ứng dụng.
- Tìm kiếm từ vựng theo tiếng Anh hoặc tiếng Việt.
- Phân loại từ vựng theo từng bộ.

### Đang phát triển
- Flashcard: học từ vựng bằng thẻ ghi nhớ.
- Quiz: kiểm tra và ôn tập từ vựng.
- Theo dõi tiến độ học tập.
- Hoàn thiện giao diện và trải nghiệm người dùng.

## 🛠 Công nghệ sử dụng

| Công nghệ | Mục đích |
|---|---|
| Kotlin | Ngôn ngữ lập trình |
| XML | Thiết kế giao diện |
| Android Studio | Môi trường phát triển |
| Room Database | Lưu trữ dữ liệu cục bộ |
| SQLite | Cơ sở dữ liệu nền tảng |
| ViewModel | Quản lý dữ liệu giao diện |
| Repository | Trung gian xử lý dữ liệu |
| MVVM | Kiến trúc ứng dụng |
| Kotlin Coroutines & Flow | Xử lý bất đồng bộ và luồng dữ liệu |
| RecyclerView | Hiển thị danh sách |

## 🏗 Cấu trúc thư mục

```text
com.finalexam.snapvocab
│
├── data
│   ├── local
│   │   ├── entity
│   │   └── dao
│   └── repository
│
├── ui
│   ├── auth
│   ├── camera
│   ├── deck
│   ├── home
│   ├── profile
│   ├── progress
│   ├── quiz
│   └── wordbook
│
├── viewmodel
│
├── utils
│
└── MainActivity.kt
```

## 🚀 Cài đặt và chạy ứng dụng

1. Cài đặt Android Studio.
2. Clone repository:

```bash
git clone https://github.com/USERNAME/SnapVocab.git
```

3. Mở project bằng Android Studio.
4. Chờ Gradle Sync hoàn tất.
5. Kết nối thiết bị Android hoặc khởi chạy Emulator.
6. Nhấn **Run** để chạy ứng dụng.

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
