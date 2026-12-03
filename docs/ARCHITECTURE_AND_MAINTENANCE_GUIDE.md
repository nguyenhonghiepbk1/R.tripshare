# Hướng Dẫn Kiến Trúc & Bảo Trì Phần Mềm

Tài liệu này mô tả chi tiết kiến trúc hệ thống, các bất biến tài chính, thiết kế cơ sở dữ liệu mã hóa, quy tắc giao diện và cách bảo trì an toàn các phân hệ cốt lõi của **TripFinance**.

> Xem thêm: [Chỉ mục tài liệu](INDEX.md) | [Tạo & Biên dịch](BUILD_AND_SETUP_GUIDE.md) | [Cập nhật & Phát hành](UPDATE_AND_RELEASE_GUIDE.md)

---

## 1. Kiến Trúc Tổng Thể (MVVM + Clean Architecture)

TripFinance tổ chức mã nguồn thành 3 tầng tách biệt, vận hành **100% cục bộ (Local-First / Zero-Internet)**:

```text
┌────────────────────────────────────────────────────────────────────┐
│ UI Layer (Jetpack Compose + Material 3)                            │
│ MainActivity + Screens + Dialogs + AppStrings (VI/EN)              │
└───────────────────────────────┬────────────────────────────────────┘
                                │ StateFlow<UiState> / Actions
┌───────────────────────────────▼────────────────────────────────────┐
│ Presentation Layer                                                 │
│ TripFinanceViewModel (Quản lý trạng thái, hoàn tác xóa, xuất file) │
└───────────────┬───────────────────────────────────┬────────────────┘
                │                                   │
┌───────────────▼───────────────────┐   ┌───────────▼────────────────┐
│ Domain Layer                      │   │ Data Layer                 │
│ • CurrencyConstants (11 tiền tệ)  │   │ • TripFinanceRepository    │
│ • SplitCalculator (Chia tiền)     │   │ • AppDatabase (Room v8)    │
│ • SettlementEngine (Min-Transfers)│   │ • SQLCipher AES-256        │
│ • LocalSpendingAdvisor (Cục bộ)   │   │ • DatabaseKeyManager       │
│ • XlsxWriter / PdfReportExporter  │   │ • BackupRestoreManager v8  │
│ • PdfTableLayout / ReportGenerator│   │ • BackupCryptoUtils        │
└───────────────────────────────────┘   └────────────────────────────┘
```

- **State Management:** Sử dụng `MutableStateFlow` / `StateFlow` thu thập an toàn theo vòng đời bằng `collectAsStateWithLifecycle()`. Trạng thái hoàn tác xóa khoản chi (`lastDeletedExpense`) được bảo vệ bằng `private set` trong `TripFinanceViewModel`.
- **Khởi tạo CSDL an toàn (Fail-Closed):** `MainActivity` quan sát `databaseInitState`. Nếu khóa mã hóa hoặc SQLCipher gặp lỗi, ứng dụng chuyển sang `EmergencyDatabaseRecoveryScreen` thay vì mở CSDL dạng văn bản thô.

---

## 2. Hệ Thống Tiền Tệ, Độ Chính Xác & Thuật Toán Chia Tiền

Mọi quy tắc tiền tệ tập trung tại **Single Source of Truth**: `domain/model/CurrencyConstants.kt`.

### 2.1. Danh sách 11 loại tiền tệ & Quy tắc làm tròn
| Nhóm tiền tệ | Mã tiền tệ | Số chữ số thập phân | Hệ số lưu trữ (`minorUnitScale`) | Sai lệch chia đều tối đa |
| :--- | :--- | :---: | :---: | :---: |
| **Tiền tệ tròn đồng** (`ZERO_DECIMAL_CURRENCIES`) | `VND`, `THB`, `JPY`, `CNY`, `KRW`, `IDR` | `0` | `1L` | `≤ 1` đơn vị tiền tệ |
| **Tiền tệ 2 chữ số thập phân** | `USD`, `EUR`, `SGD`, `GBP`, `AUD` (và tiền tệ khác) | `2` | `100L` (cents) | `≤ 0,01` đơn vị tiền tệ |

### 2.2. Cách lưu trữ, nhập liệu & hiển thị (Quy ước số kiểu Pháp)
- **Quy ước số thống nhất kiểu Pháp (toàn ứng dụng):**
  - **Dấu thập phân:** **CHỈ dùng dấu phẩy (`,`)** để phân cách phần nguyên và phần thập phân (ví dụ: `12,50`, `1,08`, `100,0%`); tuyệt đối không dùng dấu chấm (`.`).
  - **Phân cách hàng nghìn:** dùng **khoảng trắng** (`1 500`, `25 450`, `1 500 000`).
  - `FinancialInputValidator` (`parseAmount`, `parseRate`, `parseNonNegativeDecimal`) từ chối dấu chấm (`.`) ở mọi ô nhập liệu và từ chối dấu phẩy (`,`) ở các tiền tệ tròn đồng.
- **Lưu trữ trong Room (`Long`):** Các trường số tiền quy đổi (`convertedTotalAmount`, `ExpenseSplitEntity.amount`, `FundContributionEntity.amount`/`convertedAmount`, `SettlementTransferEntity.amount`/`completedAmount`, tổng kết trong `SettlementSnapshotEntity`) đều lưu theo **đơn vị nhỏ nhất (`minor units`)**:
  - Ví dụ với `VND` / `IDR`: `150 000` lưu là `150000L`.
  - Ví dụ với `USD`: `$10,50` lưu là `1050L`.
- **Chuyển đổi an toàn:** Luôn dùng `SupportedCurrencies.toMinorUnits(amount, currency)`, `SupportedCurrencies.fromMinorUnits(minorUnits, currency)` và `FinancialInputValidator.convertToBaseUnits(amount, rate, baseCurrency)` (dùng `BigDecimal` + `RoundingMode.HALF_UP`, tránh sai số dấu phẩy động IEEE-754).
- **Hiển thị:** Luôn gọi `NumberFormatUtils.formatCurrency(amount, currency)`, `formatRate(rate)`, `formatEditableDecimal(value)` và `formatFixedDecimal(value, digits)` trong `ui/components/UiComponents.kt`. Hàm sử dụng `Locale.FRANCE` với khoảng trắng phân cách hàng nghìn và dấu phẩy cho phần thập phân (`50 000 đ`, `Rp 150 000`, `$1 234,50`, `25 450`, `1,08`).
- **Tỷ giá mặc định tương đối (chỉ mang tính tham khảo):** Dùng `DefaultExchangeRates.getDefaultRateForBase(currency, baseCurrency)` khi một chuyến đi chưa có bản ghi tỷ giá riêng; người dùng nên tự cập nhật theo tỷ giá thực tế.

### 2.3. Thuật toán phân bổ & bù trừ (`domain/engine/Engines.kt`)
1. **Chia đều (`SplitCalculator.calculateEqualSplit`):**
   - Chia nguyên `base = totalMinor / count`, `remainder = totalMinor % count`.
   - Phân bổ `+1L` cho `remainder` thành viên đầu tiên tính xoay vòng từ `priorityIndex` (ưu tiên người chi trả).
   - **Bất biến:** Tổng các phần chia luôn bằng chính xác `totalMinor` và `max - min ≤ 1L` (tức `≤ 1` đồng hoặc `≤ 0,01` USD/EUR).
2. **Chia theo tỷ lệ (`SplitCalculator.calculateRatioSplit`):**
   - Chấp nhận dung sai tổng tỷ lệ `|sum - 100,0| ≤ 0,015` (xử lý các trường hợp như `33,33 × 3 = 99,99`).
   - Sử dụng phương pháp **Hamilton Largest-Remainder** bằng `BigDecimal`, đảm bảo phần dư được gán cho các thành viên có phần lẻ lớn nhất và không gây sai lệch bất thường.
3. **Bù trừ công nợ tối ưu (`SettlementEngine.calculateSettlement`):**
   - Khớp tham lam chủ nợ lớn nhất với con nợ lớn nhất để tối thiểu hóa số giao dịch chuyển khoản.
   - Kiểm tra cân bằng sổ cái nội bộ trước khi trả về `SettlementCalculationResult`.

---

## 3. Lược Đồ Cơ Sở Dữ Liệu (Room v8) & Ràng Buộc Khóa Sổ

### 3.1. 9 Bảng dữ liệu trong `AppDatabase.kt`
1. `trips` (`TripEntity`) — Thông tin chuyến đi, `baseCurrency`, trạng thái khóa sổ `isSettled`.
2. `trip_members` (`TripMemberEntity`) — Danh sách thành viên và vai trò (`ADMIN`, `TREASURER`, `MEMBER`, `VIEWER`).
3. `expenses` (`ExpenseEntity`) — Khoản chi tiêu, người trả (`MEMBER`/`FUND`), tỷ giá và `convertedTotalAmount`.
4. `expense_splits` (`ExpenseSplitEntity`) — Chi tiết phần chịu chi của từng thành viên cho mỗi khoản chi.
5. `fund_contributions` (`FundContributionEntity`) — Các đợt đóng quỹ đoàn.
6. `exchange_rates` (`ExchangeRateEntity`) — Bảng tỷ giá cố định của từng chuyến đi.
7. `settlement_snapshots` (`SettlementSnapshotEntity`) — Ảnh chụp lịch sử các lần chốt quyết toán.
8. `settlement_transfers` (`SettlementTransferEntity`) — Danh sách gợi ý chuyển khoản kèm `isCompleted` và **`completedAmount` (nullable INTEGER)**.
9. `audit_logs` (`AuditLogEntity`) — Nhật ký kiểm toán các thao tác quan trọng.

### 3.2. Nguyên tắc bảo trì Trigger Khóa Sổ (Cực kỳ quan trọng)
`AppDatabase.createDatabaseCheckConstraints(db)` thiết lập toàn bộ SQLite triggers đảm bảo tính toàn vẹn dữ liệu ở tầng CSDL:
- **Chặn sửa/xóa chéo đoàn (`Cross-Trip`):** Không cho gán thành viên/khoản chi thuộc đoàn khác.
- **Niêm phong sổ cái khi `trips.isSettled = 1`:**
  - Chặn `INSERT`, `UPDATE`, `DELETE` trên `expenses`, `expense_splits`, `fund_contributions`, `exchange_rates`.
  - Riêng bảng `settlement_transfers`, trigger `trg_prevent_settlement_transfer_update_when_settled`:
    - **CHO PHÉP** cập nhật `isCompleted`, `completedAmount`, `updatedAt`.
    - **CHẶN TUYỆT ĐỐI** cập nhật `amount`, `fromMemberId`, `toMemberId`, `transferNote`, `tripId` hoặc `DELETE`.
- **Logic đánh dấu "Đã chuyển" gắn với số tiền:**
  - Chỉ cho phép bật/tắt ô "Đã chuyển" khi đoàn đã khóa sổ (`isSettled == true`). Trước khi khóa sổ, giao diện vô hiệu hóa và hiển thị gợi ý `"Khóa sổ để đánh dấu"` / `"Lock ledger to mark"`.
  - Khi đánh dấu, lưu `completedAmount = amount` hiện tại.
  - Khi hiển thị UI và khi xuất Excel/PDF, một gợi ý chỉ được xem là **Đã chuyển** nếu `isCompleted == true && completedAmount == amount`. Nếu số tiền đã thay đổi sau khi mở khóa chỉnh sửa, hiển thị chưa chuyển kèm cảnh báo `"Số tiền đã thay đổi so với lần đánh dấu trước"`.

> **Cảnh báo bảo trì:** Tuyệt đối **không bao giờ** làm yếu hoặc bỏ quên việc gọi `createDatabaseCheckConstraints(db)` sau khi chạy bất kỳ `Migration` nào có tạm `DROP TRIGGER`.

---

## 4. Phân Hệ Sao Lưu, Khôi Phục & Xuất Báo Cáo

### 4.1. Sao lưu & Khôi phục (`data/backup/`)
- Định dạng JSON với `BackupMetadata.schemaVersion = 8`.
- **Tương thích ngược tự động (`upgradeBackupDataSchema`):**
  - Bản sao lưu cũ (`< v7`) thiếu `completedAmount` vẫn nhập thành công (những dòng thiếu `completedAmount` được coi là chưa chuyển).
  - Bản sao lưu `< v8` của các đoàn dùng tiền tệ 2 chữ số thập phân tự động được nhân `× 100L` khi nạp vào schema `v8`.
- **Mã hóa tùy chọn (`BackupCryptoUtils.kt`):** AES-256-GCM với khóa dẫn xuất từ mật khẩu người dùng bằng PBKDF2-HMAC-SHA256 (`600 000` vòng lặp).

### 4.2. Xuất Báo Cáo (`domain/export/`)
- **Excel (`.xlsx`):** `XlsxWriter.kt` tự sinh tệp OpenXML 5 sheet không phụ thuộc Apache POI nặng nề, tích hợp đầy đủ:
  - Phòng chống **Formula Injection** (`=`, `+`, `-`, `@` tự thêm tiền tố `'`).
  - Định dạng ô số nguyên (`s="2"`) cho tiền tệ tròn đồng và số thập phân (`s="3"`) cho tiền tệ 2 chữ số thập phân.
  - Khử ký tự điều khiển XML 1.0 và chuẩn hóa tên sheet ≤ 31 ký tự.
- **PDF (`PdfReportExporter.kt` & `PdfTableLayout.kt`):** Vẽ trực tiếp bằng Android `PdfDocument` khổ A4 (`595 × 842 pt`, vùng nội dung `523 pt`), hỗ trợ song ngữ VI/EN với bộ dàn bảng `PdfTableRenderer` / `PdfTextWrapper`:
  - Tự động gói và xuống dòng văn bản dài (kể cả chuỗi liên tục không khoảng trắng) trong từng ô, tự mở rộng chiều cao dòng và lặp lại thanh tiêu đề bảng khi ngắt trang.
  - Cột **Số tiền** trong bảng chi tiêu hiển thị cả số tiền đã quy đổi về đồng tiền chung lẫn số tiền gốc theo loại tiền tệ đã chi (kèm tỷ giá) đối với các khoản ngoại tệ; bảng đóng quỹ tách biệt rõ ràng các cột `STT`, `Thời gian`, `Thành viên`, `Số tiền nộp`, `Ghi chú` với vạch ngăn cột và căn lề nhất quán.
- **Văn bản (`ReportGenerator.kt`):** Tạo báo cáo tóm tắt thuần text để sao chép nhanh.

---

## 5. Quy Chuẩn Bảo Trì Giao Diện (Jetpack Compose)

1. **Song ngữ Việt – Anh toàn diện (`ui/locale/AppStrings.kt`):**
   - Không hardcode văn bản hiển thị trực tiếp trong Composable; luôn định nghĩa chuỗi qua `AppStrings` nhận tham số `lang: AppLanguage`.
   - Mọi hộp thoại mở từ `MainActivity` (Tạo đoàn, Sao lưu, Xuất báo cáo, Cẩm nang, Thêm chi tiêu, Nộp quỹ) đều phải nhận và truyền `lang` nhất quán.
2. **Hiển thị một dòng không tràn trên mọi cỡ màn hình:**
   - Tiêu đề `TripFinance` và 5 nhãn thanh điều hướng dưới cùng sử dụng `AutoFitSingleLineText` (`UiComponents.kt`).
   - Chip chuyển ngôn ngữ (`🇻🇳 VI` / `🇬🇧 EN`) dùng `Modifier.width(IntrinsicSize.Max)` và `heightIn(min = 28.dp)` để không bị tràn chiều ngang ở màn hình `320dp` hoặc cỡ chữ hệ thống `1.3x`.
3. **Danh sách chọn nhiều phần tử trong hộp thoại:**
   - Sử dụng `FlowRow` kết hợp `verticalScroll(rememberScrollState())` (đã áp dụng cho `AddFundContributionDialog` trong `FundScreen.kt` và `ExchangeRatesDialog` trong `MembersAndSettingsScreen.kt`) để đảm bảo hiển thị đầy đủ tên mọi thành viên / mọi loại tiền tệ mà không bị cắt mất khi vượt chiều ngang màn hình.
4. **Khả năng kiểm thử & điều hướng quay lại:**
   - Gắn `Modifier.testTag("snake_case_name")` cho các thành phần tương tác chính.
   - Mọi màn hình phụ hoặc hộp thoại tùy chỉnh đều cài `BackHandler` để đóng/quay lại mượt mà.
