# BankNotiAndroid

[![Build APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml/badge.svg)](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml)
[![Backend tests](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/backend-test.yml/badge.svg)](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/backend-test.yml)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-Native-7F52FF)

Ứng dụng nhật ký giao dịch cá nhân từ thông báo Android, tham khảo [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api). Hỗ trợ lưu cục bộ và đồng bộ tùy chọn tới Cloudflare Workers + D1. Hướng tới Samsung Galaxy A12 chạy Android 12; không cần root.

[![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/hunglunnanew/BankNotiAndroid)

**[Tải APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml) · [API](docs/API.md) · [Samsung Routines](SAMSUNG_ROUTINES.md) · [Báo lỗi](https://github.com/hunglunnanew/BankNotiAndroid/issues)**

> [!IMPORTANT]
> Đây là dự án thử nghiệm, không phải API chính thức của ngân hàng và không phải bằng chứng thanh toán. Chỉ dùng với thiết bị và dữ liệu thuộc quyền của mình. Kiểm thử với dữ liệu giả lập trước. Không nhập mật khẩu ngân hàng, OTP hay mã xác thực vào ứng dụng. Mặc định nhận thông báo và đồng bộ đều tắt.

## Android V2.5.3 — Đối chiếu ảnh thông báo tiền vào

Trong **Parser Test Lab**, chọn ngân hàng rồi nhấn **Phân tích cục bộ** để xem số tiền và nội dung trích được. Ba mẫu dùng dữ liệu giả lập theo bố cục trong ảnh hướng dẫn của ngân hàng.

| Mẫu minh họa | Cách đọc |
|---|---|
| [VCB Digibank, màn hình “Tin chia sẻ nhận biến động số dư”](https://www.vietcombank.com.vn/-/media/Project/VCB%20Sites/VCB/KHCN/KHCN_Quick%20Access/TIN%20TUC%20NOI%20BAT/2024/Thang%2011/Banner%20Digi/HDSD%20Chia%20se%20bien%20dong%20so%20du.pdf) | Dấu cộng và số tiền đứng giữa tài khoản và chữ “lúc”. Mẫu này không in đơn vị bên cạnh số tiền. Nội dung lấy sau `Ref`. |
| [Agribank Plus, hình 35 trang 12](https://www.agribank.com.vn/wcm/connect/687bbd0a-baea-4cce-8ebc-8e72b85111ac/H%C6%B0%E1%BB%9Bng%2Bd%E1%BA%ABn%2Bchia%2Bs%E1%BA%BB%2Bbi%E1%BA%BFn%2B%C4%91%E1%BB%99ng%2Bs%E1%BB%91%2Bd%C6%B0%2Bqua%2BOTT%2Btr%C3%AAn%2BAgribank%2BPlus.pdf?CVID=q73gOdY&MOD=AJPERES#page=12) | Dấu ở dòng “Số tiền GD” xác định tiền vào hoặc ra. Dòng “Nội dung” chứa lời chuyển tiền. Tiêu đề “nhận được tin chia sẻ” xuất hiện ở cả hai chiều. |
| [Techcombank, màn hình thông báo trang 7](https://techcombank.com/content/dam/techcombank/public-site/documents/articles/tcb-bb-hdsd-thong-bao-bien-dong-so-du-180222-ohjk0-pdf-cc5984774b.pdf#page=7) | “So tien GD” là số tiền giao dịch. Sau dòng “So du” là một dòng riêng bắt đầu bằng “chuyen tien”, có thể kèm mã đơn. |

Ảnh dùng để đối chiếu định dạng. Ứng dụng phân tích chữ do Android cung cấp trong thông báo. Khi thông báo trên điện thoại chỉ báo có thay đổi số dư và yêu cầu mở ứng dụng để xem chi tiết, BankNoti bỏ qua giao dịch đó.

## V2.5.2 — Ngân hàng và ví điện tử tại Việt Nam

Mở **Chọn ngân hàng / ví điện tử của bạn**, đánh dấu ứng dụng rồi chọn **Lưu lựa chọn**. BankNoti nhận diện nguồn qua mã gói Android hoặc tên trong danh mục. Nếu ngân hàng hoặc ví đã cài chưa xuất hiện, bật **Hiện cả ứng dụng chưa nhận diện**, tìm đúng ứng dụng tài chính và chọn nó. Các nguồn chưa chọn được bỏ qua.

Bộ đọc dùng dấu cộng/trừ, các cụm ghi có/ghi nợ, tăng/giảm và trường loại giao dịch để nhận biết tiền vào hoặc tiền ra bằng VND. Ví dụ, thông báo *“A đã chuyển 310.000đ cho bạn”* ghi nhận tiền vào. Với *“Ghi nợ. Số tiền giao dịch: VND 310,000.00”*, ứng dụng ghi nhận tiền ra. Bạn có thể thử các mẫu trong **Parser Test Lab**.

Chỉ những thông báo Android cung cấp đủ số tiền và chiều giao dịch mới tạo được bản ghi. Thông báo bị ẩn nội dung, chỉ có số dư hoặc có số tiền mâu thuẫn sẽ được bỏ qua. Nếu ngân hàng có trường nội dung chuyển khoản được nhận diện, ứng dụng giữ nguyên văn bản đã lọc, tối đa 512 ký tự. Với nguồn chưa xác định, Cloudflare chỉ nhận các trường giao dịch hợp lệ và bỏ trống `provider`. Cập nhật Worker cùng phiên bản để nhận các mã nguồn mới. Bản này dùng schema D1 của V2.5.1.

Danh mục được đối chiếu với tên dịch vụ công khai và trang Google Play của nhà cung cấp. [Danh mục VietQR](https://api.vietqr.vn/vi/danh-sach-ma-ngan-hang), [hướng dẫn thanh toán OnePay](https://onepay.vn/documents/OnePay_Huong_dan_thanh_toan_QT_ND_QR.pdf), [VBSP SmartBanking](https://play.google.com/store/apps/details?id=com.vnpay.NHCSXH), [MobiFone Money](https://play.google.com/store/apps/details?id=com.mobifone.mmdt).

## V2.5.1 — Nội dung chuyển khoản đầy đủ

VCB Digibank đọc nội dung sau `Ref` cho cả tiền vào và tiền ra. Ứng dụng giữ dấu tiếng Việt, chữ hoa/thường, dấu câu và khoảng trắng trong nội dung. Ví dụ, với `Ref: DH12345678 – Đặng  Hà, đợt 2!; Số dư: 900.000 VND`, trường `description` là `DH12345678 – Đặng  Hà, đợt 2!`. Giới hạn là 512 ký tự Unicode. Nếu nội dung quá dài, mơ hồ hoặc bị bộ lọc riêng tư từ chối, giao dịch hợp lệ vẫn có thể đồng bộ các trường còn lại.

1. Triển khai Worker V2.5.1 cùng migration `0004_full_description.sql` lên D1 hiện có trước khi bật đồng bộ từ APK mới. Lệnh triển khai ở thư mục gốc là `npm run deploy`.
2. Trong ứng dụng, chọn nguồn rồi mở **Lưu cấu hình / thiết lập** hoặc **Cài đặt quyền riêng tư → Bật đồng bộ Cloudflare**. Kiểm tra địa chỉ Worker và chọn **Đồng ý đồng bộ**. Khi nâng cấp từ bản cũ, ứng dụng yêu cầu xác nhận lại một lần.
3. Giao dịch mới và đang chờ sẽ tự gửi nội dung đã lọc cùng mã ngân hàng hoặc ví có trong danh mục. Với bản ghi đã gửi, ứng dụng dùng dữ liệu còn lưu trên máy để điền trường trống trên D1. Lựa chọn từ chối chia sẻ đã lưu cho từng giao dịch cũ vẫn có hiệu lực. Phần thông báo mà bản cũ đã bỏ qua không thể khôi phục.

Xem hợp đồng API và ví dụ payload trong [đặc tả V2.5.1](docs/API.md).

## Lịch sử V2.4 — Universal Parser & Smart Sync

Bản cập nhật mã nguồn V2.4.0 (versionCode 24). Xem [hướng dẫn V2.4](V2.4-UPDATE.md) trước khi dùng các mục V2.3 lịch sử bên dưới. V2.4 thêm adapter theo nhóm nguồn, Parser Test Lab cục bộ, health check không ghi, provider tùy chọn và trạng thái đồng bộ có lý do. Chỉ gửi nội dung / nguồn khi người dùng duyệt từng bản ghi; giữ nút kiểm soát trong Cài đặt quyền riêng tư. Thiết lập URL và khóa một lần, xác nhận đồng bộ rõ ràng. Không bảo đảm đọc mọi định dạng thông báo. V2.4 chưa build APK hoặc deploy thực tế.

- URL gốc của chủ dự án: `https://banknoti-lunna.testhungw.workers.dev`.
- API giao dịch: `https://banknoti-lunna.testhungw.workers.dev/api/transactions`.
- Kiểm tra API V2.4 không ghi: `GET /api/health`, dùng khóa ghi.
- Migration mới: `0003_provider.sql`. Dùng `npm.cmd run deploy` trên PowerShell Windows sau khi kiểm tra đúng Worker và D1. Không tạo lại database.
- Kiểm thử backend: `npm.cmd test`. Chỉ thử dữ liệu giả lập. Các phiên bản cũ được giữ lại làm tài liệu tham khảo, không phải hướng dẫn thay thế V2.4.

## Lịch sử nâng cấp V2.3 – Transaction Content

**Bản mã nguồn V2.3.0 (versionCode 23)**. Chưa build APK V2.3 trên GitHub hoặc triển khai Worker V2.3 thực tế. [Build APK V2.2 trước đó](https://github.com/hunglunnanew/BankNotiAndroid/actions/runs/49462513103) đã thành công. Worker V2.2 đã được chủ dự án kiểm tra GET/POST thành công; trước khi nâng cấp, POST có description trả 422.

### Nâng cấp từ V2.2

1. Sao lưu dữ liệu cần giữ, kiểm tra đúng repository và Worker do mình quản lý. Không gỡ ứng dụng cũ hoặc xóa D1. APK debug khác chữ ký có thể không cài đè được; không gỡ app nếu chưa xử lý dữ liệu.
2. Chép các tệp cập nhật V2.3 vào repo. Commit và push. Kiểm tra workflow Build APK, chạy thủ công, tải artifact sau khi thành công.
3. Cập nhật **repository thực sự liên kết với Cloudflare Worker** (nút Deploy có thể tạo repo riêng). Trong Cloudflare, kiểm tra Worker và binding DB đúng database hiện hữu. Chạy migration `0002_description.sql` một lần thông qua `npm run deploy` từ repo triển khai (lệnh gồm migration D1 và deploy Worker). Không tạo thêm database. Nếu dùng Wrangler CLI, kiểm tra `database_id` chính xác trước khi chạy. Không chạy ALTER TABLE thủ công nếu đã dùng migrations.
4. Trong Cloudflare Worker → Settings → Variables and Secrets, đổi BANK_API_KEY nếu đã lộ. Không chia sẻ khóa, không commit khóa vào repo. Cập nhật khóa mới trong APK.
5. Kiểm tra `PRAGMA table_info(transactions);` trong D1 Console: phải thấy cột description. GET bằng BANK_READ_KEY vẫn dùng endpoint cũ. Bản ghi cũ có description null, không bị xóa. Chỉ thử POST dữ liệu giả lập trên D1 thử nghiệm riêng.
6. Khi cài đè V2.3, dữ liệu cục bộ và lựa chọn nguồn được giữ nếu chữ ký APK tương thích; nhận thông báo và đồng bộ tự tắt khi nâng cấp. Tiếp tục nhận sau khi đọc thông báo về lưu nội dung; chọn lại nguồn nếu cần.

### Sử dụng lịch sử V2.3

- Nhận tiền vào (+), tiền ra (-), tìm nội dung có dấu hoặc không dấu; nhận dạng nhãn `Nội dung:`, `ND:`, `Diễn giải:`, `Ghi chú:`, `Memo:` và `Description:`. Không suy đoán nếu thông báo không có nhãn rõ hoặc có nhiều nội dung mâu thuẫn.
- Tên ngân hàng/ví lấy từ nhãn ứng dụng, chỉ lưu cục bộ. Nội dung và nguồn được mã hóa trong payload Android Keystore AES-GCM; không lưu thông báo thô. Bộ lọc giới hạn nội dung 120 ký tự và từ chối mẫu nhạy cảm phổ biến, không thể bảo đảm loại bỏ mọi thông tin riêng tư.
- Mở **Lịch sử trên thiết bị**, nhập từ khóa, chọn loại IN/OUT, khoảng ngày, số tiền tối thiểu/tối đa và nhấn **Áp dụng bộ lọc**. Thống kê tính trên các bản ghi phù hợp trong tối đa 1.000 bản ghi mới nhất; không phải số dư ngân hàng. Chọn một bản ghi để xem chi tiết.
- Mặc định nội dung không được đồng bộ. Nếu chỉ dùng cục bộ, giữ đồng bộ tắt. Để thử chia sẻ nội dung không nhạy cảm: bật đồng bộ cơ bản, bật **Bật duyệt nội dung trước khi gửi**, rồi dùng dữ liệu giả lập. Bản ghi đang chờ có nội dung được giữ lại để duyệt. Mở lịch sử → chọn bản ghi → **Gửi cả nội dung** → xác nhận, hoặc **Chỉ gửi số tiền**. Nhấn gửi lại nếu cần. Bản ghi đã SENT không cập nhật lại; không bật rồi kỳ vọng nội dung cũ trên D1 xuất hiện. Thay khóa/URL hoặc tắt đồng bộ làm mất hiệu lực duyệt cũ. Tắt chế độ duyệt cho phép gửi trường cơ bản của bản ghi đang chờ; không xóa nội dung đã gửi. Request đang thực thi có thể hoàn tất trước khi tắt.
- Chỉ thử với dữ liệu giả lập và thiết bị thử nghiệm; chưa có bộ phát thông báo giả lập tích hợp trong APK. Không dùng thông báo làm bằng chứng thanh toán. Không lưu OTP, số tài khoản, số dư hoặc thông báo thô.

### API V2.3

Endpoint chủ dự án: `https://banknoti-lunna.testhungw.workers.dev/api/transactions`. Người dùng khác phải dùng Worker riêng. APK chỉ nhập URL gốc `https://banknoti-lunna.testhungw.workers.dev`, không kèm path. V2.3 POST vẫn nhận payload V2.2 (5 trường), hoặc thêm `description` (tùy chọn, không null, 1–120 ký tự, lọc dữ liệu nhạy cảm). GET trả thêm description (null nếu thiếu). Không gửi tên nguồn. Không để khóa trong URL. Xem mục 7 và [docs/API.md](docs/API.md).

Kiểm thử dữ liệu giả lập: trên database thử nghiệm đã chạy migration, mở PowerShell:

```powershell
$api = "https://banknoti-lunna.testhungw.workers.dev/api/transactions"
$secret = Read-Host "BANK_API_KEY" -AsSecureString
$key = (New-Object System.Net.NetworkCredential("", $secret)).Password
$body = @{
    transactionNumber = ([guid]::NewGuid().ToString("N") + [guid]::NewGuid().ToString("N"))
    amount = 50000
    currency = "VND"
    type = "IN"
    transactionDate = [DateTime]::UtcNow.ToString("yyyy-MM-ddTHH:mm:ss.fffZ")
    description = "TEST Thanh toan don hang DH001"
} | ConvertTo-Json
try {
    Invoke-RestMethod -Method Post -Uri $api -Headers @{"X-API-Key"=$key} -ContentType "application/json" -Body $body
} finally { Remove-Variable key,secret -ErrorAction SilentlyContinue }
```

Dự kiến `created`. GET bằng khóa đọc ở mục 7.2 hoặc trong D1 Console chạy `SELECT amount, direction, description FROM transactions ORDER BY observed_at DESC LIMIT 10;`. HTTP 422 nếu Worker cũ chưa hỗ trợ description hoặc dữ liệu không hợp lệ. HTTP 500 có thể do thiếu migration. Không chạy trên database chứa giao dịch thật.

**Kiểm thử cục bộ V2.3:** Node.js 7/7 nhóm test (SQLite mô phỏng D1); Kotlin CLI 20 trường hợp parser cũ + 2 kiểm tra ID + 9 trường hợp memo và 1 chuẩn hóa dấu. Chưa có Android SDK để build/test UI tại môi trường tạo bản cập nhật; cần GitHub Actions và thiết bị thử nghiệm.

## Bắt đầu nhanh (tham chiếu bản V2.2 đã build)

Bản Android V2.2.0 đã build thành công ngày 15/12/2026, gồm kiểm thử và upload APK. Theo log Cloudflare của chủ dự án, Worker, D1 và migration đã triển khai thành công. Chưa xác minh đồng bộ đầu cuối trên thiết bị thật.

**[Tải APK V2.2 đã build](https://github.com/hunglunnanew/BankNotiAndroid/actions/runs/49462513103)** → Artifacts → BankNotiAndroid-debug → giải nén lấy `app-debug.apk`. Artifact được lưu đến 14/01/2027 theo thông tin GitHub; sau đó chạy lại workflow nếu cần.

| Mục đích | URL |
|---|---|
| Worker URL nhập vào Android | `https://banknoti-lunna.testhungw.workers.dev` |
| Endpoint API giao dịch | `https://banknoti-lunna.testhungw.workers.dev/api/transactions` |

Đây là Worker của chủ dự án, không phải dịch vụ công cộng. Người dùng khác tự triển khai Worker và D1 riêng, thay URL theo bản triển khai của mình. Không yêu cầu hoặc chia sẻ secret của chủ dự án.

### Cài APK và cấu hình lần đầu

1. Giải nén artifact và kiểm tra nguồn APK. Cài trên thiết bị thử nghiệm; nếu dùng ADB, kết nối thiết bị, chạy `adb devices`, sau đó `adb install -r app-debug.apk` tại thư mục chứa APK. Không gỡ bản cũ khi chưa xử lý dữ liệu cần giữ; chữ ký debug giữa các runner có thể khác nhau.
2. Mở BankNotiAndroid. V2.2 có logo riêng, dashboard, danh sách ngân hàng/ví đã cài được nhận diện và ô tìm kiếm. Danh mục không đảm bảo nhận diện mọi nhà cung cấp.
3. Nếu chỉ dùng chế độ cục bộ, không cần cấu hình Cloudflare. Nếu kiểm thử đồng bộ, tại mục Cloudflare Worker nhập URL gốc ở bảng trên, **không thêm `/api/transactions`**. App tự thêm đường dẫn này.
4. Tại ô `BANK_API_KEY`, nhập khóa ghi đã tạo ở mục 3 và đã cấu hình trên Worker do mình quản lý. Không nhập `BANK_READ_KEY` vào Android. Nhấn **Lưu cấu hình Cloudflare**.
5. Giữ đồng bộ tắt cho đến khi xác minh bộ lọc, quyền truy cập và dữ liệu giả lập. Mục 6 hướng dẫn các chức năng trong app; mục 7 hướng dẫn kiểm tra API trực tiếp mà không cần thông báo ngân hàng thật.

## Mục lục

- [Nâng cấp V2.3](#nâng-cấp-v23--transaction-content)
- [Kiểm tra API trực tiếp](#71-kiểm-tra-api-trực-tiếp-trên-trình-duyệt-hoặc-cmd)

1. [Giới thiệu và yêu cầu](#1-giới-thiệu-và-yêu-cầu)
2. [Tải APK trên GitHub](#2-tải-apk-trên-github)
3. [Tạo hai API Key](#3-tạo-hai-api-key)
4. [Deploy Cloudflare từng bước](#4-deploy-cloudflare-từng-bước)
5. [Kiểm tra Worker và D1](#5-kiểm-tra-worker-và-d1)
6. [Kiểm thử Android và Samsung Routines](#6-kiểm-thử-android-và-samsung-routines)
7. [API và quyền riêng tư](#7-api-và-quyền-riêng-tư)
8. [Xử lý lỗi](#8-xử-lý-lỗi)
9. [Build từ mã nguồn và CLI](#9-build-từ-mã-nguồn-và-cli)
10. [Cấu trúc, trạng thái và ghi công](#10-cấu-trúc-trạng-thái-và-ghi-công)

## 1. Giới thiệu và yêu cầu

| Hạng mục | Chi tiết |
|---|---|
| Android | Android 8.0 trở lên (minSdk 26); mục tiêu kiểm thử Galaxy A12 Android 12 |
| Android client | Kotlin, Room, WorkManager, Android Keystore |
| Backend | Cloudflare Workers, D1 |
| Samsung | Bixby Routines tùy chọn, tùy firmware |
| Ngân hàng/ví | Chọn ngân hàng/ví đã cài, kể cả nguồn chưa có trong danh mục |
| Phiên bản | Android V2.3.0 (versionCode 23); Worker hỗ trợ description sau migration |

Có hai chế độ: lưu cục bộ (không cần Cloudflare) và đồng bộ tùy chọn (cần Worker, D1, hai secret). Chỉ dữ liệu tối thiểu được đồng bộ: số tiền VND, chiều IN/OUT, thời điểm quan sát và mã định danh. Không gửi tên ngân hàng, số tài khoản, số dư hay thông báo thô. Nội dung đã lọc chỉ gửi sau khi bật chế độ duyệt và xác nhận từng bản ghi.

## 2. Tải APK trên GitHub

1. Đăng nhập GitHub.
2. Mở [Actions → Build APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml).
3. Chọn lượt chạy có dấu tích xanh. [Build V2.2](https://github.com/hunglunnanew/BankNotiAndroid/actions/runs/49462513103) đã thành công ngày 15/12/2026.
4. Trong trang chi tiết, kéo đến **Artifacts** và tải `BankNotiAndroid-debug`.
5. Giải nén ZIP để lấy `app-debug.apk`.
6. APK debug chỉ dùng để thử nghiệm. Kiểm tra nguồn và kết quả build trước khi cài trên thiết bị kiểm thử.

Nếu artifact hết hạn (workflow lưu 30 ngày), vào **Run workflow → main → Run workflow** để tạo bản mới. Chữ ký debug giữa các runner có thể khác nhau; không gỡ bản cũ khi chưa xử lý dữ liệu cần giữ.

## 3. Tạo hai API Key

### 3.1. Hai khóa dùng để làm gì?

| Tên secret | Quyền | Nơi lưu |
|---|---|---|
| `BANK_API_KEY` | Ghi bản ghi qua POST | Cloudflare runtime; Android của chính bạn khi thử đồng bộ |
| `BANK_READ_KEY` | Đọc và xóa bản ghi qua API | Cloudflare runtime; giữ riêng trong trình quản lý mật khẩu, không nhập vào Android |

Đây là khóa tự tạo cho backend dự án, không phải khóa do ngân hàng hay Cloudflare cấp. Hai khóa phải khác nhau. Khuyến nghị tạo 32 byte ngẫu nhiên cho mỗi khóa (64 ký tự hex).

### 3.2. Tạo khóa trên Windows bằng PowerShell

1. Nhấn `Windows + R`, nhập `powershell`, nhấn Enter. Không cần quyền quản trị.
2. Dán toàn bộ đoạn lệnh bên dưới vào PowerShell và chạy. Không chạy trong CMD.

```powershell
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    foreach ($name in @("BANK_API_KEY", "BANK_READ_KEY")) {
        $bytes = New-Object byte[] 32
        $rng.GetBytes($bytes)
        $key = -join ($bytes | ForEach-Object { $_.ToString("x2") })
        Write-Host "$name = $key"
    }
} finally {
    $rng.Dispose()
}
```

3. PowerShell in hai dòng, mỗi dòng có tên khóa và giá trị riêng. Ví dụ minh họa (không dùng làm khóa thật):

```text
BANK_API_KEY = [chuỗi ngẫu nhiên 64 ký tự của bạn]
BANK_READ_KEY = [chuỗi ngẫu nhiên 64 ký tự khác của bạn]
```

4. Lưu hai giá trị trong trình quản lý mật khẩu. Khi nhập vào Cloudflare, chỉ sao chép phần giá trị bên phải dấu `=`, không sao chép tên biến, dấu `=` hoặc khoảng trắng.
5. Sau khi lưu, đóng cửa sổ PowerShell. Không chụp màn hình khóa, không gửi qua chat, không commit khóa lên GitHub, không đưa khóa vào URL hoặc file README. Nếu lộ, đổi khóa ngay trong Cloudflare và cập nhật ứng dụng thử nghiệm tương ứng.

Có thể dùng trình tạo mật khẩu trong trình quản lý mật khẩu thay cho PowerShell, miễn là tạo hai chuỗi ngẫu nhiên độc lập, dài ít nhất 32 ký tự.

## 4. Deploy Cloudflare từng bước

### 4.1. Mở trang triển khai

1. Đăng nhập [Cloudflare Dashboard](https://dash.cloudflare.com/).
2. Mở [BankNotiAndroid](https://github.com/hunglunnanew/BankNotiAndroid).
3. Nhấn nút **Deploy to Cloudflare** ở đầu README.
4. Chọn tài khoản Cloudflare bạn quản lý và kết nối GitHub khi được yêu cầu.
5. Chọn Git account của mình. Trang **Set up your application** sẽ hiện ra.

Lưu ý: nút Deploy có thể tạo một Git repository mới phục vụ triển khai, không ghi đè repository nguồn. Nếu đã tạo Worker trước đó, mở Worker hiện có để chỉnh cấu hình thay vì tạo thêm bản trùng. Kiểm tra các điều kiện, giới hạn và chi phí dịch vụ trên tài khoản trước khi xác nhận.

### 4.2. Phần Git account và D1 database (màn hình phía trên)

| Ô trên Cloudflare | Điền / chọn |
|---|---|
| Git account | Tài khoản GitHub của bạn (ví dụ `hunglunnanew`) |
| Create private Git repository | Tích chọn cho bản triển khai cá nhân |
| Project name | `banknoti-lunna` |
| Select D1 database | `+ Create new` (nếu chưa có D1 riêng) |
| Name your D1 Database | `banknoti-lunna` |
| Database location hint | `Automatic` |
| Enable read replication | Tắt |

Tên `banknoti-lunna` khớp với `wrangler.jsonc` hiện tại. Nếu đã chọn `banknoti-android` và `banknoti-android-db`, có thể giữ các tên đó nhưng cần kiểm tra Worker thực tế, tên D1 và binding `DB` trong cấu hình repository triển khai. Không dùng database của bản iOS hoặc dự án khác.

### 4.3. Phần nhập API Key (cuộn xuống)

1. Tại ô `BANK_API_KEY`, dán giá trị khóa ghi đã tạo ở mục 3.
2. Tại ô `BANK_READ_KEY`, dán giá trị khóa đọc/xóa đã tạo ở mục 3.
3. Kiểm tra hai ô đều có giá trị, không bị đảo vị trí và không có khoảng trắng thừa.

Nếu giao diện báo **Vui lòng điền vào trường này**, một trong hai ô bắt buộc đang trống. Không cần tạo khóa từ ngân hàng. Không dùng giá trị minh họa trong README.

### 4.4. Phần build và deploy (cuộn xuống cuối)

| Ô trên Cloudflare | Điền / chọn |
|---|---|
| Build command | Để trống |
| Deploy command | `npm run deploy` |
| Preview command | Giữ mặc định nếu ô có sẵn; không sử dụng khi tắt preview |
| Enable Preview builds | Tắt cho môi trường thử nghiệm này |
| Protect with Cloudflare Access | Nếu bật, cần cấu hình xác thực riêng; client hiện tại chưa hỗ trợ Access token |
| Advanced settings → Root directory (nếu có) | Thư mục gốc repository (`/`) |
| Production branch (nếu có) | `main` |

Không cần nhập lệnh build Android ở đây. Cloudflare chỉ triển khai JavaScript Worker, APK được build trên GitHub Actions.

`npm run deploy` hiện chạy migration D1 rồi chạy `wrangler deploy`. Không thay bằng một lệnh deploy khác nếu chưa tạo bảng thủ công. Cloudflare cần tạo/bind D1 trước khi script migration chạy; nếu không, xem mục 8 và 9.

### 4.5. Nhấn Deploy

1. Kiểm tra tên tài khoản, project, database và hai secret.
2. Xem lại cài đặt, nhấn **Deploy** màu xanh nếu đồng ý triển khai.
3. Mở trang chi tiết Worker sau khi triển khai và kiểm tra trạng thái deployment. Nếu lỗi, mở build log; không tạo liên tiếp nhiều Worker để thử lại.
4. Nếu giao diện yêu cầu chọn gói có phí, xem điều kiện trước khi tiếp tục; không cần bật read replication hay preview cho thử nghiệm cơ bản.

## 5. Kiểm tra Worker và D1

### 5.1. Lấy URL Worker

1. Mở Cloudflare Dashboard → **Workers & Pages**.
2. Chọn Worker vừa tạo (ví dụ `banknoti-lunna` hoặc tên bạn đã đặt).
3. Trong Overview hoặc Domains & Routes, tìm URL `workers.dev` của Worker.
4. Sao chép URL HTTPS gốc. Bản triển khai của chủ dự án: `https://banknoti-lunna.testhungw.workers.dev`. Người dùng khác thay bằng Worker riêng.

Worker chỉ phục vụ `/api/transactions`; mở URL gốc bằng trình duyệt có thể thấy `404` và điều đó không tự nó chứng minh deployment bị lỗi.

### 5.2. Kiểm tra hai secret ở runtime

1. Mở Worker → **Settings → Variables and Secrets** (khu vực Production/runtime).
2. Xác nhận có `BANK_API_KEY` và `BANK_READ_KEY`, đều là Secret. Secret có thể bị che hoặc không xem lại được; đó là bình thường.
3. Nếu thiếu, dùng Add để tạo đúng tên, chọn loại Secret, nhập đúng giá trị đã lưu và xác nhận thay đổi.
4. Không nhầm với mục Build variables and secrets: biến chỉ tồn tại trong lúc build không đủ cho Worker lúc nhận request.

### 5.3. Kiểm tra database

1. Trong Worker, mở **Bindings** (tùy giao diện có thể nằm trong Settings).
2. Kiểm tra binding kiểu D1 có tên chính xác `DB`, trỏ đến database đã tạo.
3. Vào D1 database trong Cloudflare Dashboard, chọn database riêng của dự án.
4. Kiểm tra bảng `transactions` xuất hiện. Nếu chưa có, xem lỗi migration ở mục 8.
5. Trong SQL Console của database thử nghiệm, có thể kiểm tra cấu trúc mà không xem nội dung giao dịch:

```sql
PRAGMA table_info(transactions);
```

### 5.4. Kiểm tra xác thực không cần dùng khóa thật

Mở PowerShell hoặc CMD. Ví dụ dưới đây dùng Worker của chủ dự án; thay bằng Worker riêng nếu bạn triển khai bản khác:

```text
curl.exe -i "https://banknoti-lunna.testhungw.workers.dev/api/transactions"
```

Với cấu hình secret hợp lệ và không có lớp xác thực bổ sung, kết quả mong đợi là HTTP `401` cùng `{"error":"unauthorized"}` vì request chưa có khóa. Nếu `503`, kiểm tra secret runtime; nếu `404`, kiểm tra URL và đường dẫn. Thử nghiệm này chỉ kiểm tra đường dẫn/xác thực, không chứng minh D1 hoặc đồng bộ Android đã hoạt động. Không gửi khóa vào công cụ kiểm thử công cộng.

## 6. Kiểm thử Android và Samsung Routines

### 6.1. Kiểm thử cục bộ trước

Dùng emulator hoặc thiết bị thử nghiệm không có dữ liệu ngân hàng thật, cùng nguồn thông báo giả lập do bạn kiểm soát. Repo hiện chưa đóng gói một app phát thông báo giả lập riêng; có sẵn bộ unit test parser tại [TransactionParserTest.kt](app/src/test/java/vn/hunglunna/banknoti/TransactionParserTest.kt).

Trong BankNotiAndroid, các nút chính là:

| Nút | Chức năng |
|---|---|
| Chọn ngân hàng / ví điện tử của bạn | Chọn nguồn thông báo được phép xử lý |
| Cấp quyền Notification Access | Mở trang quyền thông báo Android |
| Tiếp tục nhận thông báo / Tạm dừng nhận thông báo | Điều khiển nhận |
| Lịch sử trên thiết bị | Tìm kiếm, lọc và thống kê tối đa 1000 bản ghi gần nhất |
| Lưu cấu hình Cloudflare | Lưu URL và khóa ghi |
| Bật đồng bộ Cloudflare (tùy chọn) | Cho phép gửi bản ghi tối thiểu khi chủ động bật |
| Gửi lại giao dịch đang chờ | Thử gửi lại hàng đợi khi đủ điều kiện |
| Xóa dữ liệu cục bộ | Dừng nhận/đồng bộ và xóa bản ghi trên máy; không xóa D1 |

Quyền Notification Access có thể cấp khả năng xem thông báo toàn hệ thống, không chỉ app ngân hàng. Chỉ sử dụng trong môi trường thử nghiệm đáng tin cậy; không cấp quyền trên thiết bị người khác. Kiểm tra parser không ghi OTP, mã xác thực, quảng cáo và mẫu không rõ ràng. Thu hồi quyền khi kết thúc thử nghiệm.

### 6.2. Cấu hình Cloudflare trong APK thử nghiệm

- `Cloudflare Worker`: URL HTTPS workers.dev gốc lấy ở mục 5.1, không có `/api/transactions`, query hay đường dẫn phụ.
- `BANK_API_KEY`: chỉ khóa ghi ở mục 3, không phải khóa đọc/xóa.
- Nút **Lưu cấu hình Cloudflare** lưu cấu hình; khi đổi URL hoặc khóa, đồng bộ sẽ tự tắt cho đến khi được cho phép lại.

Giữ đồng bộ tắt nếu chỉ kiểm thử cục bộ. Nếu kiểm thử đồng bộ, chỉ bật sau khi xác minh Worker do mình quản lý và chỉ có bản ghi giả lập đang chờ. Xem lại dữ liệu thử nghiệm trước khi đồng ý gửi. Không sử dụng thông báo thật như chứng từ thanh toán hay làm căn cứ tự động giao hàng.

### 6.3. Samsung Bixby Routines

Trên Android 12, tên tính năng thường là Bixby Routines. Không phải firmware A12 nào cũng có tính năng này. Tìm `Bixby Routines` trong Cài đặt; nếu không có, bỏ qua. Xem [SAMSUNG_ROUTINES.md](SAMSUNG_ROUTINES.md). Routines không đọc dữ liệu, không thay thế Notification Access và không cần thiết để chạy ứng dụng. Không sideload module không rõ nguồn gốc hoặc tắt toàn bộ cơ chế bảo vệ hệ thống.

## 7. API và quyền riêng tư

[Đặc tả API đầy đủ](docs/API.md). Worker chỉ nhận dữ liệu chuẩn hóa, không kết nối trực tiếp ngân hàng. API xác thực qua header `X-API-Key`. Không đưa khóa vào URL hoặc query string.

| Phương thức | Vai trò |
|---|---|
| POST `/api/transactions` | Ghi một bản ghi hợp lệ, dùng khóa ghi |
| GET `/api/transactions` | Đọc bản ghi, dùng khóa đọc/xóa |
| DELETE `/api/transactions` | Xóa dữ liệu theo điều kiện xác nhận, dùng khóa đọc/xóa; xem đặc tả |

V2.5.1 hỗ trợ thêm `description` và `provider`. Năm trường bắt buộc khi ghi gồm `transactionNumber`, `amount`, `currency`, `type`, `transactionDate`. VND là tiền tệ hiện hỗ trợ. Thời gian là thời điểm quan sát thông báo, không nhất thiết là thời gian thực hiện giao dịch.

Payload cục bộ và khóa ghi được mã hóa khi lưu bằng Android Keystore; metadata hàng đợi không mã hóa. Không lưu hoặc gửi văn bản thông báo thô. Lọc OTP theo quy tắc không phải bảo đảm tuyệt đối. Tạm dừng hoặc tắt đồng bộ không nhất thiết hủy request đang gửi; xóa trên máy không xóa bản ghi D1. Chỉ dùng dữ liệu giả lập trong quá trình đánh giá hệ thống.

### 7.1. Kiểm tra API trực tiếp trên trình duyệt hoặc CMD

Endpoint bản triển khai của chủ dự án:

```text
https://banknoti-lunna.testhungw.workers.dev/api/transactions
```

Mở endpoint trên trình duyệt, hoặc chạy lệnh sau trong CMD/PowerShell:

```powershell
curl.exe -i "https://banknoti-lunna.testhungw.workers.dev/api/transactions"
```

Nếu hai secret runtime hợp lệ, request không có khóa sẽ trả HTTP 401, ví dụ `{"error":"unauthorized"}`. Đây là cơ chế xác thực bình thường, không phải lỗi deploy. HTTP 503 có thể do cấu hình secret; 404 có thể do sai đường dẫn. Worker chưa có giao diện web xem giao dịch tích hợp. Không nhập API key vào thanh địa chỉ hoặc query string.

Các ví dụ tiếp theo chỉ dành cho Worker và D1 thử nghiệm do bạn quản lý, với dữ liệu giả lập. Nếu bạn không phải chủ dự án, thay URL bằng Worker riêng của mình. Không chạy POST trên database đang sử dụng để quản lý dữ liệu thực.

### 7.2. Đọc dữ liệu thử nghiệm bằng PowerShell (GET)

1. Nhấn Windows + R, nhập `powershell`, nhấn Enter.
2. Sao chép và chạy đoạn lệnh sau. Khi PowerShell hỏi, nhập **BANK_READ_KEY** đã tạo ở mục 3. Khóa được che lúc nhập, không xuất hiện trong câu lệnh hoặc URL.

```powershell
$api = "https://banknoti-lunna.testhungw.workers.dev/api/transactions"
$secret = Read-Host "BANK_READ_KEY" -AsSecureString
$key = (New-Object System.Net.NetworkCredential("", $secret)).Password
try {
    Invoke-RestMethod -Method Get -Uri "${api}?limit=10" -Headers @{"X-API-Key"=$key} | ConvertTo-Json -Depth 5
} finally {
    Remove-Variable key,secret -ErrorAction SilentlyContinue
}
```

Nếu database trống, kết quả dự kiến:

```json
{"data":[]}
```

Nếu có dữ liệu giả lập, ví dụ minh họa:

```json
{
  "data": [
    {
      "transactionNumber": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
      "amount": 1000,
      "type": "IN",
      "transactionDate": "2026-12-15T04:00:00.000Z"
    }
  ]
}
```

Đây chỉ là dữ liệu minh họa, không phải kết quả truy vấn thực. GET hỗ trợ `limit` từ 1 đến 200 (mặc định 50) và `type=IN` hoặc `type=OUT`:

| Bộ lọc | Query string |
|---|---|
| 10 bản ghi gần nhất | `?limit=10` |
| Bản ghi chiều vào | `?type=IN&limit=10` |
| Bản ghi chiều ra | `?type=OUT&limit=10` |

Thay query string ở lệnh GET nếu cần. Response V2.3 thêm `description` (null nếu thiếu) bên cạnh 4 trường như ví dụ, không trả `currency`. Không đưa nội dung giao dịch hoặc khóa thật vào ảnh chụp, log hay GitHub.

### 7.3. Kiểm thử ghi bản ghi giả lập (POST)

Chỉ dùng database thử nghiệm riêng. Lệnh sau sẽ tạo một bản ghi giả 1.000 VND, không liên quan đến giao dịch ngân hàng thật. Mở PowerShell, chạy lệnh và nhập **BANK_API_KEY** của môi trường thử nghiệm khi được hỏi.

```powershell
$api = "https://banknoti-lunna.testhungw.workers.dev/api/transactions"
$secret = Read-Host "BANK_API_KEY" -AsSecureString
$key = (New-Object System.Net.NetworkCredential("", $secret)).Password
$body = @{
    transactionNumber = ([guid]::NewGuid().ToString("N") + [guid]::NewGuid().ToString("N"))
    amount = 1000
    currency = "VND"
    type = "IN"
    transactionDate = [DateTime]::UtcNow.ToString("yyyy-MM-ddTHH:mm:ss.fffZ")
} | ConvertTo-Json
try {
    Invoke-RestMethod -Method Post -Uri $api -Headers @{"X-API-Key"=$key} -ContentType "application/json" -Body $body
} finally {
    Remove-Variable key,secret -ErrorAction SilentlyContinue
}
```

Kết quả dự kiến: HTTP 201 với `{"messageStatus":"created"}`. Nếu gửi lại đúng ID, HTTP 200 với `duplicate_ignored`. Dùng GET tại mục 7.2 hoặc D1 Dashboard để kiểm tra bản ghi thử. Nếu HTTP 422, kiểm tra 5 trường bắt buộc và description tùy chọn, ID dạng 64 ký tự hex, amount là số nguyên VND dương (tối đa 10^12), type là IN/OUT và transactionDate là UTC ISO.

### 7.4. Dùng Postman cục bộ (tùy chọn)

1. Mở Postman trên máy, tạo HTTP Request mới, chọn GET.
2. Nhập `https://banknoti-lunna.testhungw.workers.dev/api/transactions` (hoặc endpoint Worker riêng của bạn).
3. Mở Headers, thêm tên `X-API-Key` và giá trị BANK_READ_KEY của môi trường thử nghiệm. Không lưu/chia sẻ secret trong collection hoặc workspace đồng bộ công khai.
4. Nhấn Send. HTTP 200 và JSON có trường `data` là kết quả dự kiến khi cấu hình hợp lệ.
5. Khi thử POST, dùng BANK_API_KEY, header `Content-Type: application/json`, Body → raw → JSON với 5 trường bắt buộc (description tùy chọn trong V2.3) và dữ liệu giả lập như mục 7.3.

### 7.5. Xóa dữ liệu và quản lý khóa

DELETE `/api/transactions?confirm=delete-all` yêu cầu BANK_READ_KEY và xóa toàn bộ bản ghi trong D1, không có thùng rác. Không chạy trên database chứa dữ liệu cần giữ. Xóa cục bộ trong app không xóa D1. Đổi khóa khi bị lộ và cập nhật cấu hình thử nghiệm tương ứng. Không sử dụng bản ghi từ API làm chứng từ hoặc tự động xác nhận thanh toán.

## 8. Xử lý lỗi

| Hiện tượng | Cách kiểm tra |
|---|---|
| Vui lòng điền vào trường này | Dán đủ hai khóa đã tạo ở mục 3 |
| Deploy lỗi | Xem deployment/build log, kiểm tra đúng repo, root và deploy command |
| D1 migration lỗi | Kiểm tra database đã tạo, binding `DB`, database_id và quyền triển khai |
| HTTP 401 | Nếu không gửi khóa thì bình thường; nếu có khóa thì kiểm tra đúng loại secret |
| HTTP 404 | Kiểm tra đúng Worker URL, path `/api/transactions`; root trả 404 là dự kiến |
| HTTP 503 | Kiểm tra hai secret runtime khác nhau, đủ dài và binding DB |
| HTTP 422 | Dữ liệu sai định dạng hoặc thiếu trường bắt buộc hoặc description không hợp lệ |
| HTTP 500 | Kiểm tra Worker logs và cấu trúc database; không log khóa hay dữ liệu nhạy cảm |
| Failed to find package 'tools' | Workflow main đã bỏ package cũ; chạy workflow mới |
| Không tìm thấy APK | Kiểm tra trạng thái build, đăng nhập GitHub và thời hạn artifact |
| APK không cập nhật | Có thể khác chữ ký debug; không gỡ app nếu chưa xử lý dữ liệu |
| Không có bản ghi thử nghiệm | Kiểm tra trạng thái nhận, nguồn giả lập và mẫu parser |
| Không có Bixby Routines | Bỏ qua, không cần chỉnh ROM hay sideload |

Khi báo lỗi, cung cấp tên bước, mã lỗi và log đã loại bỏ secret, số tài khoản, OTP, thông tin riêng tư.

## 9. Build từ mã nguồn và CLI

### 9.1. Clone và build Android trên Windows

Yêu cầu: Git, JDK 17, Android SDK 35, Build Tools 35.0.0 và Gradle 8.9.

```powershell
git clone https://github.com/hunglunnanew/BankNotiAndroid.git
cd BankNotiAndroid
gradle wrapper --gradle-version 8.9
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

Hoặc mở repository bằng Android Studio và dùng script `Build-Android.ps1`. APK đầu ra: `app/build/outputs/apk/debug/app-debug.apk`.

### 9.2. Kiểm thử backend cục bộ

Yêu cầu Node.js 22.13 trở lên:

```powershell
npm install
npm test
```

Test dùng SQLite giả lập D1, không yêu cầu secret hoặc tài khoản ngân hàng thật.

### 9.3. CLI Cloudflare dự phòng

Nếu nút Deploy không tạo/bind D1 đúng, dùng thư mục repository đã clone và Node.js 22.13+. Chỉ tạo database mới nếu chưa có D1 riêng.

```powershell
npm install
npx wrangler login
npx wrangler d1 create banknoti-lunna
```

Điền `database_id` mà Cloudflare trả về trong `wrangler.jsonc`, giữ binding `DB`, `database_name` chính xác và `migrations_dir` hiện tại. Nếu database đã tồn tại, dùng ID đúng của database đó thay vì tạo mới. Kiểm tra tên Worker trong cấu hình để tránh triển khai đè Worker khác.

```powershell
npm run deploy
npx wrangler secret put BANK_API_KEY
npx wrangler secret put BANK_READ_KEY
```

Nhập từng giá trị đã tạo ở mục 3 khi CLI hỏi. Sau đó kiểm tra mục 5. Không commit secret thật vào GitHub.

## 10. Cấu trúc, trạng thái và ghi công

```text
BankNotiAndroid/
├── app/                         # Android Kotlin
├── cloudflare-worker/           # Workers và D1 migrations
├── .github/workflows/           # Build APK và backend tests
├── docs/API.md                  # Hợp đồng API
├── SAMSUNG_ROUTINES.md          # Hướng dẫn Samsung
├── tests/                       # Kiểm thử
├── Build-Android.ps1            # Script build Windows
├── wrangler.jsonc               # Cấu hình Worker
├── package.json                 # Lệnh Node/Wrangler
└── README.md
```

**Trạng thái xác minh:** [GitHub Actions Build APK V2.2](https://github.com/hunglunnanew/BankNotiAndroid/actions/runs/49462513103) đã thành công, gồm unit test và tạo artifact. [REPORT.md](REPORT.md) ghi lại kiểm thử cục bộ ban đầu. Cloudflare Worker, binding DB và migration đã triển khai thành công theo log chủ dự án cung cấp. Chủ dự án đã kiểm thử GET/POST V2.2 thành công, nhưng V2.3 chưa được triển khai hoặc build APK trên GitHub. Chưa xác minh đồng bộ đầu cuối trên Samsung A12 hoặc tương thích parser với mọi ngân hàng/ví. Không coi APK debug là sản phẩm đã kiểm định bảo mật.

Maintainer: [hunglunnanew](https://github.com/hunglunnanew). Tham khảo [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api), Nguyễn Duy Khoa, MIT. Giữ [giấy phép gốc](LICENSE-original-MIT.txt). Backend Android tách riêng dự án iOS.

Tài liệu chính thức: [Deploy to Cloudflare](https://developers.cloudflare.com/workers/platform/deploy-buttons/), [Cloudflare build configuration](https://developers.cloudflare.com/workers/ci-cd/builds/configuration/), [Cloudflare Secrets](https://developers.cloudflare.com/workers/configuration/secrets/), [D1](https://developers.cloudflare.com/d1/get-started/), [GitHub Actions artifacts](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/download-workflow-artifacts), [Android NotificationListenerService](https://developer.android.com/reference/android/service/notification/NotificationListenerService).
