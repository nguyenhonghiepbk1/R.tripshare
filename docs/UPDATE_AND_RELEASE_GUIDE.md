# Hướng Dẫn Cập Nhật, Nâng Cấp & Phát Hành Phần Mềm

Tài liệu này cung cấp các **quy trình thao tác chuẩn (Playbooks)** từng bước để mở rộng tính năng, nâng cấp cơ sở dữ liệu không mất dữ liệu và phát hành phiên bản mới của **TripFinance** lên Google Play Console một cách an toàn.

> Xem thêm: [Chỉ mục tài liệu](INDEX.md) | [Tạo & Biên dịch](BUILD_AND_SETUP_GUIDE.md) | [Kiến trúc & Bảo trì](ARCHITECTURE_AND_MAINTENANCE_GUIDE.md)

---

## Playbook 1: Thêm Loại Tiền Tệ Mới

Khi cần bổ sung một đồng tiền mới (như cách đã thêm `IDR` — Rupiah Indonesia), thực hiện đầy đủ 6 bước sau:

1. **`app/src/main/java/com/hiepnguyen/tripfinance/domain/model/CurrencyConstants.kt`:**
   - Thêm `CurrencyInfo(code, nameVi, nameEn, symbol)` vào `SupportedCurrencies.LIST`.
   - Nếu đồng tiền không dùng số thập phân (làm tròn đơn vị đồng), thêm mã tiền tệ vào `SupportedCurrencies.ZERO_DECIMAL_CURRENCIES`.
   - Trong `DefaultExchangeRates`, thêm hằng số tỷ giá sang VND (`RATE_XXX`), bổ sung vào `DEFAULT_RATES_MAP`, `usdEquivalents` và `vndEquivalents`. (`getDefaultRatesForBase` tự động duyệt `SupportedCurrencies.LIST`).
2. **`app/src/main/java/com/hiepnguyen/tripfinance/ui/components/UiComponents.kt`:**
   - Thêm nhánh định dạng ký hiệu cho mã tiền mới trong cả hai hàm `NumberFormatUtils.formatCurrency(Long, String)` và `formatCurrency(Double, String)`.
3. **`app/src/main/java/com/hiepnguyen/tripfinance/data/db/AppDatabase.kt` (chỉ khi là tiền tệ tròn đồng):**
   - Kiểm tra danh sách `NOT IN (...)` trong `MIGRATION_7_8` nếu cần đồng bộ quy ước tiền tệ tròn đồng cho dữ liệu di trú từ bản cũ.
4. **Kiểm tra hộp thoại hiển thị tiền tệ:**
   - `TripDialogs.kt` (tạo/sửa đoàn), `AddExpenseDialog.kt` (chọn ngoại tệ + fallback `getDefaultRateForBase`), và `MembersAndSettingsScreen.kt` (`ExchangeRatesDialog` dùng `FlowRow`) đều tự động lấy từ `SupportedCurrencies.LIST`.
5. **Cập nhật cẩm nang & tài liệu:**
   - Cập nhật danh sách tiền tệ trong `UserGuideScreen.kt`, `README.md`, `STORE_LISTING.md`, `distribution/store_listing/full-description-vi-VN.txt`.
6. **Viết & chạy Unit Test (`ExampleUnitTest.kt`):**
   - Kiểm tra `SupportedCurrencies.LIST`, `isZeroDecimalCurrency`, `DefaultExchangeRates.getDefaultRatesForBase`, `FinancialInputValidator.parseAmount`, `NumberFormatUtils.formatCurrency` và `SplitCalculator.calculateEqualSplit`.

---

## Playbook 2: Nâng Cấp Schema Cơ Sở Dữ Liệu Room (Không Mất Dữ Liệu)

**Nguyên tắc vàng:** Tuyệt đối **KHÔNG** dùng `fallbackToDestructiveMigration()` vì sẽ xóa sạch sổ chi tiêu của người dùng!

1. **Cập nhật Entity (`data/entity/Entities.kt`):**
   - Thêm cột mới (ưu tiên có giá trị mặc định hoặc nullable để tương thích dữ liệu cũ) hoặc tạo bảng mới.
2. **Tăng phiên bản DB (`data/db/AppDatabase.kt`):**
   - Tăng `@Database(..., version = N, exportSchema = true)` (hiện tại `version = 8`).
   - Viết `MIGRATION_{N-1}_{N}` và bổ sung đầy đủ đường nối `MIGRATION_1_N` ... `MIGRATION_{N-2}_N`, sau đó đăng ký toàn bộ trong `addMigrations(...)` của `buildDatabase()`.
   - Nếu câu lệnh SQL trong Migration cần `UPDATE` dữ liệu trên các bảng có trigger khóa sổ:
     1. Tạm `DROP TRIGGER IF EXISTS ...` các trigger cập nhật liên quan.
     2. Thực hiện câu lệnh `ALTER TABLE` / `UPDATE`.
     3. **Bắt buộc** gọi lại `createDatabaseCheckConstraints(db)` ở cuối Migration để khôi phục 100% trigger bảo vệ sổ cái.
3. **Kiểm tra tệp Schema JSON được KSP xuất tự động:**
   - Biên dịch project để KSP tạo `app/schemas/com.hiepnguyen.tripfinance.data.db.AppDatabase/N.json`. Commit tệp JSON này vào kho mã nguồn.
4. **Đồng bộ Sao lưu / Khôi phục (`data/backup/BackupRestoreManager.kt`):**
   - Tăng `BackupMetadata.schemaVersion = N` khi xuất JSON.
   - Bổ sung nhánh nâng cấp dữ liệu trong `upgradeBackupDataSchema()` để đảm bảo tệp sao lưu từ các phiên bản cũ (`< N`) vẫn nhập vào thành công mà không lỗi.
5. **Viết test di trú & bảo toàn trigger (`ExampleRobolectricTest.kt`):**
   - Test di trú từ phiên bản `N-1 ➔ N` giữ nguyên dữ liệu cũ.
   - Test nhập tệp backup phiên bản cũ thành công.
   - Test xác nhận các trigger khóa sổ vẫn chặn sửa đổi trái phép sau khi di trú.

---

## Playbook 3: Cập Nhật Giao Diện, Song Ngữ & Cẩm Nang Người Dùng

1. **Đa ngôn ngữ VI/EN:**
   - Thêm chuỗi mới vào `AppStrings` (hoặc hàm mở rộng `AppStrings.*(lang: AppLanguage)` tại cuối file màn hình) với đầy đủ cả hai nhánh `AppLanguage.VI` và `AppLanguage.EN`.
   - Kiểm tra không còn chuỗi Tiếng Việt sót lại khi bật chế độ `🇬🇧 EN` (xem mẫu kiểm tra trong `LanguageSwitchingIntegrationTest.kt`).
2. **Thiết kế thích ứng màn hình nhỏ & cỡ chữ lớn:**
   - Các nút/nhãn trên thanh cố định (`TopAppBar`, `NavigationBar`) phải nằm gọn trên 1 dòng ở độ rộng `320dp` (`fontScale = 1.0f`) và `360dp` (`fontScale = 1.3f`).
   - Danh sách chọn nhiều chip (thành viên, tiền tệ) trong hộp thoại phải dùng `FlowRow` và đặt trong `Column` có `verticalScroll(rememberScrollState())`.
3. **Đồng bộ Cẩm nang trong ứng dụng (`UserGuideScreen.kt`):**
   - Khi thay đổi quy trình nghiệp vụ (ví dụ quy tắc khóa sổ, cách chia tiền, tiền tệ mới), cập nhật cả `stepsVi`/`tipsVi` và `stepsEn`/`tipsEn` tương ứng.
   - Lưu ý giữ nguyên tiêu đề/bước cốt lõi đang được kiểm thử tự động kiểm tra, hoặc cập nhật đồng thời bài kiểm thử tương ứng.

---

## Playbook 4: Quy Trình Tăng Phiên Bản & Phát Hành Lên Google Play

Mỗi lần chuẩn bị phát hành bản cập nhật mới lên Google Play Console, thực hiện theo đúng thứ tự checklist sau:

### Bước 1: Kiểm tra & tăng số phiên bản (`app/build.gradle.kts`)
- **KHÔNG** thay đổi `applicationId` (`"com.hiepnguyen.tripfinance.oddnis"`), `namespace` (`"com.hiepnguyen.tripfinance"`) hay `signingConfigs`.
- Tăng `versionCode` lên giá trị **lớn hơn hẳn** phiên bản mới nhất trên Play Console (ví dụ `27 ➔ 28`) và cập nhật `versionName` tương ứng (ví dụ `"28.0"`).

### Bước 2: Đồng bộ toàn bộ tài liệu phát hành
| Tệp cần cập nhật | Mục cần đồng bộ |
| :--- | :--- |
| `README.md` | `Version` / `VersionCode` và mô tả tính năng mới |
| `SECURITY.md` | `Phiên bản hiện tại` và bảng `Supported Versions` |
| `PRIVACY_POLICY.md` | Số phiên bản & ngày có hiệu lực (nếu có thay đổi phạm vi dữ liệu) |
| `distribution/privacy_policy.html` | Số phiên bản & ngày có hiệu lực cho cả `#vi` và `#en` |
| `STORE_LISTING.md` | `Version` / `VersionCode` và mô tả đầy đủ (≤ 4.000 ký tự) |
| `distribution/store_listing/full-description-vi-VN.txt` | Khớp 100% nội dung mô tả đầy đủ trong `STORE_LISTING.md` |
| `distribution/whatsnew/whatsnew-vi-VN` | Ghi chú bản mới Tiếng Việt (**tối đa 500 ký tự**) |
| `distribution/whatsnew/whatsnew-en-US` | Ghi chú bản mới Tiếng Anh (**tối đa 500 ký tự**) |
| `distribution/feature_graphic.html` | Nhãn phiên bản tại mục thông số kỹ thuật |
| `docs/INDEX.md` | Phiên bản hiện tại & ngày cập nhật tài liệu |

### Bước 3: Kiểm thử & Đóng gói bản phát hành
1. Chạy bộ kiểm thử:
   ```bash
   gradle :app:testDebugUnitTest
   ```
2. Biên dịch kiểm tra gói phát hành Android App Bundle (`.aab`):
   ```bash
   gradle :app:bundleRelease
   ```
3. Xác nhận tệp `app/build/outputs/bundle/release/app-release.aab` được tạo thành công, không có cảnh báo R8 nghiêm trọng làm mất lớp Entity/SQLCipher.

### Bước 4: Rà soát tuân thủ Google Play trước khi gửi duyệt
- [ ] `AndroidManifest.xml` không phát sinh quyền `INTERNET` hoặc quyền bộ nhớ ngoài diện rộng (`READ_EXTERNAL_STORAGE`, `READ_MEDIA_*`).
- [ ] Tên ứng dụng trên cửa hàng ≤ 30 ký tự, không ALL CAPS, không chứa từ khóa quảng cáo.
- [ ] Ghi chú phát hành (`whatsnew-vi-VN`, `whatsnew-en-US`) mỗi bản ≤ 500 ký tự.
- [ ] Khai báo **Data Safety** khớp thực tế: Không thu thập dữ liệu, Không chia sẻ dữ liệu, Có mã hóa khi lưu trữ (SQLCipher AES-256), Có cơ chế xóa dữ liệu.
- [ ] Không chứa tệp nhị phân tạm, tệp khóa riêng hoặc dữ liệu cá nhân trong gói phát hành.
