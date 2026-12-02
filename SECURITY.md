# Chính Sách Bảo Mật (Security Policy) - TripFinance

Dự án **TripFinance** áp dụng các biện pháp bảo vệ dữ liệu kỹ thuật minh bạch, thực tế và chặt chẽ nhằm bảo vệ thông tin quản lý tài chính của người dùng trên nền tảng Android.

- **Mã gói ứng dụng (Application ID):** `com.hiepnguyen.tripfinance.oddnis`
- **Phiên bản hiện tại:** `27.0`
- **Quyền mạng:** Không khai báo quyền `android.permission.INTERNET`.

---

## 1. Phạm Vi Dữ Liệu & Ranh Giới Nghiệp Vụ Tài Chính

- **Phạm vi tính năng:** TripFinance là công cụ ghi chép chi tiêu, tính toán phân bổ chi phí, theo dõi quỹ chung đoàn và đưa ra **gợi ý chuyển khoản bù trừ công nợ nội bộ**.
- **Giới hạn an toàn:**
  - Ứng dụng **KHÔNG** lưu trữ, không yêu cầu nhập và không xuất bất kỳ số tài khoản ngân hàng, thông tin thẻ hay thông tin ngân hàng nào của các thành viên.
  - Ứng dụng **KHÔNG** tạo mã QR chuyển khoản ngân hàng hay ví điện tử.
  - Ứng dụng **KHÔNG** thực hiện, không kết nối và không xử lý bất kỳ giao dịch tiền tệ/thanh toán nào. Mọi giao dịch chuyển khoản do các thành viên tự thực hiện ngoài ứng dụng qua các ứng dụng ngân hàng riêng biệt.

---

## 2. Lưu Trữ Dữ Liệu An Toàn & Mã Hóa Cục Bộ (SQLCipher AES-256)

- **Mã Hóa CSDL Cấp Trang (Database Encryption at Rest):**
  - Toàn bộ cơ sở dữ liệu Room SQLite (`trip_finance_database`), bao gồm các bản ghi chi tiêu, phân bổ, quỹ đoàn, nhật ký kiểm toán và gợi ý chuyển khoản, được mã hóa cấp trang bằng thư viện **SQLCipher** tiêu chuẩn AES-256 (`net.zetetic:sqlcipher-android:4.6.1`).
  - **Tương thích trang nhớ 16 KB (Android 15+ / TargetSdk = 36):** Các thư viện liên kết động native (`.so`) của SQLCipher được biên dịch với căn chỉnh ELF 16 KB (16,384 bytes), đảm bảo tương thích ổn định khi vận hành trên Android 15/16 và các thiết bị phần cứng hỗ trợ kích thước trang bộ nhớ 16 KB.
- **Quản Lý Khóa (Android KeyStore):**
  - Khóa mã hóa 256-bit được sinh ngẫu nhiên bảo mật bằng `SecureRandom`, được bảo vệ qua thuật toán `AES/GCM/NoPadding` và quản lý trong **Android KeyStore (được bảo vệ bằng phần cứng TEE/StrongBox trên thiết bị hỗ trợ)**.
- **Kiến Trúc Thất Bại An Toàn (Fail-Closed Architecture):**
  - Không cho phép cơ chế fallback mở CSDL dạng văn bản thô (Plaintext). Nếu SQLCipher hoặc KeyStore không thể nạp hoặc giải mã khóa, ứng dụng từ chối mở CSDL và thông báo lỗi rõ ràng, ngăn ngừa rò rỉ dữ liệu chưa mã hóa ra bộ nhớ flash.

---

## 3. Vận Hành Ngoại Tuyến (Không Khai Báo Quyền INTERNET)

- **Không Khai Báo Quyền INTERNET:**
  - Ứng dụng không khai báo quyền `android.permission.INTERNET` trong `AndroidManifest.xml` và không tích hợp SDK theo dõi hay máy chủ từ xa. Dữ liệu chỉ rời khỏi thiết bị khi người dùng chủ động xuất tệp báo cáo/sao lưu và gửi qua ứng dụng khác.
- **Phân Tích Chi Tiêu Cục Bộ (`LocalSpendingAdvisor`):**
  - Toàn bộ quá trình phân tích danh mục chi tiêu, đánh giá tỷ trọng và tính toán số dư quỹ đoàn được thực hiện 100% trên thiết bị qua thuật toán nội bộ.

---

## 4. Cơ Chế Chống Chèn Công Thức Khi Xuất Tệp Excel (.xlsx)

Khi xuất báo cáo tài chính sang định dạng Microsoft Excel (`.xlsx`), ứng dụng triển khai cơ chế chống tấn công tiêm công thức (Formula Injection / Spreadsheet Injection) trong bộ tạo tệp OpenXML độc lập (`XlsxWriter`):

### 4.1. Nguy cơ an ninh (Threat Model)
Tấn công Formula Injection xảy ra khi dữ liệu người dùng nhập (như tên chuyến đi, tiêu đề khoản chi, tên thành viên, ghi chú) bắt đầu bằng các ký tự có thể kích hoạt diễn giải công thức (`=`, `+`, `-`, `@`, `\t` tab, `\r` CR). Khi nội dung này bị diễn giải thành công thức trong các ứng dụng bảng tính (Microsoft Excel, LibreOffice Calc, Google Sheets) hoặc khi được sao chép/chuyển đổi sang định dạng khác như CSV, trình đọc bảng tính có thể thực thi hàm truy xuất dữ liệu ngoài hoặc lệnh DDE (Dynamic Data Exchange).

### 4.2. Cơ chế phòng vệ trong `XlsxWriter`:
1. **Bảo vệ chính — Ghi ô văn bản dạng `inlineStr` (chuỗi thuần):**
   Mọi ô văn bản (`CellValue.Text`) đều được ghi tường minh dưới dạng chuỗi nội tuyến `<c r="..." t="inlineStr"><is><t xml:space="preserve">...</t></is></c>`, hoàn toàn không sinh thẻ công thức `<f>...</f>`. Đây là lớp bảo vệ chính đảm bảo phần mềm bảng tính chỉ coi nội dung ô là chuỗi văn bản thuần túy và không tự động thực thi công thức khi mở tệp `.xlsx`.

2. **Lớp phòng vệ bổ sung — Tiền tố dấu nháy đơn `'` (Defense-in-Depth):**
   Trong hàm `sanitizeTextForXml()`, trước khi mã hóa XML cho ô văn bản, ứng dụng kiểm tra ký tự đầu chuỗi (bao gồm cả ký tự tab `\t` và CR `\r`):
   ```kotlin
   // 1. Chống Formula Injection (kể cả bắt đầu bằng tab hoặc CR)
   val formulaSafe = if (input.startsWith("=") || input.startsWith("+") ||
       input.startsWith("-") || input.startsWith("@") ||
       input.startsWith("\t") || input.startsWith("\r")
   ) {
       "'$input"
   } else {
       input
   }

   // 2. Escape XML và loại bỏ ký tự điều khiển
   return escapeXml(formulaSafe)
   ```
   Tiền tố `'` này chỉ là **lớp phòng vệ thêm** (phòng trường hợp dữ liệu sau đó được sao chép hoặc chuyển sang CSV/công cụ xử lý khác có tự diễn giải công thức). Lưu ý rằng vì ô được lưu dưới dạng `inlineStr` thay vì nhập tay qua thanh công thức, dấu nháy đơn `'` sẽ **hiển thị nguyên văn** trong nội dung ô.

3. **Phân tách kiểu dữ liệu số nguyên thủy (Native Numeric Types):**
   Các ô chứa số tiền (tiền VND, số tiền thập phân ngoại tệ, tỷ giá, số lượng thành viên, số thứ tự) được lưu trữ dưới dạng phần tử số học `<v>...</v>` với thuộc tính kiểu số và `numFmtId` riêng biệt (`#,##0` hoặc `#,##0.00`), hoàn toàn không ghép chuỗi dạng công thức.

4. **Mã hóa thực thể XML 1.0 (XML Entity Encoding):**
   Toàn bộ văn bản ô được mã hóa qua hàm `escapeXml()` để chuyển đổi 5 ký tự đặc biệt theo chuẩn XML:
   - `&` ➔ `&amp;`
   - `<` ➔ `&lt;`
   - `>` ➔ `&gt;`
   - `"` ➔ `&quot;`
   - `'` ➔ `&apos;`
   Đồng thời, hàm chủ động loại bỏ các ký tự điều khiển không hợp lệ trong đặc tả XML 1.0 (ví dụ `\u0000..\u0008`, `\u000B`, `\u000C`, `\u000E..\u001F`) nhằm ngăn ngừa lỗi hỏng cấu trúc tệp (XML Parsing Failure).

5. **Chuẩn hóa tên Sheet an toàn (`sanitizeSheetName`):**
   Tên các trang tính được giới hạn tối đa 31 ký tự, thay thế các ký tự cấm của định dạng Excel (`:`, `\`, `/`, `?`, `*`, `[`, `]`) thành dấu gạch dưới `_`, và tự động đánh số phân biệt nếu có tên trùng lặp.

---

## 5. Toàn Vẹn Dữ Liệu & Ràng Buộc Khóa Sổ

- **Kiểm Tra Ràng Buộc Đa Đoàn (Cross-Trip Validation):**
  - Hệ thống kiểm tra nghiêm ngặt ở cả tầng Repository và tầng cơ sở dữ liệu (SQLite Triggers) để đảm bảo người chi, người tạo, người nộp quỹ và các thành viên cùng chịu chi trong một khoản chi phải thuộc cùng một chuyến đi (`tripId`).
- **Niêm Phong Sổ Cái (Settlement Freezing):**
  - Khi chuyến đi được khóa sổ (`isSettled = 1`), hệ thống SQLite triggers và tầng Repository chặn việc sửa hoặc xóa các khoản chi, phân bổ, quỹ chung, tỷ giá hoặc thông tin chuyến đi.
  - Riêng với bảng gợi ý chuyển khoản (`settlement_transfers`), thao tác đánh dấu **"Đã chuyển"** chỉ được phép thực hiện khi đoàn đã khóa sổ và luôn lưu kèm `completedAmount` khớp với số tiền gợi ý tại thời điểm đánh dấu. Trigger `trg_prevent_settlement_transfer_update_when_settled` chỉ cho phép cập nhật các trường `isCompleted`, `completedAmount` và `updatedAt`, đồng thời chặn tuyệt đối mọi hành vi sửa đổi `amount`, `fromMemberId`, `toMemberId`, `transferNote`, `tripId` hoặc xóa bản ghi.
  - Các bước di trú CSDL Room không phá hủy dữ liệu (lên tới phiên bản schema `v8`) đều khôi phục đầy đủ toàn bộ ràng buộc và trigger khóa sổ sau khi hoàn tất.
- **Thuật Toán Quyết Toán Phi Trạng Thái & Chính Xác Đơn Vị Tiền Tệ:**
  - Logic tính toán số dư và bù trừ nợ được đóng gói trong đối tượng bất biến `SettlementCalculationResult`, đảm bảo an toàn khi xử lý đồng thời đa luồng.
  - Tính toán lưu trữ theo đơn vị nhỏ nhất (`minor units`: bội số `1` cho `VND`, `THB`, `JPY`, `CNY`, `KRW`, `IDR` và bội số `100` cho tiền tệ 2 chữ số thập phân) kết hợp thuật toán chia đều / Hamilton Largest-Remainder đảm bảo tổng số dư thành viên luôn cân bằng tuyệt đối với quỹ còn lại và sai lệch tối đa 1 đơn vị nhỏ nhất.

---

## 6. Chính Sách Sao Lưu & Ngăn Ngừa Rò Rỉ Dữ Liệu

- **Vô Hiệu Hóa Sao Lưu Tự Động Của Hệ Điều Hành (`android:allowBackup="false"`):**
  - Ngăn hệ điều hành Android tự động sao lưu dữ liệu ứng dụng lên các dịch vụ đám mây (Auto Backup) và tắt cơ chế `adb backup` truyền thống.
- **Quy Tắc Trích Xuất Dữ Liệu (`data_extraction_rules.xml` & `backup_rules.xml`):**
  - Loại trừ toàn bộ thư mục CSDL (`<exclude domain="database" path="."/>`) và `sharedpref` (`<exclude domain="sharedpref" path="."/>`) khỏi các cơ chế sao lưu đám mây (`cloud-backup`) và chuyển dữ liệu giữa thiết bị (`device-transfer`) của Android. Lưu ý: cấu hình này không ngăn truy cập qua ADB trên bản dựng debug hoặc thiết bị đã root.
- **Sao Lưu Mã Hóa Tùy Chọn:**
  - Khi xuất tệp sao lưu JSON, người dùng có thể đặt mật khẩu mã hóa. Ứng dụng sử dụng thuật toán AES-GCM với hàm dẫn xuất khóa PBKDF2 (600.000 vòng lặp HMAC-SHA256 theo khuyến nghị bảo mật).

---

## 7. Mô Hình Đe Dọa & Giới Hạn (Threat Model & Limitations)

Các biện pháp bảo mật của TripFinance tập trung bảo vệ dữ liệu lưu trữ tĩnh (data-at-rest) trong sandbox ứng dụng trên thiết bị Android chuẩn. Người dùng và quản trị viên cần lưu ý rõ các giới hạn sau:

- **Không có khóa ứng dụng riêng (App Lock):** Ứng dụng hiện chưa có màn hình khóa bằng mã PIN, mật khẩu hoặc sinh trắc học riêng. Quyền truy cập vào ứng dụng phụ thuộc vào cơ chế khóa màn hình của thiết bị.
- **Sao lưu JSON không mã hóa là tùy chọn:** Khi xuất sao lưu mà không đặt mật khẩu, tệp JSON được tạo ở dạng văn bản rõ (plaintext) để thuận tiện đối chiếu/chuyển đổi theo nhu cầu người dùng. Người dùng cần tự bảo quản an toàn các tệp này hoặc bật tùy chọn đặt mật khẩu mã hóa AES-GCM.
- **Không bảo vệ khi thiết bị đã mở khóa:** Nếu người khác sử dụng trực tiếp thiết bị khi màn hình đã được mở khóa, họ có thể mở ứng dụng và xem hoặc chỉnh sửa dữ liệu chuyến đi.
- **Thiết bị đã root hoặc hệ điều hành bị xâm nhập:** Trên thiết bị đã root, mở khóa bootloader, cài đặt mã độc có quyền hệ thống hoặc bản dựng `debuggable`, kẻ tấn công có đặc quyền có thể đọc bộ nhớ tiến trình hoặc trích xuất dữ liệu trong lúc ứng dụng đang hoạt động. Mã hóa SQLCipher và Android KeyStore không thể đảm bảo an toàn trước kẻ tấn công đã kiểm soát toàn quyền hệ điều hành.

---

## 8. Phiên Bản Được Hỗ Trợ (Supported Versions)

| Phiên bản | Trạng thái hỗ trợ cập nhật bảo mật |
| :--- | :--- |
| **27.0 (Hiện tại)** | :white_check_mark: Được hỗ trợ đầy đủ |
| < 27.0 | :x: Không còn hỗ trợ |

---

## 9. Quy Trình Báo Cáo Lỗ Hổng Bảo Mật (Vulnerability Disclosure)

Nếu bạn phát hiện vấn đề bảo mật hoặc rủi ro tiềm ẩn trong ứng dụng:
1. **Không mở Issue công khai** trên diễn đàn hoặc kho lưu trữ công cộng.
2. **Gửi thông tin chi tiết** kèm theo bằng chứng chứng minh (PoC) qua email bảo mật của dự án.
3. Dự án **nỗ lực phản hồi sớm**, xem xét đánh giá vấn đề và phát hành bản cập nhật khắc phục trong thời gian phù hợp tùy theo mức độ nghiêm trọng.

- **Email liên hệ bảo mật:** `nguyenhonghiepbk1@gmail.com`
