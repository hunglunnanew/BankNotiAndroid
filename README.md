# BankNotiAndroid · Lunna Edition

[![Build APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml/badge.svg)](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml)
[![Backend tests](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/backend-test.yml/badge.svg)](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/backend-test.yml)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-Native-7F52FF)

Nhật ký giao dịch cá nhân từ thông báo Android, có lưu trữ mã hóa cục bộ và đồng bộ tùy chọn lên Cloudflare Workers + D1. Lunna Checkout là công cụ đối chiếu dữ liệu chạy trên máy tính. iPhone có thể sử dụng Phím tắt để kiểm tra kết nối API; chưa có client iOS tương đương APK được phát hành trong repo này.

[![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/hunglunnanew/BankNotiAndroid)

**[Tải APK / Build](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml) · [API](docs/API.md) · [Samsung Routines](SAMSUNG_ROUTINES.md) · [Báo lỗi](https://github.com/hunglunnanew/BankNotiAndroid/issues)**

> [!IMPORTANT]
> Đây là dự án thử nghiệm, không phải API chính thức của ngân hàng. Bản ghi thông báo và trạng thái `matched` không chứng minh tiền đã được ghi có. Chỉ dùng thiết bị, dữ liệu và Worker thuộc quyền quản lý của bạn. Dùng dữ liệu giả lập trên môi trường riêng khi kiểm thử; không chèn giao dịch giả vào sổ giao dịch thật, không dùng thông báo để tự động giao hàng hoặc xác nhận thanh toán. Không sử dụng ứng dụng để thu thập OTP, mật khẩu, mã xác thực, số tài khoản hoặc thông báo thô. Bộ lọc theo mẫu không bảo đảm phát hiện mọi thông tin riêng tư.

## 1. Phiên bản và tính năng

Tài liệu đối chiếu với nhánh `main` tại commit [`d3bed44`](https://github.com/hunglunnanew/BankNotiAndroid/commit/d3bed44351aa5a7b4aac988b4f3c25012f931309). Tên commit V2.5.1 không đồng nghĩa mọi thành phần cùng phiên bản.

| Thành phần | Phiên bản / trạng thái mã nguồn |
| --- | --- |
| Android | 2.5.3, versionCode 28; Android 8.0+ (minSdk 26), targetSdk 32, compileSdk 35 |
| Cloudflare Worker | 2.5.2 trong package.json; schema API 251 |
| D1 | Migrations 0001–0004 |
| Lunna Checkout | Công cụ Python trong `tests api/`, có demo, live đọc API và đối chiếu lịch sử; không thấy version riêng trong mã hiện tại |
| iPhone | Hướng dẫn Phím tắt thủ công bên dưới; chưa có shortcut tương thích được đóng gói trong repo |

- Android nhận thông báo từ các nguồn đã được người dùng chọn; hỗ trợ chọn thủ công ứng dụng tài chính chưa có trong danh mục.
- Parser nhận dạng tiền vào/ra bằng VND; giữ nội dung đã nhận diện tối đa 512 điểm mã Unicode, gồm dấu tiếng Việt và dấu câu. VCB có mẫu `Ref`, Agribank có trường số tiền giao dịch và nội dung, Techcombank có mẫu lời chuyển tiền sau trường số dư.
- Parser Test Lab phân tích mẫu văn bản cục bộ, không phải OCR ảnh, không lưu hoặc gửi giao dịch. Thông báo ẩn chi tiết, không đủ dữ liệu, mơ hồ, chờ xử lý hoặc có mã xác thực có thể bị bỏ qua.
- Room + Android Keystore lưu payload cục bộ; WorkManager gửi lại khi có mạng và được phép đồng bộ. Lịch sử cục bộ có tìm kiếm, lọc và thống kê tối đa 1.000 bản ghi gần nhất.
- Worker xác thực bằng hai khóa tách biệt, tránh ghi trùng, bổ sung trường còn thiếu mà không ghi đè trường đã có. Dữ liệu cũ chỉ được bổ sung nếu trường đó còn trong payload cục bộ và được phép chia sẻ.
- Checkout tạo QR demo, đọc lịch sử tiền vào của Worker và đối chiếu số tiền/mã đơn hoặc toàn bộ nội dung; không phải cổng thanh toán đã xác minh.

## 2. Kiến trúc

```mermaid
flowchart TD
    A[Android: nguồn đã chọn] --> B[Parser và kiểm tra quyền riêng tư]
    B --> C[Room: payload mã hóa]
    C --> D[WorkManager: đồng bộ có sự đồng ý]
    D --> E[Cloudflare Worker]
    E --> F[(D1)]
    G[Checkout Python: localhost] -->|GET với khóa đọc| E
    H[Phím tắt iPhone: kiểm tra API thủ công] -->|GET health với khóa ghi thử nghiệm| E
    G --> I[Trình duyệt localhost]
```

## 3. Bắt đầu nhanh

1. Fork hoặc clone repo về máy của bạn.
2. Triển khai Worker và D1 riêng, tạo hai secret theo mục 4.
3. Build APK hoặc tải artifact phù hợp theo mục 5.
4. Cấu hình URL gốc và khóa ghi trong Android theo mục 6. Thử Parser Test Lab trước.
5. Chạy Checkout demo theo mục 8; nếu cần đọc D1 riêng, cấu hình URL và khóa đọc theo mục 9.
6. Nếu dùng iPhone, xem mục 7 về khả năng và giới hạn của Phím tắt.

Yêu cầu: Android 8.0+; Python 3 (khuyến nghị 3.10+ cho Checkout); Node.js >= 22.13.0 cho backend; Git; nếu build APK cục bộ cần JDK 17, Gradle 8.9, Android SDK 35 và Build Tools 35.0.0. Samsung A12 Android 12 là thiết bị mục tiêu, không cần root. Chưa xác minh tất cả thiết bị/ngân hàng thực tế.

## 4. Deploy Cloudflare Workers + D1

### 4.1. Tạo hai API Key

| Secret | Quyền hiện tại | Nơi dùng |
| --- | --- | --- |
| `BANK_API_KEY` | POST ghi/bổ sung, GET health | Worker; Android; Phím tắt kiểm tra health của môi trường thử nghiệm |
| `BANK_READ_KEY` | GET lịch sử và DELETE toàn bộ | Worker; Checkout Python cục bộ. Đây không phải khóa chỉ đọc thuần túy. |

Dùng hai khóa khác nhau, tạo ngẫu nhiên ít nhất 32 byte. Không dùng mật khẩu ngân hàng. Không gửi khóa qua URL hoặc commit khóa vào Git. Lưu trong trình quản lý mật khẩu.

PowerShell (tạo từng khóa và lưu riêng kết quả):

```powershell
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    foreach ($name in @('BANK_API_KEY','BANK_READ_KEY')) {
        $bytes = New-Object byte[] 32
        $rng.GetBytes($bytes)
        $value = -join ($bytes | ForEach-Object { $_.ToString('x2') })
        Write-Host "$name = $value"
    }
} finally { $rng.Dispose() }
```

Chỉ nhập phần giá trị sau dấu `=` vào trường secret, không chia sẻ ảnh kết quả. Đổi khóa nếu từng bị lộ.

### 4.2. Cách 1: Deploy từ Dashboard

1. Bấm Deploy to Cloudflare ở đầu README. Đăng nhập, kết nối GitHub và chọn repository của bạn.
2. Đặt tên Worker, ví dụ `banknoti-test`. Tạo D1 riêng hoặc chọn đúng D1 hiện hữu; binding phải tên `DB`.
3. Cung cấp hai secret runtime `BANK_API_KEY`, `BANK_READ_KEY` (kiểu Secret). Nếu giao diện chỉ có build variables, bổ sung secret ở Settings → Variables and Secrets sau khi tạo Worker.
4. Root directory là gốc repo. Build command có thể để trống nếu hệ thống tự cài dependencies. Deploy command theo `package.json` là `npm run deploy`, gồm áp dụng migrations remote và deploy Worker.
5. Mở Workers & Pages → Worker → Deployments kiểm tra kết quả. Vào Bindings xác minh `DB` trỏ đúng D1; vào Settings/Variables and Secrets xác minh đủ hai secret runtime.

Nút Deploy có thể tạo một repo riêng. Các lần cập nhật sau phải dùng repo/nhánh thực sự liên kết với Worker hoặc deploy bằng CLI. Đừng tạo database mới chỉ vì cập nhật phiên bản.

### 4.3. Cách 2: Wrangler CLI trên Windows

```powershell
git clone https://github.com/hunglunnanew/BankNotiAndroid.git
cd BankNotiAndroid
npm.cmd ci
npx.cmd wrangler login
```

Nếu chưa có D1 thử nghiệm:

```powershell
npx.cmd wrangler d1 create banknoti-test
```

Mở `wrangler.jsonc` tại thư mục gốc. Đổi `name` và điền `database_name`, `database_id` tương ứng với D1 của bạn. Không dùng ID minh họa; giữ nguyên tên binding `DB`, entrypoint và migrations_dir.

```jsonc
{
  "name": "banknoti-test",
  "main": "cloudflare-worker/src/index.js",
  "compatibility_date": "2025-01-01",
  "observability": { "enabled": false },
  "d1_databases": [{
    "binding": "DB",
    "database_name": "banknoti-test",
    "database_id": "YOUR_D1_DATABASE_ID",
    "migrations_dir": "cloudflare-worker/migrations"
  }]
}
```

Sau khi xác nhận đúng database thử nghiệm:

```powershell
npm.cmd test
npm.cmd run deploy
npx.cmd wrangler secret put BANK_API_KEY
npx.cmd wrangler secret put BANK_READ_KEY
```

Wrangler hỏi giá trị từng secret; nhập đúng khóa. Nếu Worker đã triển khai, kiểm tra tên Worker và binding trước khi chạy. Migration `0004_full_description.sql` thay cột description có giới hạn 120 bằng 512, giữ dữ liệu cũ; không ALTER thủ công thêm lần nữa. Sao lưu và kiểm tra migration trên môi trường thử nghiệm trước khi cập nhật D1 cần giữ dữ liệu. Lệnh `npm run deploy` chạy migration rồi deploy, không tự tạo D1 mới.

### 4.4. Lấy URL và kiểm tra kết nối

Workers & Pages → chọn Worker → Overview / Domains & Routes → sao chép URL `workers.dev`. Ví dụ minh họa:

| Nơi cấu hình | URL cần nhập |
| --- | --- |
| Android | `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev` |
| API giao dịch | `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/transactions` |
| Health | `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/health` |
| Checkout | `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/transactions?type=IN&limit=200` |

URL minh họa phải thay bằng URL của Worker do bạn quản lý. Mã Checkout hiện có URL mặc định của tác giả; không dùng nguyên URL đó với khóa của bạn. Xem mục 9.

Kiểm tra endpoint không cần nhập khóa:

```powershell
$base = 'https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev'
curl.exe -i "$base/api/transactions"
```

HTTP 401 là bình thường khi chưa có khóa. GET `/api/health` với khóa ghi hợp lệ cần trả `{"status":"ok","schema":251}`; HTTP 503 có thể do thiếu secret, D1 binding hoặc migration 0004. Kiểm tra D1 → Console với `PRAGMA table_info(transactions);` và bảng `d1_migrations`. Root `/` có thể trả 404.

## 5. Tải và build APK

### 5.1. GitHub Actions

1. Mở [Actions → Build APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml).
2. Workflow APK chỉ chạy khi được kích hoạt thủ công. Chọn Run workflow → branch `main` → Run workflow (cần quyền repo).
3. Khi lượt chạy thành công, mở Artifacts → `BankNotiAndroid-debug` → tải ZIP, giải nén lấy `app-debug.apk`. Artifact được lưu 30 ngày.
4. Đối chiếu commit và phiên bản; không lấy artifact cũ rồi coi là 2.5.3. APK debug có thể khác chữ ký giữa các lần build.

### 5.2. Build cục bộ

Từ thư mục gốc, cài JDK 17, SDK 35, Build Tools 35.0.0 và Gradle 8.9. Mở repo bằng Android Studio hoặc PowerShell:

```powershell
gradle wrapper --gradle-version 8.9
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

Có thể dùng `Build-Android.ps1` nếu chính sách PowerShell và môi trường cho phép. APK ở `app/build/outputs/apk/debug/app-debug.apk`. Để nâng cấp cần cùng applicationId và chữ ký; sao lưu dữ liệu trước, không gỡ app cũ chỉ để xử lý lỗi chữ ký. Cài đặt APK debug chỉ trên thiết bị kiểm thử do mình quản lý.

## 6. Cấu hình Android

1. Mở BankNotiAndroid → **Chọn ngân hàng / ví điện tử của bạn** → chọn đúng ứng dụng tài chính của bạn → **Lưu lựa chọn**. Nếu thiếu ứng dụng, bật **Hiện cả ứng dụng chưa nhận diện**. Nguồn chưa chọn bị bỏ qua.
2. Mở **Parser Test Lab · dữ liệu giả lập** → chọn mẫu VCB/TPBank/Agribank/Techcombank hoặc mẫu tự nhập đã loại thông tin riêng tư → **Phân tích cục bộ**. Không cần cấp quyền thông báo cho bước này.
3. Nếu chỉ muốn ghi nhật ký cục bộ, giữ đồng bộ tắt. Nếu sử dụng Notification Access, đọc phạm vi quyền toàn hệ thống, chỉ cấp trên thiết bị của mình và bật nhận trong **Cài đặt quyền riêng tư**.
4. Trong Cloudflare Worker, nhập URL gốc HTTPS `.workers.dev` (không kèm `/api/transactions`, query, port hoặc path) và `BANK_API_KEY` của Worker riêng.
5. Nhấn **Lưu cấu hình / thiết lập** → đọc danh sách trường được chia sẻ → **Đồng ý đồng bộ** nếu muốn. Nếu chưa muốn gửi, chọn **Để sau**. Thay URL hoặc khóa sẽ yêu cầu bật lại đồng bộ.
6. Nhấn **Kiểm tra kết nối API (không ghi)**. Nút này gọi health, không tạo giao dịch.
7. **Lịch sử trên thiết bị**: tìm nội dung, lọc chiều/ngày/số tiền, xem trạng thái. **Gửi lại giao dịch đang chờ** sẽ lên lịch lại các bản ghi chưa gửi hoặc lỗi. Tắt nhận/đồng bộ trong Cài đặt quyền riêng tư khi không cần.

Khi nâng cấp từ V2.4, schema Room 1 → 2 chuyển bản ghi SENT cũ sang hàng đợi bổ sung; endpoint enrich chỉ điền trường D1 còn trống và không tạo lại dòng đã bị xóa. Không thể khôi phục phần văn bản mà parser trước đây không lưu. Các từ chối chia sẻ cũ vẫn được tôn trọng. Nội dung bị chặn, quá dài hoặc mơ hồ có thể không xuất hiện trên D1.

Samsung A12: xem [SAMSUNG_ROUTINES.md](SAMSUNG_ROUTINES.md). Bixby Routines tùy firmware, không thay Notification Access hoặc WorkManager. Không cần root, chỉnh ROM hay vô hiệu hóa bảo vệ hệ thống.

## 7. iPhone: Phím tắt (Shortcuts)

### 7.1. Phạm vi tương thích

Dự án tham khảo [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api) của Nguyễn Duy Khoa. README upstream có phím tắt ACB ONE và video hướng dẫn, nhưng đó là hệ thống khác: gửi `rawText`, sử dụng ID MD5 và hợp đồng xác thực khác. Worker BankNotiAndroid hiện không nhận `rawText` hoặc ID MD5; chỉ đổi URL của phím tắt cũ sẽ gặp 422. Không nhập khóa BankNotiAndroid vào shortcut tải từ nguồn chưa kiểm tra.

Apple có tài liệu [Notification trigger trên iOS 27](https://support.apple.com/en-by/guide/shortcuts/apd932ff833f/10.0/ios/27) với lựa chọn ứng dụng và bộ lọc tiêu đề/nội dung. Khả năng trên thiết bị, phiên bản iOS và từng app có thể khác. Trigger App mở/đóng không phải trigger nhận thông báo. Repo hiện chưa có parser iOS, chưa có shortcut được kiểm thử đầu cuối, không có file `.shortcut` hoặc link iCloud riêng. Không tuyên bố tự động đọc được mọi thông báo ngân hàng trên iOS.

### 7.2. Tạo phím tắt kiểm tra kết nối (không ghi dữ liệu)

Dùng Worker thử nghiệm riêng, không dùng khóa production. Các nhãn có thể khác tùy ngôn ngữ/iOS.

1. Mở **Phím tắt (Shortcuts)** → tab Phím tắt → `+` → đặt tên `BankNoti - Kiểm tra API`.
2. Thêm hành động **URL**, nhập `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/health` và thay hostname bằng URL thực của Worker thử nghiệm.
3. Thêm **Yêu cầu nhập liệu (Ask for Input)**, loại Văn bản (Text), lời nhắc `BANK_API_KEY thử nghiệm`. Không lưu khóa vào shortcut chia sẻ.
4. Thêm **Lấy nội dung của URL (Get Contents of URL)**. Chọn biến từ hành động URL làm URL. Mở tùy chọn nâng cao: Method = GET; Headers = `X-API-Key` với giá trị biến Ask for Input. Không thêm khóa vào URL.
5. Thêm **Hiển thị kết quả (Show Result)**, chọn đầu ra của Get Contents of URL.
6. Chạy thủ công, nhập khóa ghi thử nghiệm khi được hỏi. Cho phép kết nối tới đúng hostname nếu iOS hỏi. Kết quả dự kiến `{"status":"ok","schema":251}`. Không có bản ghi D1 mới.
7. Nếu đổi Worker, mở phím tắt, sửa hành động URL ở bước 2, rồi chạy lại với khóa thuộc Worker mới. 401: sai khóa; 503: kiểm tra secrets, DB và migration; 404: kiểm tra path.

Tham khảo Apple: [Gửi yêu cầu API trong Shortcuts](https://support.apple.com/en-lamr/guide/shortcuts/apd58d46713f/ios).

### 7.3. Định hướng tích hợp iOS

Có thể phát triển client iOS riêng để nhập hoặc nhận dữ liệu giao dịch từ nguồn được phép, xử lý cục bộ và xác nhận các trường được chia sẻ trước khi gửi. Hợp đồng payload xem mục 10. Chỉ thử với dữ liệu giả lập trên Worker/D1 riêng. Không tự động chuyển tiếp thông báo ngân hàng thô, OTP hoặc mã xác thực. Không dùng thông báo làm bằng chứng thanh toán. Bản README này không bổ sung parser iOS hay mã thực thi, và không xác nhận phím tắt upstream tương thích với API mới.

## 8. Chạy Lunna Checkout trong thư mục `tests api`

### 8.1. Chạy demo không cần Cloudflare

Từ thư mục repo đã clone, mở PowerShell:

```powershell
Set-Location '.\tests api'
py -m pip install -r requirements.txt
py server.py
```

Nếu `py` không có, dùng `python` tương ứng bản Python đã cài. Mở [http://127.0.0.1:8765](http://127.0.0.1:8765). Nhập số tiền demo, tạo QR và dùng nút **Giả lập thanh toán thành công**. Demo không đọc/ghi Cloudflare, không cần `key.txt`, QR chỉ chứa dữ liệu giả lập. Không dùng QR demo để chuyển tiền. Đơn nằm trong RAM, hết hạn sau 10 phút và mất khi server khởi động lại.

Dừng server: `Ctrl+C`. Đổi cổng nếu 8765 đang được sử dụng:

```powershell
py server.py --port 8766
```

Sau đó mở `http://127.0.0.1:8766`. Server chỉ bind `127.0.0.1`, không triển khai công khai hoặc chuyển tiếp cổng vì endpoint lịch sử local không có lớp đăng nhập riêng.

### 8.2. Kiểm thử tự động Checkout

Chạy ở thư mục gốc repo:

```powershell
py -m pip install -r '.\tests api\requirements.txt'
py -m unittest discover -s tests -p 'test_checkout_history.py' -v
```

Bộ test dùng fixture trong bộ nhớ để kiểm tra so toàn bộ nội dung, mã đơn, thiếu nội dung, sai số tiền, nhiều ứng viên và bản ghi cũ. Không cần API Key, không tạo giao dịch thực.

## 9. Đổi URL, khóa và cấu hình Checkout đọc API

Chế độ `--live` là chế độ đọc dữ liệu Worker thật do bạn cấu hình, không phải chứng nhận thanh toán. Nếu kiểm thử logic với dữ liệu giả, dùng Worker/D1 thử nghiệm riêng. Không tạo đơn thanh toán thực để kiểm tra. Chỉ dùng trang local và dữ liệu được phép xem.

### 9.1. Đổi URL Worker

Mở `tests api/server.py` bằng trình soạn thảo. Tìm biến `API` ở đầu file (hiện là một URL cố định, chưa có tham số dòng lệnh `--api-url`). Thay bằng URL Worker riêng:

```python
API = 'https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/transactions?type=IN&limit=200'
```

Giữ `type=IN&limit=200` nếu muốn xem tiền vào giống giao diện hiện tại. `limit` tối đa 200, không phải toàn bộ D1. Lưu file và khởi động lại server sau khi thay URL.

### 9.2. Tạo key.txt trên máy

```powershell
Set-Location '.\tests api'
if (!(Test-Path '.\key.txt')) { Copy-Item '.\key.txt.example' '.\key.txt' }
notepad.exe '.\key.txt'
```

File chỉ có một dòng khóa đọc của Worker vừa cấu hình (có thể dùng `BANK_READ_KEY=...` hoặc giá trị thuần). Không dùng khóa ghi; không lưu khóa thật trong `key.txt.example`, `server.py`, JS hay README. `key.txt` được `.gitignore` loại trừ. Lưu rồi đóng Notepad. Khóa đọc hiện cũng có quyền xóa D1, vì vậy chỉ lưu ở máy đáng tin cậy, không đưa lên trình duyệt/client công khai.

### 9.3. Kiểm tra kết nối và đọc lịch sử

```powershell
py server.py --live
```

Server kiểm tra GET trước khi khởi động. Nếu hợp lệ, terminal in `API read OK` và số bản ghi, không in nội dung/khóa. Mở `http://127.0.0.1:8765`; mục **Đối chiếu lịch sử Cloudflare** → **Tải lịch sử** → chọn bản ghi → nhập số tiền dự kiến và nội dung dự kiến → **Đối chiếu giao dịch**.

- **So toàn bộ nội dung**: so sánh có dấu, hoa/thường, khoảng trắng, dấu câu; chuẩn hóa Unicode NFC và xuống dòng. Không có memo thì kết quả nội dung là chưa xác định.
- **Tìm mã đơn do trang này tạo**: so mã `DH` cộng 10 chữ cái theo mẫu của Checkout.
- Đối chiếu lịch sử là thao tác đọc và không xác nhận đơn mới. Chỉ có tối đa 200 bản ghi IN gần nhất từ API hiện tại.
- `--live` có thể tạo URL QR VietQR dựa trên cấu hình người nhận. Không bấm tạo QR nếu chỉ muốn xem lịch sử. Không sử dụng thông tin người nhận mặc định; nếu phát triển tiếp, cấu hình riêng `RECEIVER` trong `server.py` và loại bỏ giá trị mẫu/giá trị cá nhân hardcode trong `index.html`. Khi bấm tạo QR live, trình duyệt gửi thông tin người nhận, số tiền và mã đơn tới dịch vụ ảnh VietQR. Mã hiện tại không có hộp thoại xác nhận riêng trước yêu cầu ảnh; cần bổ sung sự đồng ý rõ ràng nếu phát triển tính năng này. Không nhập dữ liệu của người khác. Không công khai các trường này trong repo.

### 9.4. Trạng thái của Checkout

| Trạng thái | Ý nghĩa |
| --- | --- |
| `waiting` | Chưa thấy ứng viên trong tập dữ liệu đang kiểm tra |
| `review` | Sai/thiếu nội dung hoặc số tiền, hoặc có nhiều ứng viên |
| `matched` | Một ứng viên có số tiền và mã đơn khớp; không xác nhận thanh toán |
| `expired` | Đơn đang chờ đã hết hạn |
| `demo_success` | Thành công giả lập, chỉ trong demo |

Mã hiện tại loại bản ghi có sẵn khi tạo đơn, giới hạn thời gian, hướng IN và đọc lại mỗi khoảng 4 giây. Chỉ dùng kết quả làm gợi ý đối chiếu; không dùng để xác minh tiền thật. Đơn lưu trong RAM, tối đa 30 đơn; chưa có sổ đơn bền vững, xác thực webhook ngân hàng, cơ chế đảm bảo một giao dịch chỉ thanh toán một đơn hoặc phân quyền nhiều người dùng.

## 10. Hợp đồng API

Xem [docs/API.md](docs/API.md). Mọi yêu cầu xác thực qua header `X-API-Key`, không chấp nhận key trong query. Worker không nhận `rawText`. Dữ liệu thời gian của Android là thời điểm quan sát thông báo.

| Method / Path | Secret | Công dụng |
| --- | --- | --- |
| GET `/api/health` | BANK_API_KEY | Kiểm tra schema 251, migration 0004, không ghi |
| GET `/api/transactions?limit=50&type=IN` | BANK_READ_KEY | Đọc bản ghi, lọc IN/OUT tùy chọn, limit 1–200 |
| POST `/api/transactions` | BANK_API_KEY | Ghi hoặc bổ sung trường còn thiếu; dùng dữ liệu giả lập trên D1 thử nghiệm khi phát triển |
| POST `/api/transactions/enrich` | BANK_API_KEY | Chỉ bổ sung description/provider còn trống của dòng có cùng ID, tiền, chiều, thời điểm |
| DELETE `/api/transactions?confirm=delete-all` | BANK_READ_KEY | Xóa toàn bộ D1, không có hoàn tác trong app; không phải chức năng sửa/xóa một giao dịch |

Payload: `transactionNumber` (64 ký tự hex viết thường), `amount` (số nguyên dương <= 10^12), `currency` (`VND`), `type` (`IN`/`OUT`), `transactionDate` (UTC ISO 8601 có Z). Tùy chọn `description` (1–512 điểm mã Unicode, phải qua kiểm tra riêng tư) và `provider` (ID danh mục). Khi thiếu trường tùy chọn, bỏ trường thay vì gửi null. Tối đa 8 KiB request. D1 có thể trả null ở GET khi trường chưa có. Không tự tạo bản ghi giả trong dữ liệu live để khớp đơn hàng.

Đọc lịch sử thử nghiệm bằng PowerShell từ Worker riêng:

```powershell
$base = 'https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev'
$secret = Read-Host 'BANK_READ_KEY' -AsSecureString
$key = (New-Object System.Net.NetworkCredential('', $secret)).Password
try {
    $result = Invoke-RestMethod -Method GET -Uri "$base/api/transactions?type=IN&limit=20" -Headers @{'X-API-Key'=$key}
    $result.data | Format-Table transactionDate,amount,currency,type,provider,description -Wrap
} finally { Remove-Variable key,secret -ErrorAction SilentlyContinue }
```

Không chia sẻ đầu ra có dữ liệu cá nhân. Kết quả chỉ chứa các bản ghi trả về theo giới hạn. Backend test dùng SQLite trong bộ nhớ, không cần key thật.

## 11. Xử lý lỗi

| Hiện tượng | Kiểm tra |
| --- | --- |
| 401 | Đúng khóa, đúng loại, đúng Worker; không có khóa trong URL |
| 403 | Quyền truy cập/lớp bảo vệ Worker; không tắt bảo vệ chung |
| 404 | URL/path hoặc Worker cũ; root 404 là bình thường |
| 413 / 415 | Request quá 8 KiB / sai Content-Type |
| 422 | Thiếu/sai trường, ID không phải 64 hex, gửi rawText, memo bị chặn hoặc provider ngoài danh mục |
| 500 / 503 | Binding DB, secret runtime, migration 0004, kiểm tra đúng D1 |
| `key.txt` không hợp lệ | Đúng thư mục `tests api`, một dòng khóa đọc, không phải giá trị mẫu |
| Checkout không thấy dữ liệu | Đúng URL, mode live, endpoint IN, giới hạn 200, thử diagnostics hoặc tải lại lịch sử |
| APK có memo nhưng D1 trống | Phiên bản Worker/migration, quyền đồng bộ, PENDING/FAILED, từ chối chia sẻ cũ, trường đã có không ghi đè |
| Không nhận thông báo | Nguồn đã chọn, trạng thái nhận, quyền Android, thông báo có đầy đủ nội dung hay không |
| APK không cài đè | Chữ ký, applicationId, versionCode; sao lưu trước khi xử lý |
| Python không tìm module | Cài requirements bằng đúng Python chạy server |
| Port đã dùng | Dừng phiên bản đang chạy hoặc `--port 8766` |

## 12. Cấu trúc repo, kiểm thử, cập nhật Git

```text
BankNotiAndroid/
├── app/                        # Kotlin, Room, WorkManager, UI và unit test
├── cloudflare-worker/
│   ├── src/                    # Worker, danh mục provider
│   └── migrations/             # 0001_init ... 0004_full_description
├── tests api/                  # Python + HTML/CSS/JS, Checkout và lịch sử
│   ├── server.py               # URL API, cấu hình, local HTTP server
│   ├── app.js / history.js     # Giao diện và đối chiếu
│   ├── index.html / style.css
│   ├── requirements.txt
│   └── key.txt.example         # Mẫu, key.txt thật không commit
├── tests/                      # ParserCheck, worker.test.mjs, test_checkout_history.py
├── .github/workflows/          # APK thủ công, backend CI khi push/PR
├── docs/API.md
├── SAMSUNG_ROUTINES.md
├── V2.3-UPDATE.md / V2.4-UPDATE.md / V2.5-UPDATE.md
├── Build-Android.ps1
├── package.json
└── wrangler.jsonc
```

Backend test: `npm.cmd test`. Android test: `gradle :app:testDebugUnitTest` (hoặc wrapper). Checkout test: mục 8.2. `ParserCheck.kt` là bộ kiểm tra Kotlin độc lập. Không tuyên bố đã chạy test hoặc build APK cho commit mới chỉ dựa trên việc đọc mã nguồn; kiểm tra [Actions](https://github.com/hunglunnanew/BankNotiAndroid/actions) của đúng commit. Workflow backend không bao gồm Python checkout; chạy riêng. Tài liệu này không sửa mã thực thi, không deploy, không ghi dữ liệu.

Khi cập nhật chỉ README, không stage tất cả:

```powershell
git status
git check-ignore -v -- 'tests api/key.txt'
git ls-files -- ':(glob)**/key.txt'
git add -- README.md
git diff --cached --stat
git commit -m 'docs: rewrite README with Android, iOS and Checkout setup'
git push origin main
```

Trước khi commit, bảo đảm staging chỉ có README.md; nếu có file khác đã stage, xử lý riêng trước khi chạy commit. Kiểm tra không có secret trong diff và `key.txt.example` chỉ chứa placeholder. `.gitignore` không xóa bí mật đã có trong lịch sử Git; nếu lộ, đổi khóa và xử lý lịch sử phù hợp. Không công khai dữ liệu ngân hàng cá nhân, file export, ảnh thông báo hoặc log có thông tin riêng tư. Không xóa dữ liệu thật để kiểm thử.

## 13. Ghi công và tài liệu

Maintainer: [hunglunnanew](https://github.com/hunglunnanew). Tham khảo [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api), Nguyễn Duy Khoa (MIT). Giữ nguyên [NOTICE.txt](NOTICE.txt) và [LICENSE-original-MIT.txt](LICENSE-original-MIT.txt) khi phân phối phần mã được chuyển thể.

Tài liệu: [Cloudflare Workers](https://developers.cloudflare.com/workers/), [D1](https://developers.cloudflare.com/d1/), [Secrets](https://developers.cloudflare.com/workers/configuration/secrets/), [Deploy to Cloudflare](https://developers.cloudflare.com/workers/platform/deploy-buttons/), [Android NotificationListenerService](https://developer.android.com/reference/android/service/notification/NotificationListenerService), [GitHub Actions artifacts](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/download-workflow-artifacts), [Apple Shortcuts API](https://support.apple.com/en-lamr/guide/shortcuts/apd58d46713f/ios), [Apple event triggers iOS 27](https://support.apple.com/en-by/guide/shortcuts/apd932ff833f/10.0/ios/27).
