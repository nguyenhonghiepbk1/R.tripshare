# Chỉ Mục Tài Liệu Tổng Thể — TripFinance (R.Trip share)

Tài liệu này đóng vai trò là **chỉ mục trung tâm (Master Index)** cho toàn bộ hệ thống tài liệu kỹ thuật, hướng dẫn khởi tạo, bảo trì, cập nhật, bảo mật và phát hành của ứng dụng **TripFinance**.

- **Mã gói ứng dụng (Application ID):** `com.hiepnguyen.tripfinance.oddnis`
- **Namespace nguồn:** `com.hiepnguyen.tripfinance`
- **Phiên bản hiện tại:** `28.0` (`versionCode = 28`)
- **Phiên bản Schema CSDL (Room) & Sao lưu (JSON):** `v8`
- **Ngày cập nhật tài liệu:** `02/12/2026`

---

## 1. Danh Mục Tài Liệu Theo Vòng Đời Phần Mềm

| Nhóm | Tài liệu | Đường dẫn | Nội dung chính |
| :--- | :--- | :--- | :--- |
| **Tổng quan** | Giới thiệu dự án | [`../README.md`](../README.md) | Tổng quan sản phẩm, tính năng cốt lõi, kiến trúc công nghệ và lệnh biên dịch nhanh. |
| **Chỉ mục** | Chỉ mục tổng thể | [`docs/INDEX.md`](INDEX.md) | Bản đồ toàn bộ tài liệu, phân loại theo vai trò và cấu trúc mã nguồn. |
| **Khởi tạo & Build** | Hướng dẫn tạo, cài đặt & biên dịch | [`docs/BUILD_AND_SETUP_GUIDE.md`](BUILD_AND_SETUP_GUIDE.md) | Yêu cầu môi trường, cấu trúc cấu hình Gradle/KSP, lệnh build Debug/Release/AAB, ký số và xử lý lỗi thường gặp. |
| **Kiến trúc & Bảo trì** | Hướng dẫn kiến trúc & bảo trì | [`docs/ARCHITECTURE_AND_MAINTENANCE_GUIDE.md`](ARCHITECTURE_AND_MAINTENANCE_GUIDE.md) | Kiến trúc MVVM, lược đồ 9 bảng Room + SQLCipher, trigger khóa sổ, quy tắc tiền tệ/chia tiền, UI thích ứng và hệ thống xuất báo cáo/sao lưu. |
| **Cập nhật & Phát hành** | Hướng dẫn cập nhật, di trú & phát hành | [`docs/UPDATE_AND_RELEASE_GUIDE.md`](UPDATE_AND_RELEASE_GUIDE.md) | Quy trình chuẩn để thêm tiền tệ mới, nâng cấp Room Migration không mất dữ liệu, cập nhật song ngữ, tăng phiên bản và phát hành Google Play. |
| **Bảo mật** | Chính sách bảo mật kỹ thuật | [`../SECURITY.md`](../SECURITY.md) | Mã hóa SQLCipher AES-256, Android KeyStore, kiến trúc Fail-Closed, chống Formula Injection (`.xlsx`), niêm phong sổ cái và quy trình báo cáo lỗ hổng. |
| **Quyền riêng tư** | Chính sách quyền riêng tư (Markdown) | [`../PRIVACY_POLICY.md`](../PRIVACY_POLICY.md) | Chính sách quyền riêng tư song ngữ Việt–Anh phục vụ lưu trữ mã nguồn và đối chiếu pháp lý. |
| **Quyền riêng tư (Web)** | Trang web Chính sách quyền riêng tư | [`../distribution/privacy_policy.html`](../distribution/privacy_policy.html) | Bản HTML song ngữ sẵn sàng xuất bản lên URL công khai cho Google Play Console. |
| **Google Play** | Bộ thông tin niêm yết cửa hàng | [`../STORE_LISTING.md`](../STORE_LISTING.md) | Tên ứng dụng, mô tả ngắn/đầy đủ, thiết lập danh mục và khai báo Data Safety cho Play Console. |
| **Tài nguyên phát hành** | Mô tả cửa hàng (`vi-VN`) | [`../distribution/store_listing/`](../distribution/store_listing/) | Các tệp văn bản thuần `title-vi-VN.txt`, `short-description-vi-VN.txt`, `full-description-vi-VN.txt`. |
| **Ghi chú phát hành** | Release Notes (`vi-VN`) | [`../distribution/whatsnew/whatsnew-vi-VN`](../distribution/whatsnew/whatsnew-vi-VN) | Ghi chú cập nhật ngắn (≤ 500 ký tự) cho phiên bản trên Google Play (`vi-VN` là ngôn ngữ niêm yết duy nhất). |
| **Đồ họa cửa hàng** | Mẫu Feature Graphic 1024×500 | [`../distribution/feature_graphic.html`](../distribution/feature_graphic.html) | Công cụ HTML xuất ảnh PNG 1024×500 px cho Google Play. |
| **Cẩm nang trong app** | Màn hình Hướng dẫn sử dụng | [`../app/src/main/java/com/hiepnguyen/tripfinance/ui/screens/UserGuideScreen.kt`](../app/src/main/java/com/hiepnguyen/tripfinance/ui/screens/UserGuideScreen.kt) | Cẩm nang hướng dẫn người dùng cuối song ngữ VI/EN tích hợp trực tiếp trong ứng dụng. |

---

## 2. Tra Cứu Nhanh Theo Tác Vụ

- **Tôi mới nhận dự án và muốn chạy build / test lần đầu:**
  ➔ Đọc [`BUILD_AND_SETUP_GUIDE.md`](BUILD_AND_SETUP_GUIDE.md).
- **Tôi cần sửa lỗi chia tiền, tỷ giá, làm tròn, khóa sổ hoặc giao diện:**
  ➔ Đọc [`ARCHITECTURE_AND_MAINTENANCE_GUIDE.md`](ARCHITECTURE_AND_MAINTENANCE_GUIDE.md).
- **Tôi cần thêm đồng tiền mới (ví dụ MYR, CAD...) hoặc thay đổi cấu trúc bảng Room:**
  ➔ Thực hiện theo Playbook 1 & 2 trong [`UPDATE_AND_RELEASE_GUIDE.md`](UPDATE_AND_RELEASE_GUIDE.md).
- **Tôi chuẩn bị đóng gói `.aab` và đẩy bản mới lên Google Play Console:**
  ➔ Thực hiện theo Playbook 4 trong [`UPDATE_AND_RELEASE_GUIDE.md`](UPDATE_AND_RELEASE_GUIDE.md) và kiểm tra [`STORE_LISTING.md`](../STORE_LISTING.md).
- **Tôi cần rà soát bảo mật, mã hóa, hoặc trả lời biểu mẫu Data Safety:**
  ➔ Xem [`../SECURITY.md`](../SECURITY.md) và [`../PRIVACY_POLICY.md`](../PRIVACY_POLICY.md).

---

## 3. Chỉ Mục Cấu Trúc Mã Nguồn (Codebase Map)

```text
/
├── app/
│   ├── build.gradle.kts                  # Cấu hình Android, versionCode/versionName, signing, R8, dependencies
│   ├── proguard-rules.pro                # Quy tắc R8 cho Room, SQLCipher (net.zetetic), Coroutines, Compose
│   ├── schemas/.../AppDatabase/          # Lược đồ Room JSON đã xuất (4.json -> 8.json)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml       # Khai báo Zero-Internet, allowBackup=false, FileProvider
│       │   └── java/com/hiepnguyen/tripfinance/
│       │       ├── MainActivity.kt       # Điểm vào ứng dụng, TopAppBar/NavigationBar thích ứng, điều phối dialog
│       │       ├── data/
│       │       │   ├── backup/           # BackupRestoreManager.kt (schema v8), BackupCryptoUtils.kt (AES-GCM/PBKDF2)
│       │       │   ├── dao/              # Daos.kt (7 DAO Room)
│       │       │   ├── db/               # AppDatabase.kt (9 bảng, Migration 1->8, SQLite triggers khóa sổ)
│       │       │   ├── entity/           # Entities.kt (9 Entity kèm ràng buộc biên tài chính)
│       │       │   ├── repository/       # TripFinanceRepository.kt (giao dịch nguyên tử & nghiệp vụ khóa sổ)
│       │       │   └── security/         # DatabaseKeyManager.kt (Android KeyStore + SecureRandom, Fail-Closed)
│       │       ├── domain/
│       │       │   ├── ai/               # LocalSpendingAdvisor.kt (phân tích chi tiêu 100% cục bộ)
│       │       │   ├── engine/           # Engines.kt (SplitCalculator, SettlementEngine Min-Transfers)
│       │       │   ├── export/           # XlsxWriter.kt, ReportGenerator.kt, PdfReportExporter.kt, PdfTableLayout.kt
│       │       │   └── model/            # CurrencyConstants.kt (11 tiền tệ, validator), DomainModels.kt
│       │       └── ui/
│       │           ├── components/       # UiComponents.kt (NumberFormatUtils, AutoFitSingleLineText), AiSpendingAdvisorDialog.kt
│       │           ├── locale/           # AppLanguage.kt, AppStrings.kt (hệ thống song ngữ VI/EN)
│       │           ├── screens/          # Dashboard, Expenses, AddExpenseDialog, FundScreen, SettlementScreen,
│       │           │                     # MembersAndSettingsScreen, TripDialogs, BackupRestoreDialog,
│       │           │                     # ExportReportDialog, UserGuideScreen, EmergencyDatabaseRecoveryScreen
│       │           ├── theme/            # Color.kt, Theme.kt, Type.kt
│       │           └── viewmodel/        # TripFinanceViewModel.kt (StateFlow, nghiệp vụ UI & hoàn tác xóa)
│       └── test/java/com/hiepnguyen/tripfinance/
│           ├── ExampleUnitTest.kt        # Kiểm thử đơn vị JVM: chia tiền, làm tròn, IDR, báo cáo XLSX
│           ├── ExampleRobolectricTest.kt # Kiểm thử tích hợp Room Migration (1->8), Trigger khóa sổ, Backup/Restore
│           ├── data/db/AppDatabaseMigration7To8Test.kt # Kiểm thử di trú 7->8 (USD khóa sổ, settlementJson, trigger, FK, VND)
│           ├── domain/export/
│           │   ├── PdfReportExporterTest.kt # Kiểm thử hình học PDF: tiền gốc ngoại tệ, xuống dòng tự động, không đè cột STT/Thời gian
│           │   └── XlsxWriterTest.kt
│           └── ui/
│               ├── ComposeScreenshotUiTest.kt
│               ├── FundContributionDialogUiTest.kt
│               └── LanguageSwitchingIntegrationTest.kt
├── docs/                                 # Bộ tài liệu kỹ thuật: Chỉ mục, Tạo/Build, Kiến trúc/Bảo trì, Cập nhật/Phát hành
├── distribution/                         # Tài nguyên phát hành Play Store (HTML privacy, store_listing, whatsnew, graphic)
├── gradle/
│   ├── libs.versions.toml                # Quản lý tập trung phiên bản thư viện & plugin (Version Catalog)
│   └── wrapper/                          # gradle-wrapper.jar & gradle-wrapper.properties (Gradle 9.3.1)
├── gradlew / gradlew.bat                 # Gradle Wrapper thực thi trên Linux/macOS và Windows
├── gradle.properties                     # Cấu hình bộ nhớ JVM, Configuration Cache, in-process Kotlin compiler
└── settings.gradle.kts                   # Tên dự án gốc & cấu hình kho thư viện
```
