# Hướng Dẫn Tạo, Cài Đặt Môi Trường & Biên Dịch Phần Mềm

Tài liệu này hướng dẫn chi tiết cách thiết lập môi trường phát triển, hiểu rõ các ràng buộc cấu hình cốt lõi, biên dịch APK/AAB và chạy kiểm thử cho ứng dụng **TripFinance**.

> Xem thêm: [Chỉ mục tài liệu](INDEX.md) | [Kiến trúc & Bảo trì](ARCHITECTURE_AND_MAINTENANCE_GUIDE.md) | [Cập nhật & Phát hành](UPDATE_AND_RELEASE_GUIDE.md)

---

## 1. Yêu Cầu Môi Trường & Chuỗi Công Cụ

| Thành phần | Phiên bản / Cấu hình chuẩn của dự án |
| :--- | :--- |
| **JDK** | Java 11 trở lên (`sourceCompatibility = JavaVersion.VERSION_11`, `targetCompatibility = JavaVersion.VERSION_11`) |
| **Android SDK** | `compileSdk = 36` (minorApiLevel 1), `targetSdk = 36`, `minSdk = 24` |
| **Android Gradle Plugin (AGP)** | `9.1.1` (khai báo trong `gradle/libs.versions.toml`) |
| **Kotlin & Compose** | Kotlin `2.2.10`, Compose BOM `2024.09.00` |
| **KSP & Room** | KSP `2.3.6`, Room `2.7.0` (`exportSchema = true` xuất ra `app/schemas`) |
| **Mã hóa CSDL** | SQLCipher `net.zetetic:sqlcipher-android:4.6.1` (tương thích trang nhớ 16 KB) |
| **RAM khuyến nghị cho Gradle** | `org.gradle.jvmargs=-Xmx4g` (đã cấu hình trong `gradle.properties`) |

---

## 2. Các Ràng Buộc Cấu Hình Bất Biến (Không Được Thay Đổi Sai Quy Tắc)

Trước khi chỉnh sửa cấu hình build, cần nắm vững 5 quy tắc cốt lõi sau:

1. **Định danh gói Play Console cố định (`app/build.gradle.kts`):**
   - `applicationId = "com.hiepnguyen.tripfinance.oddnis"` — **tuyệt đối không đổi**, vì đã đăng ký cố định trên Google Play Console.
   - `namespace = "com.hiepnguyen.tripfinance"` — giữ nguyên để không làm vỡ lớp `R` và cấu trúc gói nguồn.
2. **Không khai báo quyền mạng (`app/src/main/AndroidManifest.xml`):**
   - Không thêm `<uses-permission android:name="android.permission.INTERNET" />`. Ứng dụng cam kết 100% ngoại tuyến (`Zero-Internet`).
   - Không thêm `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE`. Xuất và chia sẻ tệp đi qua `FileProvider` (`${applicationId}.fileprovider`).
   - Giữ nguyên `android:allowBackup="false"` để ngăn hệ điều hành tự động sao lưu CSDL chưa kiểm soát lên đám mây.
3. **Không chỉnh sửa cấu hình ký số sẵn có (`signingConfigs`):**
   - Bản phát hành sử dụng biến môi trường:
     - `KEYSTORE_PATH` (mặc định `${rootDir}/my-upload-key.jks`)
     - `STORE_PASSWORD`
     - `KEY_PASSWORD`
     - `keyAlias = "upload"`
   - **Không bao giờ** commit tệp `.jks`, `.keystore`, mật khẩu hoặc khóa API vào mã nguồn (`.gitignore` đã chặn `*.jks`, `*.keystore`, `debug.keystore`, `.env`, `**/build/`).
4. **Không tạo tệp `local.properties` trong môi trường CI/Cloud:**
   - Hệ thống sử dụng biến môi trường `ANDROID_SDK_ROOT` để tự động định vị SDK.
5. **Tối ưu dung lượng APK/AAB:**
   - Các thư viện chưa dùng trong `app/build.gradle.kts` được chú thích (comment out). Chỉ bỏ chú thích khi tính năng mới thực sự yêu cầu.

---

## 3. Quy Trình Tạo & Biên Dịch Ứng Dụng

### 3.1. Cấu hình Version Catalog (`gradle/libs.versions.toml`)
Mọi phiên bản thư viện được quản lý tập trung trong `gradle/libs.versions.toml`. Khi tham chiếu trong `app/build.gradle.kts`, chuyển khóa dạng `kebab-case` sang dấu chấm (ví dụ: `androidx-room-runtime` ➔ `libs.androidx.room.runtime`).

### 3.2. Các lệnh biên dịch tiêu chuẩn

> **Lưu ý:** Dự án tích hợp sẵn Gradle Wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` khớp `gradle-wrapper.properties`). Sử dụng `./gradlew` trên Linux/macOS (hoặc `gradlew.bat` trên Windows).

- **Biên dịch bản Debug APK (phục vụ kiểm thử nhanh):**
  ```bash
  ./gradlew :app:assembleDebug
  ```
  Đầu ra: `app/build/outputs/apk/debug/app-debug.apk`

- **Biên dịch bản Release APK (bật R8 minify + shrinkResources):**
  ```bash
  ./gradlew :app:assembleRelease
  ```
  Đầu ra: `app/build/outputs/apk/release/app-release.apk`

- **Biên dịch Android App Bundle (`.aab`) phát hành Google Play:**
  ```bash
  ./gradlew :app:bundleRelease
  ```
  Đầu ra: `app/build/outputs/bundle/release/app-release.aab`

> **Lưu ý về ký số Release:** Nếu `KEYSTORE_PATH` tồn tại và `STORE_PASSWORD` không rỗng, Gradle tự động ký bản `release` bằng `signingConfigs.release`. Nếu không có biến môi trường ký số, bản `release` sẽ được tạo ở dạng chưa ký (`unsigned`) để kiểm tra biên dịch/R8.

### 3.3. Cấu hình R8 / ProGuard (`app/proguard-rules.pro`)
Bản `release` bật `isMinifyEnabled = true` và `isShrinkResources = true`. Tệp `app/proguard-rules.pro` bảo toàn:
- Các lớp kế thừa `androidx.room.RoomDatabase` và thuộc tính/constructor của `com.hiepnguyen.tripfinance.data.entity.**`.
- Cầu nối JNI của SQLCipher (`net.zetetic.**`).
- Metadata của Kotlin Coroutines và Annotations/Signature.

---

## 4. Chạy Bộ Kiểm Thử (Testing)

Dự án sử dụng kiểm thử JVM thuần (JUnit 4) kết hợp **Robolectric** (SDK 36) để kiểm thử toàn bộ luồng CSDL Room, Migration, SQLite Trigger, Backup/Restore và giao diện Jetpack Compose mà không cần máy ảo Android:

- **Chạy toàn bộ bộ kiểm thử:**
  ```bash
  ./gradlew :app:testDebugUnitTest
  ```
- **Chạy riêng kiểm thử logic tài chính & tiền tệ (JVM thuần, chạy ngay cả khi offline hoàn toàn):**
  ```bash
  ./gradlew :app:testDebugUnitTest --tests "com.hiepnguyen.tripfinance.ExampleUnitTest"
  ```
- **Chạy riêng kiểm thử xuất Excel (`XlsxWriterTest`) & PDF (`PdfReportExporterTest`):**
  ```bash
  ./gradlew :app:testDebugUnitTest --tests "com.hiepnguyen.tripfinance.domain.export.*"
  ```
- **Chạy kiểm thử giao diện Compose (Robolectric):**
  ```bash
  ./gradlew :app:testDebugUnitTest --tests "com.hiepnguyen.tripfinance.ui.*"
  ```

Báo cáo kết quả HTML được xuất tại: `app/build/reports/tests/testDebugUnitTest/index.html`.

---

## 5. Xử Lý Sự Cố Biên Dịch & Kiểm Thử Thường Gặp

| Hiện tượng | Nguyên nhân phổ biến | Cách khắc phục |
| :--- | :--- | :--- |
| Lỗi `Schema export directory is not provided` | Mất cấu hình KSP `room.schemaLocation` | Kiểm tra khối `ksp { arg("room.schemaLocation", "$projectDir/schemas") }` trong `app/build.gradle.kts`. |
| Robolectric báo `Failed to fetch maven artifact org.robolectric:android-all-instrumented:...` | Môi trường chạy không có kết nối mạng tới Maven Central để tải gói SDK Robolectric lần đầu | Chạy trong môi trường có mạng 1 lần để đệm artifact vào cache cục bộ, hoặc chạy trước nhóm test JVM thuần (`ExampleUnitTest`, `XlsxWriterTest`). |
| KSP lỗi tương thích phiên bản khi nâng Kotlin | Phiên bản KSP gắn chặt với phiên bản Kotlin | Giữ đồng bộ bộ phiên bản `agp`, `kotlin`, `googleDevtoolsKsp` trong `gradle/libs.versions.toml`. Không tự ý nâng đơn lẻ. |
| Lỗi build chậm sau khi chạy `clean` | Xóa cache cấu hình và cache biên dịch | Tránh chạy `./gradlew clean` trừ khi thật sự cần thiết; tận dụng `org.gradle.caching=true` và `org.gradle.configuration-cache=true`. |
| Lỗi `504 Gateway Time-out` hoặc `Network error` khi nhấn Publish | Lỗi mạng/hạ tầng tạm thời từ dịch vụ xuất bản | Xác nhận `versionCode` lớn hơn phiên bản hiện tại trên Play Console, chạy `:app:bundleRelease` thành công rồi thử Publish lại. |
