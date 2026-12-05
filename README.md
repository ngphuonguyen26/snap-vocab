# SnapVocab 📚

**SnapVocab** là ứng dụng Android giúp học từ vựng tiếng Anh: chụp ảnh đồ vật để lấy từ và nghĩa, lưu vào các bộ từ vựng cá nhân, rồi ôn tập bằng flashcard và quiz.

Ứng dụng viết bằng Kotlin trên Android Studio, theo kiến trúc **MVVM** và nguyên tắc **offline-first**: dữ liệu luôn được ghi vào Room trên máy trước, có mạng thì mới đồng bộ lên Firebase. Vì vậy ứng dụng vẫn dùng được khi mất kết nối.

## ✨ Chức năng

### Đã hoàn thành

**Tài khoản**
- Đăng ký, đăng nhập bằng email và mật khẩu; quên mật khẩu qua email.
- Đăng nhập bằng Google.
- Chế độ **Khách**: dùng ngay không cần tài khoản, dữ liệu chỉ lưu trên máy. Khi đăng nhập có thể gộp dữ liệu Khách vào tài khoản.
- Dữ liệu tách riêng theo từng tài khoản; đăng xuất thì xóa dữ liệu tài khoản trên máy, giữ nguyên dữ liệu Khách.

**Bộ từ vựng và từ vựng**
- Tạo, xem, sửa, xóa bộ từ vựng (có chặn để trống tên và trùng tên).
- Thêm, xem, sửa, xóa từ vựng trong từng bộ (kiểm tra thiếu bộ thẻ, thiếu nghĩa, ký tự không hợp lệ, từ trùng).
- Tìm kiếm từ theo tiếng Anh hoặc tiếng Việt, không phân biệt hoa thường.
- Gộp các thẻ trùng ở nhiều bộ.
- Tự kiểm tra nghĩa và phiên âm khi có mạng; từ thêm lúc offline được đánh dấu cần kiểm tra.

**Scan và phân loại**
- Chụp hoặc chọn ảnh đồ vật để nhận diện từ tiếng Anh kèm nghĩa (Gemini khi có mạng, ML Kit khi offline).
- Tự phân loại từ vào album và gợi ý bộ thẻ phù hợp.

**Học và ôn tập**
- Flashcard, đánh dấu “Đã thuộc”.
- Quiz tùy chọn: 1 đến 50 câu, giới hạn 5 đến 30 giây mỗi câu.
- Phát âm bằng Text-to-Speech; hiệu ứng và âm thanh theo kết quả.
- Nhắc học hằng ngày bằng thông báo (không nhắc nếu hôm nay đã ôn).
- Giao diện Sáng, Tối hoặc theo hệ thống.

**Đồng bộ**
- Mọi thay đổi khi đã đăng nhập được xếp vào hàng đợi và đồng bộ lên Firestore khi có mạng, đúng thứ tự.
- Xóa mềm để việc xóa cũng được đồng bộ sang máy khác.

### Đang hoàn thiện
- Theo dõi tiến độ học tập chi tiết.
- Đồng bộ ảnh của từ sang máy khác (cần gói Blaze của Firebase).
- Gộp thay đổi theo từng trường khi hai máy cùng sửa một từ.
- Bổ sung test case giao diện và chạy trên máy thật.

## 🛠 Công nghệ sử dụng

| Nhóm | Công nghệ | Mục đích |
|---|---|---|
| Ngôn ngữ, giao diện | Kotlin, XML, ViewBinding, Material 3 | Ngôn ngữ lập trình và giao diện (có chế độ tối) |
| Kiến trúc | MVVM, ViewModel, Repository | Tách giao diện, trạng thái và dữ liệu |
| Bất đồng bộ | Kotlin Coroutines, Flow, StateFlow | Xử lý nền, giao diện tự cập nhật khi dữ liệu đổi |
| Lưu trữ cục bộ | Room (SQLite), SharedPreferences | Dữ liệu từ vựng và cài đặt nhỏ |
| Chạy nền | WorkManager | Đồng bộ khi có mạng, nhắc học hằng ngày |
| Tài khoản, đám mây | Firebase Authentication, Cloud Firestore | Đăng nhập (email, Google) và đồng bộ dữ liệu |
| AI và API | Gemini, ML Kit, Free Dictionary | Nhận diện ảnh, dịch offline, phiên âm và ví dụ |
| Phần cứng | CameraX, Text-to-Speech, SoundPool | Chụp ảnh, phát âm, âm thanh hiệu ứng |
| Giao diện danh sách | RecyclerView | Hiển thị danh sách |

## 🏗 Kiến trúc

```text
View (Activity / Fragment)
   │  quan sát StateFlow
   ▼
ViewModel ── kiểm tra dữ liệu nhập, giữ trạng thái
   │  gọi bằng coroutine
   ▼
Repository ── cổng duy nhất tới dữ liệu
   │
   ├── Room (dữ liệu chính) + pending_ops (hàng đợi đồng bộ)
   └── SyncWorker ⇄ Firestore   ·   Firebase Auth   ·   API
```

- Dữ liệu đi xuống bằng lời gọi hàm, đi ngược lên bằng Flow nên danh sách tự cập nhật khi dữ liệu thay đổi.
- Khi ghi dữ liệu, Room và `pending_ops` được ghi cùng một transaction.

## 🗄 Mô hình dữ liệu (Room)

```mermaid
erDiagram
    profiles ||--o{ decks : "sở hữu"
    decks ||--o{ words : "chứa"
    decks ||--o{ quiz_results : "có kết quả"
    profiles ||--o{ pending_ops : "phát sinh"
```

| Bảng | Chức năng |
|---|---|
| `profiles` | Thông tin tài khoản (uid, tên, email, cách đăng nhập, mốc đồng bộ gần nhất) |
| `decks` | Bộ từ vựng |
| `words` | Từ vựng: từ tiếng Anh, nghĩa, phiên âm, ví dụ, ảnh, cờ `needsCheck` |
| `quiz_results` | Kết quả mỗi lần làm quiz |
| `pending_ops` | Hàng đợi thay đổi chưa gửi lên Firestore |

Các quy ước chung:
- Mọi bảng có `ownerId`, mỗi tài khoản có dữ liệu riêng; chế độ Khách dùng `ownerId = "guest"`.
- `uuid` là id của document trên Firestore; `updatedAt` và `isDeleted` phục vụ đồng bộ và xóa mềm.
- Khi hai máy cùng sửa một từ, bản có `updatedAt` mới hơn được giữ lại.

## 📁 Cấu trúc thư mục

```text
com.finalexam.snapvocab
│
├── data
│   ├── local
│   │   ├── entity        # Entity của Room
│   │   └── dao           # DAO truy vấn dữ liệu
│   └── repository        # Cổng truy cập dữ liệu
│
├── ui
│   ├── auth              # Splash, đăng nhập, đăng ký
│   ├── camera            # Scan ảnh
│   ├── deck              # Bộ từ vựng
│   ├── home              # Màn hình chính
│   ├── profile           # Hồ sơ, cài đặt
│   ├── progress          # Tiến độ học tập
│   ├── quiz              # Flashcard, quiz
│   └── wordbook          # Sổ từ
│
├── viewmodel             # ViewModel của từng nhóm màn hình
│
├── utils                 # Hàm và lớp tiện ích
│
└── MainActivity.kt
```

## 🚀 Cài đặt và chạy ứng dụng

1. Cài đặt Android Studio.
2. Clone repository:

```bash
git clone https://github.com/USERNAME/SnapVocab.git
```

3. Mở project bằng Android Studio, chờ Gradle Sync hoàn tất.
4. Cấu hình Firebase (cần cho đăng nhập và đồng bộ):
   - Tạo project trên [Firebase Console](https://console.firebase.google.com/), thêm ứng dụng Android với Application ID `com.finalexam.snapvocab`.
   - Thêm **SHA-1** của khóa debug (chạy `./gradlew signingReport`).
   - Bật đăng nhập **Email/Mật khẩu** và **Google** trong Authentication.
   - Tạo **Cloud Firestore** và đặt quy tắc để mỗi người dùng chỉ đọc, ghi dữ liệu của mình.
   - Tải `google-services.json` và đặt vào thư mục `app/`.
5. Khai báo khóa **GEMINI_API_KEY** để dùng tính năng nhận diện ảnh bằng Gemini (không có khóa thì Scan chỉ dùng được ML Kit offline).
6. Kết nối thiết bị Android hoặc mở Emulator, nhấn **Run**.

> Thay `USERNAME` bằng tên tài khoản GitHub của bạn. Không đưa `google-services.json` và khóa API lên repository công khai.

Chế độ **Khách** không cần Firebase, nên có thể chạy thử các chức năng quản lý từ vựng ngay cả khi chưa cấu hình.


## 📱 Thông tin dự án

- **Tên dự án:** SnapVocab
- **Nền tảng:** Android
- **Ngôn ngữ:** Kotlin
- **Giao diện:** XML (ViewBinding, Material 3)
- **Kiến trúc:** MVVM, offline-first
- **Cơ sở dữ liệu:** Room Database (SQLite) và Cloud Firestore
- **Application ID:** `com.finalexam.snapvocab`
- **Môn học:** Lập trình di động
- **Nhóm thực hiện:** Lê Xuân Nam, Nguyễn Phương Uyên (24T_Nhat2)
- **Giảng viên hướng dẫn:** Lê Minh Trí

## 👨‍💻 Trạng thái phát triển

SnapVocab đang ở giai đoạn kiểm thử và hoàn thiện. Các chức năng quản lý tài khoản, bộ từ vựng, từ vựng, Scan, flashcard, quiz và đồng bộ đã được triển khai. 
---

*SnapVocab – Learn vocabulary, one word at a time.*
