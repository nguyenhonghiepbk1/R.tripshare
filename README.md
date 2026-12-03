# TripFinance (R.Trip share)

Ứng dụng quản lý tài chính nhóm dành cho đoàn công tác, du lịch và sự kiện gia đình. Thiết kế theo kiến trúc **Local-First**, bảo vệ dữ liệu cục bộ với mã hóa **SQLCipher (AES-256)** và vận hành **100% ngoại tuyến (Zero-Internet)**.

- **Mã gói ứng dụng (Application ID):** `com.hiepnguyen.tripfinance.oddnis`
- **Phiên bản (Version):** `28.0` (VersionCode: `28`)
- **Quyền mạng:** Không yêu cầu quyền `android.permission.INTERNET`.

---

## 📚 Chỉ Mục Bộ Tài Liệu Dự Án

- **[Chỉ mục tài liệu tổng thể (`docs/INDEX.md`)](docs/INDEX.md)** — Bản đồ toàn bộ tài liệu và cấu trúc mã nguồn.
- **[Hướng dẫn Tạo, Cài đặt & Biên dịch (`docs/BUILD_AND_SETUP_GUIDE.md`)](docs/BUILD_AND_SETUP_GUIDE.md)** — Môi trường, cấu hình Gradle/KSP, lệnh build Debug/Release/AAB và chạy test.
- **[Hướng dẫn Kiến trúc & Bảo trì (`docs/ARCHITECTURE_AND_MAINTENANCE_GUIDE.md`)](docs/ARCHITECTURE_AND_MAINTENANCE_GUIDE.md)** — MVVM, Room v8 + SQLCipher, trigger khóa sổ, tiền tệ/thuật toán chia tiền, báo cáo & sao lưu.
- **[Hướng dẫn Cập nhật & Phát hành (`docs/UPDATE_AND_RELEASE_GUIDE.md`)](docs/UPDATE_AND_RELEASE_GUIDE.md)** — Quy trình thêm tiền tệ, nâng cấp Room Migration an toàn, cập nhật song ngữ và phát hành Google Play.
- **Tài liệu bảo mật & phát hành:** [`SECURITY.md`](SECURITY.md) · [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md) · [`STORE_LISTING.md`](STORE_LISTING.md) · [`distribution/`](distribution/)

---

## 🌟 Chức Năng Cốt Lõi

1. **Ghi Nhận Thu - Chi & Quản Lý Quỹ Đoàn:**
   - Ghi nhận chi tiết từng khoản chi tiêu: thời gian, danh mục, người thanh toán, số tiền và ghi chú.
   - Hỗ trợ đa tiền tệ đầy đủ **11 loại tiền** (`VND`, `USD`, `EUR`, `JPY`, `KRW`, `SGD`, `THB`, `CNY`, `GBP`, `AUD`, `IDR - Rupiah Indonesia`) với tỷ giá quy đổi mặc định chỉ mang tính tham khảo (người dùng nên tự cập nhật theo thực tế chuyến đi).
   - Chuẩn hóa làm tròn & định dạng số theo kiểu Pháp (chỉ dùng dấu phẩy `,` cho phần thập phân, khoảng trắng cho hàng nghìn): `VND`, `THB`, `JPY`, `CNY`, `KRW`, `IDR` làm tròn đến đơn vị đồng (0 chữ số thập phân); các đồng tiền khác (`USD`, `EUR`, `SGD`, `GBP`, `AUD`...) làm tròn đến 2 chữ số sau dấu phẩy.
   - Quản lý quỹ chung (Group Fund): theo dõi các đợt nộp quỹ, chi tiêu trực tiếp từ quỹ hoặc thành viên chi hộ; danh sách chọn thành viên nộp quỹ hiển thị đầy đủ họ tên và tự động xuống dòng, hỗ trợ mượt mà các đoàn đông người.

2. **Phân Bổ Chi Phí Linh Hoạt & Chính Xác:**
   - Chia đều cho tất cả thành viên hoặc chia theo nhóm thành viên thực tế tham gia khoản chi, đảm bảo sai lệch giữa các thành viên không vượt quá **1 đơn vị** (với tiền tệ tròn đồng) hoặc **0,01 đơn vị** (với tiền tệ 2 chữ số thập phân).
   - Chia theo số tiền cố định hoặc theo tỷ lệ phần trăm tùy chỉnh (phân bổ phần dư bằng phương pháp Hamilton Largest-Remainder).

3. **Đối Soát Công Nợ & Gợi Ý Chuyển Khoản:**
   - Tự động tính toán số dư ròng của từng cá nhân: tổng tiền đã chi hộ + tiền đã nộp quỹ - chi phí phải chịu.
   - Thuật toán bù trừ công nợ tối ưu (Min-transfers Debt Netting) đưa ra **gợi ý chuyển khoản** giữa các thành viên với số lượt chuyển ít nhất.
   - Hỗ trợ checkbox **"Đã chuyển"** sau khi đoàn đã khóa sổ, gắn chặt với cả mã giao dịch và **số tiền gợi ý thực tế (`completedAmount`)**; tự động phát hiện và hiển thị trạng thái chưa chuyển nếu số tiền gợi ý thay đổi sau khi mở khóa chỉnh sửa.
   - **Lưu ý quan trọng về phạm vi:**
     - Ứng dụng **KHÔNG** lưu, không nhập và không xuất số tài khoản ngân hàng của thành viên.
     - Ứng dụng **KHÔNG** tạo mã QR chuyển khoản.
     - Ứng dụng **KHÔNG** thực hiện hay xử lý bất kỳ giao dịch tiền tệ/thanh toán nào. Mọi giao dịch chuyển khoản do các thành viên tự thực hiện ngoài ứng dụng qua các kênh ngân hàng cá nhân.

4. **Xuất Báo Cáo Tài Chính & Sao Lưu Dữ Liệu:**
   - Xuất báo cáo bảng tính Microsoft Excel (`.xlsx`) đa sheet chuẩn OpenXML (Tổng quan, Chi tiêu, Theo thành viên, Quỹ chung, Gợi ý chuyển khoản) hỗ trợ chính xác số thập phân ngoại tệ và tích hợp cơ chế phòng chống tiêm công thức (Formula Injection Protection).
   - Xuất báo cáo tài liệu PDF khổ A4 trình bày trang trọng, tự động giãn cột & xuống dòng chống tràn khung, lặp tiêu đề khi phân trang và hiển thị cả số tiền quy đổi lẫn số tiền gốc bằng loại tiền đã chi (kèm tỷ giá).
   - Xuất tệp văn bản tóm tắt nhanh để sao chép qua ứng dụng nhắn tin.
   - Sao lưu và khôi phục dữ liệu định dạng JSON (schema `v8`, tương thích ngược với các bản sao lưu cũ), hỗ trợ tùy chọn mã hóa mật khẩu bằng thuật toán AES-GCM kết hợp hàm dẫn xuất khóa PBKDF2 (600 000 vòng lặp) theo khuyến nghị bảo mật.

5. **Phân Tích Chi Tiêu Cục Bộ (`LocalSpendingAdvisor`):**
   - Phân tích cơ cấu danh mục chi tiêu và trạng thái quỹ đoàn bằng thuật toán nội bộ chạy 100% trên thiết bị, không cần mạng internet.

6. **Song Ngữ Việt - Anh & Giao Diện Thích Ứng:**
   - Chuyển đổi trực tiếp giữa **Tiếng Việt** và **Tiếng Anh** trên toàn bộ màn hình chức năng, hộp thoại (tạo đoàn, sao lưu, xuất báo cáo) và cẩm nang hướng dẫn sử dụng.
   - Thanh tiêu đề và thanh điều hướng dưới cùng tự động điều chỉnh kích thước một dòng, tránh gãy dòng trên nhiều kích cỡ màn hình và tỷ lệ phóng chữ hệ thống.

---

## 🏗️ Kiến Trúc Công Nghệ

| Thành phần | Công nghệ sử dụng |
| :--- | :--- |
| **Hệ điều hành mục tiêu** | Android 7.0 (API 24) ➔ Android 16 (API 36) |
| **Giao diện (UI)** | Jetpack Compose + Material Design 3 (M3) |
| **Ngôn ngữ** | Kotlin 2.2+ (Coroutines, StateFlow) |
| **Cơ sở dữ liệu** | Room SQLite (Schema v8, di trú không mất dữ liệu) + SQLCipher AES-256 (`net.zetetic:sqlcipher-android:4.6.1`) |
| **Bảo mật khóa** | Android KeyStore (`AES/GCM/NoPadding`) |
| **Kiến trúc** | MVVM + Clean Architecture |
| **Mạng** | **Không sử dụng mạng (Zero-Internet)** |
| **Ngôn ngữ giao diện** | Song ngữ Tiếng Việt / Tiếng Anh đầy đủ trên toàn bộ ứng dụng, cẩm nang và báo cáo xuất |

---

## 🚀 Hướng Dẫn Biên Dịch (Build & Run)

Dự án đi kèm sẵn **Gradle Wrapper** (`gradlew`, `gradlew.bat`, `gradle/wrapper/`):

### 1. Biên dịch bản Debug (APK)
```bash
./gradlew :app:assembleDebug
```
Tệp APK debug được tạo tại:
`app/build/outputs/apk/debug/app-debug.apk`

### 2. Chạy toàn bộ Unit Tests & Robolectric Tests
```bash
./gradlew :app:testDebugUnitTest
```

### 3. Biên dịch bản Release (APK)
```bash
./gradlew :app:assembleRelease
```
Tệp APK release được tạo tại:
`app/build/outputs/apk/release/app-release.apk`

### 4. Biên dịch Android App Bundle (AAB) cho Google Play Store
```bash
./gradlew :app:bundleRelease
```
Tệp AAB phát hành được tạo tại:
`app/build/outputs/bundle/release/app-release.aab`

---

## 📄 Bản Quyền & Giấy Phép
Phát triển bởi Nguyễn Hồng Hiệp. Bản quyền thuộc về tác giả.
