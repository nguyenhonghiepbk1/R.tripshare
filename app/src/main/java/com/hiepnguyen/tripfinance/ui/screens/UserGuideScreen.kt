package com.hiepnguyen.tripfinance.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hiepnguyen.tripfinance.ui.locale.AppLanguage
import com.hiepnguyen.tripfinance.ui.locale.AppStrings
import com.hiepnguyen.tripfinance.ui.locale.LocalAppLanguage
import com.hiepnguyen.tripfinance.ui.theme.*

enum class GuideCategory(
    val icon: ImageVector
) {
    ALL(Icons.Filled.Apps),
    GETTING_STARTED(Icons.Filled.RocketLaunch),
    TRIP_MGMT(Icons.Filled.FlightTakeoff),
    EXPENSES(Icons.Filled.ReceiptLong),
    FUND(Icons.Filled.Savings),
    SETTLEMENT(Icons.Filled.Payments),
    EXCHANGE_RATE(Icons.Filled.CurrencyExchange),
    EXPORT(Icons.Filled.FileDownload),
    PRIVACY(Icons.Filled.Shield),
    FAQ(Icons.Filled.HelpOutline)
}

data class GuideItem(
    val id: String,
    val category: GuideCategory,
    val titleVi: String,
    val titleEn: String,
    val summaryVi: String,
    val summaryEn: String,
    val stepsVi: List<String>,
    val stepsEn: List<String>,
    val tipsVi: String? = null,
    val tipsEn: String? = null,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserGuideScreen(
    lang: AppLanguage = LocalAppLanguage.current,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val uriHandler = LocalUriHandler.current
    var selectedCategory by remember { mutableStateOf(GuideCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedItemIds by remember { mutableStateOf(setOf<String>("quick_start_flow", "expense_add_guide")) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val guideItems = remember {
        listOf(
            GuideItem(
                id = "quick_start_flow",
                category = GuideCategory.GETTING_STARTED,
                titleVi = "1. Quy trình 4 bước quản lý tài chính đoàn",
                titleEn = "1. 4-Step Group Finance Management Workflow",
                summaryVi = "Toàn bộ chu trình từ khi bắt đầu chuyến đi đến khi thanh toán dứt điểm công nợ.",
                summaryEn = "Complete lifecycle from trip kickoff to final debt settlement.",
                stepsVi = listOf(
                    "Bước 1: Tạo đoàn công tác mới trên thiết bị của bạn.",
                    "Bước 2: Cài đặt danh sách thành viên và phân vai trò (Trưởng đoàn, Thủ quỹ, Thành viên).",
                    "Bước 3: Thu quỹ đoàn đầu chuyến (nếu có) và liên tục ghi lại mọi khoản chi tiêu phát sinh trong chuyến đi.",
                    "Bước 4: Vào tab 'Quyết toán' vào cuối chuyến, hệ thống tự tính bù trừ tối ưu min-transfers và thanh toán bù trừ là xong!"
                ),
                stepsEn = listOf(
                    "Step 1: Create a new trip on your device.",
                    "Step 2: Setup member roster and assign roles (Leader, Treasurer, Member).",
                    "Step 3: Collect group fund up-front (if applicable) and log all trip expenses as they occur.",
                    "Step 4: Navigate to 'Settlement' tab at the end of the trip to view optimal min-transfers & clear all debts!"
                ),
                tipsVi = "Mẹo: Mọi khoản chi tiêu đều có thể nhập ngoại tệ (USD, EUR, JPY...), ứng dụng tự động quy đổi VND theo tỷ giá đã cấu hình.",
                tipsEn = "Tip: You can log expenses in foreign currencies (USD, EUR, JPY...); the app converts to VND automatically.",
                icon = Icons.Filled.AutoAwesome
            ),
            GuideItem(
                id = "trip_create_join",
                category = GuideCategory.TRIP_MGMT,
                titleVi = "2. Tạo đoàn mới và Quản lý danh sách thành viên",
                titleEn = "2. Create a Trip & Manage Member Roster",
                summaryVi = "Cách khởi tạo chuyến đi và phân bổ người tham gia trên thiết bị.",
                summaryEn = "How to initialize trips and configure member details locally.",
                stepsVi = listOf(
                    "Tại màn hình Tổng quan (Dashboard), bấm vào khung chọn đoàn xổ xuống và chọn '+ Tạo đoàn công tác mới'.",
                    "Điền Tên đoàn (VD: 'Công tác Đà Nẵng 2026'), Mô tả và thông tin Trưởng đoàn/Thủ quỹ.",
                    "Thêm danh sách các thành viên tham gia chuyến đi tại tab 'Thành viên'."
                ),
                stepsEn = listOf(
                    "On Dashboard, tap the trip dropdown selector and pick '+ Create New Trip'.",
                    "Fill in Trip Title (e.g. 'Da Nang Business Trip 2026'), Description, and Leader/Treasurer name.",
                    "Add participating members easily under the 'Members' tab."
                ),
                tipsVi = "Bạn có thể tạo và quản lý song song nhiều đoàn công tác khác nhau trực tiếp trên máy.",
                tipsEn = "You can create and manage multiple business trips directly on your device.",
                icon = Icons.Filled.FlightTakeoff
            ),
            GuideItem(
                id = "switch_trip_guide",
                category = GuideCategory.TRIP_MGMT,
                titleVi = "3. Chuyển đổi giữa nhiều đoàn công tác",
                titleEn = "3. Switching Between Multiple Trips",
                summaryVi = "Quản lý song song nhiều chuyến đi hoặc các đoàn công tác trong quá khứ.",
                summaryEn = "Manage parallel or past trips seamlessly.",
                stepsVi = listOf(
                    "Ngay đầu màn hình Tổng quan (Dashboard), bạn sẽ thấy nút chọn 'ĐOÀN CÔNG TÁC ĐANG CHỌN' có mũi tên xổ xuống.",
                    "Chạm vào thanh này để mở danh sách toàn bộ các đoàn công tác bạn đã tạo.",
                    "Chạm vào đoàn bạn muốn chuyển sang: toàn bộ số liệu thu chi, quỹ, số dư thành viên sẽ lập tức chuyển đổi tức thì.",
                    "Bạn cũng có thể sửa thông tin hoặc xóa đoàn cũ ở phần danh sách đoàn phía dưới."
                ),
                stepsEn = listOf(
                    "At the top of the Dashboard, tap the 'SELECTED TRIP' card with the dropdown arrow.",
                    "The dropdown lists all trips you have created.",
                    "Tap on any trip to instantly switch all dashboards, expenses, fund, and balances.",
                    "You can also edit or delete past trips from the trip management list below."
                ),
                tipsVi = "Dữ liệu của từng đoàn được lưu trữ độc lập và an toàn, không bị lẫn lộn.",
                tipsEn = "Each trip's data is isolated and safely preserved.",
                icon = Icons.Filled.SwapHoriz
            ),
            GuideItem(
                id = "expense_add_guide",
                category = GuideCategory.EXPENSES,
                titleVi = "4. Ghi nhận Khoản Chi & Các cách Chia Tiền",
                titleEn = "4. Recording Expenses & Split Methods",
                summaryVi = "Hỗ trợ chi từ Quỹ hoặc Thành viên chi hộ, chia đều hoặc chia theo suất tùy chỉnh.",
                summaryEn = "Supports Fund-paid vs Member-paid, split equally or custom shares.",
                stepsVi = listOf(
                    "Bấm nút '+ Thêm Chi' (hoặc nút + nổi tròn tại tab Chi Tiêu).",
                    "Nhập tên khoản chi (VD: 'Ăn tối hải sản', 'Taxi ra sân bay') và chọn Danh mục phù hợp.",
                    "Chọn Người trả tiền: 'Trích từ Quỹ Đoàn' (nếu lấy từ quỹ chung) HOẶC chọn Tên thành viên đứng ra chi trả hộ.",
                    "Nhập Số tiền và Loại tiền tệ (VND, USD, EUR, JPY, KRW, THB, SGD, CNY, GBP, AUD, IDR).",
                    "Chọn Cách phân bổ chi phí: 'Chia đều cho tất cả', 'Chia đều cho người được chọn', 'Theo tỷ lệ %' hoặc 'Tùy chỉnh số tiền'. Khi chia đều, chênh lệch giữa các thành viên không quá 1 đơn vị (tiền tròn đồng) hoặc 0,01 (tiền 2 số thập phân).",
                    "Bấm 'Lưu Khoản Chi'. Hệ thống tự động ghi nhận và cập nhật lại số dư công nợ của mọi người!"
                ),
                stepsEn = listOf(
                    "Tap '+ Add Expense' (or the floating action button in Expenses tab).",
                    "Enter expense title (e.g. 'Team Dinner', 'Airport Taxi') and pick a category.",
                    "Choose Payer: 'Paid from Group Fund' OR select the specific member who paid on behalf.",
                    "Enter Amount and Currency (VND, USD, EUR, JPY, KRW, THB, SGD, CNY, GBP, AUD, IDR).",
                    "Choose Split Method: 'Equal to all', 'Selected participants', 'By ratio %', or 'Custom amounts'. Equal splits guarantee members differ by at most 1 unit (zero-decimal currencies) or 0,01 (2-decimal currencies).",
                    "Tap 'Save Expense'. Balances update automatically in real time!"
                ),
                tipsVi = "Khi chọn 'Chia cho người được chọn', bạn có thể tích/bỏ tích tên ai tham gia bữa ăn/chuyến đi đó để chia công bằng tuyệt đối.",
                tipsEn = "With custom selection, uncheck anyone who didn't participate so they are not charged.",
                icon = Icons.Filled.ReceiptLong
            ),
            GuideItem(
                id = "fund_mgmt_guide",
                category = GuideCategory.FUND,
                titleVi = "5. Thu & Quản Lý Quỹ Đoàn",
                titleEn = "5. Collecting & Managing Group Fund",
                summaryVi = "Theo dõi tiền quỹ nộp vào, tiến độ thu quỹ và các khoản chi trực tiếp từ quỹ.",
                summaryEn = "Track contributions, collection progress, and fund withdrawals.",
                stepsVi = listOf(
                    "Vào tab 'Quỹ đoàn' hoặc bấm 'Nộp Quỹ' tại Dashboard.",
                    "Bấm '+ Ghi nhận nộp quỹ' khi có thành viên chuyển tiền hoặc đưa tiền mặt cho thủ quỹ.",
                    "Chọn Tên đầy đủ của thành viên nộp (danh sách tự động xuống dòng để hiển thị đủ mọi thành viên trong đoàn đông người), nhập Số tiền nộp và ghi chú.",
                    "Màn hình Quỹ hiển thị rõ ràng: Tổng tiền đã thu, Tổng đã chi từ quỹ, và Số dư quỹ khả dụng còn lại.",
                    "Khi thêm chi tiêu, chỉ cần chọn người chi là 'Quỹ đoàn' thì tiền sẽ tự động trừ vào quỹ này."
                ),
                stepsEn = listOf(
                    "Go to 'Group Fund' tab or tap 'Add Fund' from Dashboard.",
                    "Tap '+ Record Contribution' when a member pays cash or transfers fund money to treasurer.",
                    "Select the contributor's full name (names wrap across multiple lines so every member in large groups is visible), enter contribution amount, and add a memo.",
                    "The Fund screen displays: Total Collected, Total Disbursed, and Current Available Balance.",
                    "When adding an expense, selecting 'Group Fund' automatically deducts from this pool."
                ),
                tipsVi = "Tiền quỹ giúp đoàn chi tiêu các khoản chung nhanh chóng mà không cần từng người phải ứng tiền túi nhiều lần.",
                tipsEn = "A group fund minimizes individual out-of-pocket payments during group activities.",
                icon = Icons.Filled.Savings
            ),
            GuideItem(
                id = "settlement_algorithm_guide",
                category = GuideCategory.SETTLEMENT,
                titleVi = "6. Quyết Toán Bù Trừ Công Nợ Tối Ưu",
                titleEn = "6. Optimal Debt Settlement",
                summaryVi = "Thuật toán rút gọn số giao dịch (Min-Transfers) giúp thanh toán bù trừ công nợ nhanh chóng.",
                summaryEn = "Debt simplification algorithm to settle group balances with minimal transactions.",
                stepsVi = listOf(
                    "Khi kết thúc chuyến đi hoặc hết đợt công tác, mở tab 'Quyết toán'.",
                    "Hệ thống tự động phân tích: Ai chi nhiều hơn mức phải chịu sẽ 'Cần nhận lại', ai chi ít hơn sẽ 'Cần đóng thêm'.",
                    "Thuật toán Tối Ưu Hóa Giao Dịch tự động tính toán số lượt bù trừ ít nhất (Ví dụ 10 người chỉ cần 3-4 giao dịch bù trừ là xong nợ).",
                    "Chạm vào từng khoản bù trừ để xem chi tiết số tiền và nội dung thanh toán chuẩn đối soát.",
                    "Lưu ý quan trọng: Ứng dụng chỉ gợi ý phương án bù trừ tối ưu, không thực hiện giao dịch tài chính hoặc chuyển khoản ngân hàng.",
                    "Bấm 'Chốt quyết toán / Khóa sổ' để cố định số liệu, sau đó đánh dấu ô 'Đã chuyển' trên từng gợi ý đã thanh toán. Dấu 'Đã chuyển' gắn với đúng số tiền gợi ý — nếu mở khóa sửa số liệu làm số tiền thay đổi, ứng dụng sẽ tự động đặt lại trạng thái chưa chuyển và cảnh báo rõ ràng."
                ),
                stepsEn = listOf(
                    "At the end of the trip, switch to 'Settlement' tab.",
                    "The app calculates net balances: who paid more receives refund, who paid less settles the difference.",
                    "The Min-Transfers Algorithm condenses complex group debts into the minimal number of direct settlements.",
                    "Tap any settlement item to view amount and standardized memo details.",
                    "Important Note: The app only provides optimal settlement suggestions and does not execute financial transactions.",
                    "Tap 'Finalize Settlement' to lock the ledger first, then check 'Transferred' on each completed suggestion. Each checkmark is bound to the exact suggested amount—if reopening and editing changes the amount, it automatically resets to pending with a clear notice."
                ),
                tipsVi = "Ứng dụng chỉ gợi ý, không thực hiện giao dịch. Khóa sổ trước khi đánh dấu 'Đã chuyển' giúp đối soát minh bạch và tránh sai lệch số tiền.",
                tipsEn = "The app only provides suggestions and does not execute transactions. Locking the ledger before marking 'Transferred' prevents amount mismatches.",
                icon = Icons.Filled.AccountBalance
            ),
            GuideItem(
                id = "currency_rates_guide",
                category = GuideCategory.EXCHANGE_RATE,
                titleVi = "7. Tỷ Giá Ngoại Tệ (11 loại tiền & Làm tròn chuẩn)",
                titleEn = "7. Multi-Currency (11 Currencies) & Custom Exchange Rates",
                summaryVi = "Hỗ trợ công tác nước ngoài thuận tiện, cài sẵn tỷ giá và chuẩn hóa làm tròn theo loại tiền.",
                summaryEn = "Ideal for overseas trips with preloaded rates and currency-aware rounding.",
                stepsVi = listOf(
                    "Vào tab 'Thành viên' (Settings), cuộn xuống phần 'Bảng Tỷ Giá Quy Đổi Ngoại Tệ'.",
                    "Ứng dụng hỗ trợ 11 loại tiền tệ với tỷ giá mặc định chỉ mang tính tham khảo: VND, USD, EUR, JPY, KRW, THB, SGD, CNY, GBP, AUD và IDR (Rupiah Indonesia). Người dùng nên tự cập nhật theo tỷ giá thực tế của chuyến đi.",
                    "Quy tắc định dạng & làm tròn theo kiểu Pháp: chỉ dùng dấu phẩy (,) phân cách phần nguyên và phần thập phân (VD: 12,50 hoặc 1,08), dùng khoảng trắng cho hàng nghìn (VD: 1 500). VND, THB, JPY, CNY, KRW, IDR làm tròn đến đơn vị đồng; các ngoại tệ khác làm tròn 2 chữ số sau dấu phẩy.",
                    "Bạn có thể nhấn nút 'Sửa' để chọn bất kỳ loại tiền nào và cập nhật tỷ giá thực tế theo biên lai đổi tiền hoặc thẻ tín dụng."
                ),
                stepsEn = listOf(
                    "Go to 'Members & Settings' tab and scroll to 'Currency Exchange Rates'.",
                    "Supports 11 currencies with reference-only default rates: VND, USD, EUR, JPY, KRW, THB, SGD, CNY, GBP, AUD, and IDR (Indonesian Rupiah). Please update rates to match your actual trip exchange rates.",
                    "French number & rounding rules: use only a comma (,) as the decimal separator (e.g. 12,50 or 1,08) and spaces for thousands (e.g. 1 500). VND, THB, JPY, CNY, KRW, and IDR round to whole units; other currencies round to 2 decimal places.",
                    "Tap 'Edit' to pick any currency and adjust the rate according to your actual exchange receipt or credit card statement."
                ),
                tipsVi = "Bạn có thể gõ đè tỷ giá trực tiếp ngay trong bảng nhập chi tiêu nếu một giao dịch có tỷ giá riêng.",
                tipsEn = "You can also override the exchange rate directly on individual expense entries.",
                icon = Icons.Filled.CurrencyExchange
            ),
            GuideItem(
                id = "export_report_guide",
                category = GuideCategory.EXPORT,
                titleVi = "8. Xuất Báo Cáo Tài Chính Excel (.xlsx) & PDF Chuẩn In",
                titleEn = "8. Export Reports: Excel (.xlsx) & Print-Ready PDF",
                summaryVi = "Xuất file bảng kê Excel (.xlsx) chuyên nghiệp và báo cáo PDF chuẩn in phục vụ quyết toán minh bạch.",
                summaryEn = "Export professional Excel (.xlsx) workbooks and print-ready PDF reports for transparent reimbursement.",
                stepsVi = listOf(
                    "Tại Dashboard hoặc tab Quyết toán, bấm nút 'Báo Cáo' / biểu tượng Tài liệu trên thanh tiêu đề.",
                    "Chọn định dạng xuất mong muốn: Bảng kê chi tiết Excel (.xlsx), PDF chuẩn in, hoặc Báo cáo văn bản tóm tắt.",
                    "Tùy chọn loại báo cáo: Quyết toán toàn diện, Nhật ký chi tiêu & nguồn quỹ, Danh sách gợi ý chuyển khoản bù trừ, hoặc Báo cáo theo từng thành viên.",
                    "File Excel (.xlsx) được tạo chuẩn OpenXML gồm 5 sheet chi tiết: Tổng quan, Chi tiêu, Theo thành viên, Quỹ chung, Gợi ý chuyển khoản.",
                    "Bấm 'Xuất & Gửi File Excel', 'Xuất & Gửi File PDF', hoặc 'Sao chép văn bản' để chia sẻ qua Zalo, Messenger, Email hoặc mở bằng Microsoft Excel."
                ),
                stepsEn = listOf(
                    "From Dashboard or Settlement tab, tap 'Report' / Document icon on the top bar.",
                    "Choose desired format: Detailed Excel (.xlsx) workbook, Print-Ready PDF, or Text summary report.",
                    "Select report type: Full Settlement, Expense & Fund Ledger, Transfer Settlement Instructions, or Member Breakdown.",
                    "The generated Excel (.xlsx) workbook features 5 formatted sheets: Overview, Expenses, By Member, Group Fund, and Suggested Transfers.",
                    "Tap 'Export & Share Excel', 'Export & Share PDF', or 'Copy Text' to share via messaging apps, Email, or open directly in Microsoft Excel."
                ),
                tipsVi = "Báo cáo Excel (.xlsx) và PDF được tạo 100% trên thiết bị ngoại tuyến, số liệu khớp hoàn toàn với sổ quỹ và không chứa bất kỳ thông tin nhạy cảm nào.",
                tipsEn = "Excel (.xlsx) and PDF reports are generated 100% locally offline, matching group ledgers perfectly without any sensitive data.",
                icon = Icons.Filled.Description
            ),
            GuideItem(
                id = "offline_sync_faq",
                category = GuideCategory.FAQ,
                titleVi = "9. Ứng dụng hoạt động Offline & Bảo mật dữ liệu",
                titleEn = "9. Pure Offline Operation & Data Privacy",
                summaryVi = "Ứng dụng hoạt động 100% ngoại tuyến với cơ sở dữ liệu nội bộ SQLite Room.",
                summaryEn = "100% Offline functionality backed by local SQLite Room database.",
                stepsVi = listOf(
                    "Ứng dụng hoàn toàn không yêu cầu kết nối mạng hay đăng ký tài khoản.",
                    "Khi bạn ở trên máy bay, vùng không có sóng hoặc công tác nước ngoài, toàn bộ tính năng thêm chi tiêu, nộp quỹ, đổi tỷ giá, quyết toán bù trừ và xuất báo cáo hoạt động trơn tru 100%.",
                    "Tất cả dữ liệu thu chi được lưu an toàn tuyệt đối trong bộ nhớ máy của bạn.",
                    "Để chia sẻ báo cáo cho đoàn, bạn chỉ cần dùng chức năng Xuất báo cáo Excel (.xlsx), PDF hoặc sao chép văn bản gửi qua Zalo/Email."
                ),
                stepsEn = listOf(
                    "The app requires no internet connection or user accounts.",
                    "On airplanes, remote areas, or overseas trips, all features including expense tracking, fund management, debt settlement, and reporting work 100% offline.",
                    "All financial data is securely stored locally on your device.",
                    "To share reports with your team, use the Export Excel (.xlsx), PDF or Copy Summary Report feature."
                ),
                tipsVi = "Bảo mật tuyệt đối, không thu thập thông tin và không lo mất dữ liệu hay lỗi mạng.",
                tipsEn = "Absolute privacy with zero data collection and zero network dependence.",
                icon = Icons.Filled.Shield
            ),
            GuideItem(
                id = "privacy_policy_legal",
                category = GuideCategory.PRIVACY,
                titleVi = "Chính Sách Quyền Riêng Tư & Tuyên Bố Miễn Trừ",
                titleEn = "Privacy Policy & Legal Disclaimers",
                summaryVi = "Cam kết bảo vệ dữ liệu cá nhân theo chuẩn Google Play và tuyên bố miễn trừ trách nhiệm pháp lý.",
                summaryEn = "Google Play data safety compliance, local sandbox isolation, and legal disclaimers.",
                stepsVi = listOf(
                    "1. Lưu trữ cục bộ an toàn: 100% dữ liệu tài chính, danh sách thành viên và các khoản chi được mã hóa và lưu trữ an toàn trong bộ nhớ nội bộ (App Sandbox), không tải lên máy chủ ngoài trái phép.",
                    "2. Quyền riêng tư thông tin tài chính: Mọi thông tin của thành viên chỉ lưu cục bộ trên máy, hoàn toàn không được bán, khai thác hay gửi cho bên thứ ba.",
                    "3. Gợi ý chi tiêu ngoại tuyến: Tính năng phân tích và gợi ý chi tiêu hoạt động 100% cục bộ trên thiết bị, không cần mạng, không gửi dữ liệu ra bên ngoài.",
                    "4. Tính tham khảo: Các gợi ý và phân tích tài chính chỉ mang tính tham khảo hỗ trợ Trưởng đoàn và Thủ quỹ đối soát sổ sách.",
                    "5. Tuyên bố miễn trừ giao dịch: Ứng dụng chỉ gợi ý phương án bù trừ tối ưu, không thực hiện giao dịch tài chính hoặc chuyển khoản ngân hàng. Việc thanh toán bù trừ thực tế do người dùng tự thỏa thuận và thực hiện bên ngoài."
                ),
                stepsEn = listOf(
                    "1. Secure Local Storage: 100% financial records, member profiles, and splits are isolated in local App Sandbox, completely offline without external transmission.",
                    "2. Financial Information Privacy: Member information is stored solely on-device and never shared or monetized.",
                    "3. Offline Spending Insights: Spending analysis operates 100% locally on-device with zero network usage and zero external transmission.",
                    "4. Advisory Nature: Financial insights are advisory recommendations to assist the trip organizer and treasurer in bookkeeping.",
                    "5. Transaction Disclaimer: The app only provides settlement suggestions and does not execute financial transactions. Actual balance settlements are handled directly by members outside the app."
                ),
                tipsVi = "Bạn có thể nhấn vào nút 'Xem Chính Sách Công Khai' để đọc bản đầy đủ trên trang web nhà phát triển.",
                tipsEn = "You can tap 'View Online Privacy Policy' to read the full policy hosted on the developer website.",
                icon = Icons.Filled.Policy
            )
        )
    }

    val filteredItems = remember(guideItems, selectedCategory, searchQuery) {
        guideItems.filter { item ->
            val matchCategory = selectedCategory == GuideCategory.ALL || item.category == selectedCategory
            val matchSearch = if (searchQuery.isBlank()) true else {
                val q = searchQuery.trim().lowercase()
                item.titleVi.lowercase().contains(q) ||
                        item.titleEn.lowercase().contains(q) ||
                        item.summaryVi.lowercase().contains(q) ||
                        item.summaryEn.lowercase().contains(q) ||
                        item.stepsVi.any { it.lowercase().contains(q) } ||
                        item.stepsEn.any { it.lowercase().contains(q) }
            }
            matchCategory && matchSearch
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.MenuBook,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = AppStrings.userGuideScreenTitle(lang),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = AppStrings.userGuideScreenSubtitle(lang),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("user_guide_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = AppStrings.backNavCd(lang),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .testTag("user_guide_list"),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 40.dp)
        ) {
            // Hero Banner
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x33FFFFFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Lightbulb,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = AppStrings.welcomeHeroTitle(lang),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = AppStrings.welcomeHeroSubtitle(lang),
                                    fontSize = 12.sp,
                                    color = Color(0xEEFFFFFF)
                                )
                            }
                        }
                    }
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_guide_search_input"),
                    placeholder = {
                        Text(
                            AppStrings.guideSearchPlaceholder(lang),
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xFF64748B))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = if (lang == AppLanguage.VI) "Xóa" else "Clear", tint = Color(0xFF64748B))
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary,
                        unfocusedBorderColor = Color(0xFFE2E8F0)
                    )
                )
            }

            // Category Filter Chips
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(GuideCategory.values(), key = { it.name }) { cat ->
                        val isSelected = selectedCategory == cat
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat },
                            label = {
                                Text(
                                    text = AppStrings.guideCategoryTitle(cat, lang),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    cat.icon,
                                    contentDescription = AppStrings.guideCategoryTitle(cat, lang),
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isSelected) EmeraldPrimary else Color(0xFF64748B)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldPrimaryContainer,
                                selectedLabelColor = EmeraldOnPrimaryContainer
                            )
                        )
                    }
                }
            }

            // Privacy Policy & Public Link Card (Google Play Store Pre-Launch Compliance)
            if (selectedCategory == GuideCategory.ALL || selectedCategory == GuideCategory.PRIVACY) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldPrimaryContainer.copy(alpha = 0.6f)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_policy_banner_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = AppStrings.guidePrivacyBannerTitle(lang),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = EmeraldOnPrimaryContainer
                                    )
                                    Text(
                                        text = AppStrings.guidePrivacyBannerSubtitle(lang),
                                        fontSize = 11.sp,
                                        color = Color(0xFF166534)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = AppStrings.guidePrivacyBannerBody(lang),
                                fontSize = 11.5.sp,
                                color = Color(0xFF1E293B),
                                lineHeight = 16.sp
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        uriHandler.openUri("https://nguyenhonghiepbk1.github.io/tripfinance/privacy-policy.html")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = AppStrings.publicPolicyLinkBtn(lang), modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = AppStrings.publicPolicyLinkBtn(lang),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedButton(
                                    onClick = { showPrivacyDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Description, contentDescription = AppStrings.readPolicyInAppBtn(lang), modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = AppStrings.readPolicyInAppBtn(lang),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // List of Guide Accordion Cards
            if (filteredItems.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Filled.SearchOff,
                                contentDescription = null,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = AppStrings.noMatchingGuideFound(lang),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = AppStrings.searchGuideSuggestionHint(lang),
                                fontSize = 12.sp,
                                color = Color(0xFF64748B),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.id }) { item ->
                    val isExpanded = expandedItemIds.contains(item.id)
                    GuideAccordionCard(
                        item = item,
                        isExpanded = isExpanded,
                        lang = lang,
                        onToggle = {
                            expandedItemIds = if (isExpanded) {
                                expandedItemIds - item.id
                            } else {
                                expandedItemIds + item.id
                            }
                        }
                    )
                }
            }

            // Bottom Quick Help Footer
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF8FAFC),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.SupportAgent,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = AppStrings.needMoreHelpTitle(lang),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = AppStrings.needMoreHelpSubtitle(lang),
                                fontSize = 11.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        PrivacyPolicyDialog(
            lang = lang,
            onDismiss = { showPrivacyDialog = false }
        )
    }
}

@Composable
fun GuideAccordionCard(
    item: GuideItem,
    isExpanded: Boolean,
    lang: AppLanguage = LocalAppLanguage.current,
    onToggle: () -> Unit
) {
    val title = if (lang == AppLanguage.VI) item.titleVi else item.titleEn
    val summary = if (lang == AppLanguage.VI) item.summaryVi else item.summaryEn
    val steps = if (lang == AppLanguage.VI) item.stepsVi else item.stepsEn
    val tips = if (lang == AppLanguage.VI) item.tipsVi else item.tipsEn

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isExpanded) 3.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .testTag("guide_item_${item.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (isExpanded) EmeraldPrimaryContainer else Color(0xFFF1F5F9)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = if (isExpanded) EmeraldPrimary else Color(0xFF475569),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!isExpanded) {
                            Text(
                                text = summary,
                                fontSize = 11.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onToggle,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isExpanded) AppStrings.collapseGuideItemCd(lang) else AppStrings.expandGuideItemCd(lang),
                        tint = if (isExpanded) EmeraldPrimary else Color(0xFF64748B)
                    )
                }
            }

            // Expanded Details Section
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = Color(0xFFE2E8F0))
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = summary,
                        fontSize = 12.sp,
                        color = Color(0xFF475569),
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Step by step list
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        steps.forEachIndexed { index, step ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(EmeraldPrimaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldOnPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = step,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }

                    // Tips / Notes Box
                    if (!tips.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF0FDF4),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBBF7D0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.TipsAndUpdates,
                                    contentDescription = null,
                                    tint = Color(0xFF16A34A),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = tips,
                                    fontSize = 11.sp,
                                    color = Color(0xFF166534),
                                    fontWeight = FontWeight.Medium,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- AppStrings Localized Extensions for UserGuideScreen ---

fun AppStrings.guideCategoryTitle(category: GuideCategory, lang: AppLanguage): String {
    return when (category) {
        GuideCategory.ALL -> if (lang == AppLanguage.VI) "Tất cả" else "All"
        GuideCategory.GETTING_STARTED -> if (lang == AppLanguage.VI) "Bắt đầu nhanh" else "Quick Start"
        GuideCategory.TRIP_MGMT -> if (lang == AppLanguage.VI) "Quản lý đoàn" else "Trip Management"
        GuideCategory.EXPENSES -> if (lang == AppLanguage.VI) "Ghi nhận chi tiêu" else "Expenses & Splitting"
        GuideCategory.FUND -> if (lang == AppLanguage.VI) "Quản lý Quỹ" else "Group Fund"
        GuideCategory.SETTLEMENT -> if (lang == AppLanguage.VI) "Quyết toán & Bù trừ" else "Settlement & Netting"
        GuideCategory.EXCHANGE_RATE -> if (lang == AppLanguage.VI) "Ngoại tệ & Tỷ giá" else "Multi-Currency"
        GuideCategory.EXPORT -> if (lang == AppLanguage.VI) "Xuất Báo Cáo" else "Export Reports"
        GuideCategory.PRIVACY -> if (lang == AppLanguage.VI) "Chính sách & Bảo mật" else "Privacy & Security"
        GuideCategory.FAQ -> if (lang == AppLanguage.VI) "Câu hỏi thường gặp" else "FAQ"
    }
}

fun AppStrings.userGuideScreenTitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Hướng Dẫn Sử Dụng" else "User Guide & Help"

fun AppStrings.userGuideScreenSubtitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Cẩm nang quản lý tài chính đoàn" else "Trip finance handbook"

fun AppStrings.backNavCd(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Quay lại" else "Back"

fun AppStrings.welcomeHeroTitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chào mừng đến với TripFinance" else "Welcome to TripFinance"

fun AppStrings.welcomeHeroSubtitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI)
        "Giải pháp quản lý quỹ, chi tiêu minh bạch & quyết toán bù trừ tối ưu cho đoàn công tác"
    else
        "Transparent group expense tracking & optimal debt settlement for business trips"

fun AppStrings.guideSearchPlaceholder(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Tìm kiếm chủ đề, tính năng, từ khóa..." else "Search guide topics, keywords..."

fun AppStrings.guidePrivacyBannerTitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chính Sách Quyền Riêng Tư & An Toàn Dữ Liệu" else "Privacy & Data Safety Policy"

fun AppStrings.guidePrivacyBannerSubtitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Tuân thủ nghiêm ngặt chính sách người dùng Google Play" else "Compliant with Google Play User Data Policies"

fun AppStrings.guidePrivacyBannerBody(lang: AppLanguage) =
    if (lang == AppLanguage.VI)
        "TripFinance là ứng dụng Local-First 100% ngoại tuyến. Dữ liệu thành viên và các khoản chi tiêu được lưu trữ an toàn trong sandbox thiết bị của bạn, không kết nối Internet và không chia sẻ dữ liệu với bên thứ ba. Ứng dụng chỉ gợi ý phương án bù trừ công nợ, không thực hiện giao dịch tài chính."
    else
        "TripFinance is a 100% offline Local-First app. Member details and expenses stay securely isolated in your device sandbox without any Internet connection or third-party sharing. The app only suggests debt settlements and does not execute financial transactions."

fun AppStrings.publicPolicyLinkBtn(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Chính sách công khai" else "Public Policy Link"

fun AppStrings.readPolicyInAppBtn(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Đọc trong ứng dụng" else "Read in App"

fun AppStrings.noMatchingGuideFound(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Không tìm thấy nội dung phù hợp" else "No matching guide found"

fun AppStrings.searchGuideSuggestionHint(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Thử tìm với từ khóa khác như: 'quỹ', 'chia tiền', 'bù trừ', 'tỷ giá'" else "Try searching with 'fund', 'split', 'settle', 'rate'"

fun AppStrings.needMoreHelpTitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Cần hỗ trợ thêm?" else "Need More Help?"

fun AppStrings.needMoreHelpSubtitle(lang: AppLanguage) =
    if (lang == AppLanguage.VI)
        "Ứng dụng tự động lưu trữ và bảo vệ dữ liệu nội bộ an toàn trên thiết bị của bạn."
    else
        "All trip financial data is safely persisted locally on your device."

fun AppStrings.collapseGuideItemCd(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Thu gọn" else "Collapse"

fun AppStrings.expandGuideItemCd(lang: AppLanguage) =
    if (lang == AppLanguage.VI) "Mở rộng" else "Expand"
