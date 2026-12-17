<div align="center">

# Lunna Banking Hub

**BankNotiAndroid · Nhật ký giao dịch · Checkout · Developer Sandbox**

[![Build APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml/badge.svg)](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml)
[![Backend tests](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/backend-test.yml/badge.svg)](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/backend-test.yml)
![Android](https://img.shields.io/badge/Android-2.5.3-3DDC84?logo=android&logoColor=white)
![Worker](https://img.shields.io/badge/Worker-2.5.2-F38020?logo=cloudflare&logoColor=white)
![Hub](https://img.shields.io/badge/Hub-3.1_Sandbox-536DFE)

Nhận diện giao dịch từ thông báo Android, lưu nhật ký cá nhân, đồng bộ tùy chọn qua Cloudflare và kiểm thử tích hợp đơn hàng với Dashboard V3.1.

**[Tải APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml) · [Triển khai Worker](#cloudflare) · [Chạy Dashboard](#dashboard) · [Tích hợp API](#integration) · [Tích hợp bằng AI](#ai-integration) · [Báo lỗi](https://github.com/hunglunnanew/BankNotiAndroid/issues)**

</div>

> [!IMPORTANT]
> Dự án thử nghiệm, không phải API chính thức của ngân hàng hay cổng thanh toán production. `matched` chỉ nghĩa là khớp nhật ký; `SIMULATED_SUCCESS` chỉ là mô phỏng. Chỉ xác nhận thanh toán thật từ nguồn xác minh độc lập, chính thức. Chỉ xử lý dữ liệu và thiết bị thuộc quyền quản lý của bạn. Không thu thập OTP, mật khẩu, mã xác thực hoặc chuyển tiếp thông báo thô. Không đưa dữ liệu giả vào sổ giao dịch thật.

## Mục lục

[1. Tổng quan](#overview) · [2. Cài đặt nhanh V3.1](#dashboard) · [3. Sử dụng Dashboard](#admin) · [4. API & Webhook](#integration) · [5. Cloudflare](#cloudflare) · [6. Android](#android) · [7. iPhone](#ios) · [8. Checkout cũ & đổi URL](#checkout) · [9. Kiểm thử](#testing) · [10. Lỗi thường gặp](#troubleshooting) · [11. Bảo mật, Git & cấu trúc](#maintenance) · [12. Hướng dẫn AI tích hợp website](#ai-integration)

<a id="overview"></a>
## 1. Tổng quan

| Thành phần | Phiên bản | Tính năng |
| --- | --- | --- |
| Android APK | **2.5.3** · code 28 | Parser thông báo, lịch sử cục bộ, đồng bộ nền tùy chọn |
| Cloudflare Worker | **2.5.2** · schema 251 | API nhật ký, D1, chống trùng và bổ sung trường thiếu |
| Lunna Checkout V2 | `tests api/server.py` | QR demo, đọc D1 và đối chiếu lịch sử |
| Lunna Banking Hub | **3.1.0-sandbox** | Dashboard, đơn hàng, Merchant, API Key, webhook local, backup |
| iPhone Shortcuts | Hướng dẫn thủ công | Kiểm tra health của Worker thử nghiệm; chưa có client tự động |

V3.1 kế thừa V3.0.2, tích hợp ngay trong `tests api`, **không cần thư mục `v3`, build lại APK hoặc deploy lại Worker** nếu hệ thống V2 đang hoạt động đúng phiên bản. Các module Android và Cloudflare không bị thay đổi bởi bản nâng cấp Dashboard.

```mermaid
flowchart LR
    A[Android] --> B[Parser + Room mã hóa]
    B -->|Đồng bộ có sự đồng ý| C[Cloudflare Worker]
    C --> D[(D1 nhật ký)]
    E[Checkout V2 · 8765] -->|GET nhật ký| C
    F[iPhone · health thủ công] --> C
    G[Dashboard + Checkout V3 · 8766] --> H[(SQLite sandbox)]
    I[Website thử nghiệm / SDK local] --> G
    G -->|Webhook sandbox HMAC| J[Receiver local · 8768]
```

Hai nhánh dữ liệu độc lập. V3.1 chưa đọc trực tiếp D1, chưa có QR chuyển tiền thật, quản lý thiết bị thực, phím tắt iOS tự động, hay adapter xác minh thanh toán live.

**Yêu cầu:** Windows PowerShell 5.1 hoặc mới hơn, Git, Python 3.10+; Node.js ≥22.13 cho Worker và kiểm thử. Android 8.0+ (minSdk 26); build APK cần JDK 17, Gradle 8.9, SDK 35, Build Tools 35.0.0. Samsung A12 Android 12 không cần root.

<a id="dashboard"></a>
## 2. Cài đặt và chạy V3.1

### Cập nhật từ V2 hoặc V3.0.x

Tải mã nguồn hoặc clone repository. Nếu dùng ZIP nâng cấp V3.1, giải nén vào **gốc repo**, hợp nhất `tests api/` và `.github/`. Không xóa `key.txt`, `data/`, hoặc các file Checkout cũ. Nếu repo đã có V3.1 thì không cần giải nén lần nữa.

```powershell
# Chỉ clone nếu chưa có repository
# git clone https://github.com/hunglunnanew/BankNotiAndroid.git

# Sửa đường dẫn cho đúng thư mục của bạn
$repo = 'C:\Users\ASUS\Desktop\BankNotiAndroid_GitHub - Copy'
Set-Location -LiteralPath $repo -ErrorAction Stop
Set-Location -LiteralPath 'tests api' -ErrorAction Stop
py --version
py install_gateway.py
```

Installer bổ sung nhánh `--v3` vào `server.py`; chạy lại không nhân đôi nhánh. Nếu phiên bản cũ không có cấu trúc hỗ trợ, installer báo lỗi thay vì ghi đè toàn bộ file.

### Tạo khóa quản trị (một lần)

```powershell
py server.py --v3 admin-key
```

Lưu khóa `lunna_admin_...` trong trình quản lý mật khẩu. **Chạy lại lệnh sẽ xoay vòng khóa và vô hiệu khóa admin trước đó.** Không dùng khóa Cloudflare ở đây.

### Khởi động (mỗi lần sử dụng)

```powershell
py server.py --v3 serve
```

Mở [Dashboard V3.1](http://127.0.0.1:8766/admin), nhập khóa admin. Giữ cửa sổ server mở; `Ctrl+C` để dừng. Nếu chạy từ thư mục khác, dùng đường dẫn tuyệt đối hoặc gọi `gateway_server.py` trực tiếp:

```powershell
py 'C:\Users\ASUS\Desktop\BankNotiAndroid_GitHub - Copy\tests api\gateway_server.py' serve
```

| Địa chỉ mặc định | Chức năng |
| --- | --- |
| [127.0.0.1:8766/admin](http://127.0.0.1:8766/admin) | Dashboard quản trị V3.1 |
| [127.0.0.1:8766/](http://127.0.0.1:8766/) | Tạo và thử đơn sandbox |
| [127.0.0.1:8766/api/v3/health](http://127.0.0.1:8766/api/v3/health) | Health không cần khóa |
| [127.0.0.1:8765/](http://127.0.0.1:8765/) | Checkout V2, chạy riêng |
| `127.0.0.1:8768` | Receiver webhook thử nghiệm |

Server chỉ lắng nghe loopback trên PC; không mở port ra Internet. `localhost` trên iPhone không phải localhost của PC. Có thể đổi cổng V3 bằng `py server.py --v3 serve --port 8877`.

<a id="admin"></a>
## 3. Sử dụng Dashboard

| Mục | Công dụng |
| --- | --- |
| Tổng quan | Số website, đơn, khóa và sự kiện; thống kê sandbox |
| Đơn hàng | Lọc theo website/trạng thái, tìm mã, phân trang, mở trang đơn |
| Website / Merchant | Tạo website thử nghiệm; lưu signing secret khi được cấp |
| API Key | Cấp quyền theo scope, xem metadata, thu hồi khóa |
| Webhook & sự kiện | Cấu hình receiver local, theo dõi cursor và sự kiện chờ |
| Tích hợp / API | Ví dụ tích hợp local, Playground GET health/orders/events |
| Hệ thống | Health, backup SQLite và nhật ký thao tác quản trị |

**Thử một đơn hoàn chỉnh:** tạo Merchant `demo-shop` trong Dashboard nếu chưa có → lưu signing secret → tạo merchant key với các scope `orders:read`, `orders:write`, `sandbox:simulate`, `events:read` → mở trang `/` → nhập merchant key, mã `DEMO-001`, số tiền mô phỏng `50000` → tạo đơn → thử Giả lập hoặc Hủy trên các đơn khác nhau. Trở lại Dashboard để kiểm tra danh sách và bộ lọc. Không chuyển tiền thật.

| Trạng thái V3 | Ý nghĩa |
| --- | --- |
| `PENDING` | Đang chờ mô phỏng |
| `SIMULATED_SUCCESS` | Hoàn tất mô phỏng, không xác minh tiền thật |
| `CANCELLED` | Đã hủy |
| `EXPIRED` | Hết hạn |

Khóa admin chỉ giữ trong bộ nhớ phiên trang, không dùng cho API merchant. Sau khi tải lại có thể cần đăng nhập lại. Dùng nút khóa màn hình khi rời máy. Dark Mode và responsive đã được triển khai; cần kiểm tra giao diện thực tế trên trình duyệt của bạn.

<a id="integration"></a>
## 4. Tích hợp website qua API & Webhook (sandbox)

### REST API V3

Base URL: `http://127.0.0.1:8766`. Dùng từ backend của website thử nghiệm trên cùng máy; không nhúng API Key vào JavaScript public, không dùng sandbox để giao hàng. Header `X-Lunna-Key` xác thực merchant. Admin dùng header riêng `X-Lunna-Admin` và prefix `/api/v3/admin/`.

| Method | Endpoint dưới `/api/v3` | Quyền |
| --- | --- | --- |
| GET | `/health` | Public |
| POST | `/orders` | orders:write |
| GET | `/orders?limit=50&offset=0` | orders:read |
| GET | `/orders/{id}` | orders:read |
| POST | `/orders/{id}/cancel` | orders:write |
| POST | `/orders/{id}/simulate` | sandbox:simulate |
| GET | `/events?after=0&limit=50` | events:read |
| GET | `/public/{token}` | Token checkout public sandbox |

Tạo đơn bằng PowerShell trong cửa sổ khác, sau khi Gateway đang chạy. Dùng khóa merchant có quyền tạo/đọc đơn, không phải khóa admin hoặc BANK_API_KEY:

```powershell
$base = 'http://127.0.0.1:8766'
$secure = Read-Host 'Merchant sandbox key' -AsSecureString
$key = (New-Object System.Net.NetworkCredential('', $secure)).Password
try {
    $headers = @{'X-Lunna-Key' = $key}
    $body = @{
        orderId = ('DEMO-' + [guid]::NewGuid().ToString('N'))
        amount = 50000
        mode = 'sandbox'
        expiresIn = 600
    } | ConvertTo-Json
    $order = Invoke-RestMethod -Method POST -Uri "$base/api/v3/orders" `
        -Headers $headers -ContentType 'application/json' -Body $body
    $order | ConvertTo-Json -Depth 5
    Invoke-RestMethod -Uri "$base/api/v3/orders/$($order.id)" -Headers $headers
} finally { Remove-Variable key,secure,headers -ErrorAction SilentlyContinue }
```

`orderId` là mã đơn phía website (1–64 ký tự ASCII chữ, số, `_`, `-`); số tiền mô phỏng nguyên từ 1.000 đến 100.000.000 VND; thời hạn 60–3600 giây (mặc định 600). Phản hồi gồm `id`, `external_id`, `amount`, `status`, `mode`, `verified`, `checkoutPath`, thời điểm tạo/hết hạn. Dùng `id` nội bộ khi truy vấn chi tiết, dùng `checkoutPath` cho trang checkout sandbox. Gửi lại cùng mã đơn và cùng dữ liệu không tạo thêm đơn (201 lần đầu, 200 khi retry hợp lệ). Không hỗ trợ `mode: live` trong V3.

Chi tiết: [REST API & SDK](tests%20api/docs/API.md) · [Admin API](tests%20api/docs/V3.1.md). SDK Python ở [`sdk/lunna.py`](tests%20api/sdk/lunna.py), ví dụ ở [`examples/shop.py`](tests%20api/examples/shop.py). Chưa có SDK PHP/JS chính thức.

### Webhook tự động

1. Tạo Merchant thử nghiệm, lưu signing secret (khác khóa merchant/admin). Nếu quên secret cũ, tạo merchant sandbox mới.
2. Mở PowerShell mới tại `tests api`, chạy `py examples/webhook_receiver.py`, nhập signing secret. Receiver mặc định port 8768.
3. Trong `/admin` → **Webhook & sự kiện**, chọn merchant, port 8768, bật gửi tự động và lưu. Gateway đã có dispatcher nền; không cần chạy `webhook.py` riêng cho cùng merchant/cổng.
4. Tạo đơn sandbox mới, thử Giả lập, rồi kiểm tra receiver và cursor trên Dashboard. Tắt receiver, tạo sự kiện thử nghiệm rồi bật lại để kiểm tra retry.

Sự kiện `sandbox.order.created`, `sandbox.order.simulated` là dữ liệu giả lập. Header `X-Lunna-Signature` (HMAC-SHA256 JSON canonical), `X-Lunna-Event-ID`, `X-Lunna-Mode: sandbox`. Giao ít nhất một lần, receiver phải chống xử lý trùng bằng ID sự kiện. Cursor chỉ tăng khi nhận 2xx; không theo redirect. Chỉ receiver loopback, không gọi URL Internet. Xem [hướng dẫn Webhook](tests%20api/docs/WEBHOOK.md).

<a id="cloudflare"></a>
## 5. Triển khai Cloudflare Workers + D1 (Android / Checkout V2)

> Nếu đã có Worker V2.5.2 với schema 251 hoạt động, bỏ qua triển khai. V3.1 không yêu cầu sửa D1. Nếu nâng cấp Worker cũ, sao lưu và kiểm tra migration ở D1 thử nghiệm trước.

| Tên secret | Quyền | Dùng tại |
| --- | --- | --- |
| `BANK_API_KEY` | Ghi/bổ sung nhật ký, health | Android; Shortcuts health thử nghiệm |
| `BANK_READ_KEY` | Đọc nhật ký và xóa toàn bộ D1 | Checkout V2 cục bộ (không phải read-only thuần túy) |
| `lunna_admin_...` | Quản trị sandbox | Dashboard V3.1 |
| `lunna_sandbox_...` | API theo scope | Merchant sandbox |
| Signing secret | Xác minh HMAC | Receiver sandbox |

Hai secret Cloudflare phải khác nhau, dài ít nhất 24 ký tự theo mã Worker; nên tạo ngẫu nhiên 32 byte trở lên bằng trình quản lý mật khẩu. Không dùng mật khẩu ngân hàng. Không truyền khóa qua query URL hay đưa lên GitHub.

### Cách A: Cloudflare Dashboard

[![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/hunglunnanew/BankNotiAndroid)

Đăng nhập Cloudflare, kết nối GitHub và chọn repo của bạn → chọn Worker và D1 thử nghiệm riêng → đặt binding `DB` → deploy command `npm run deploy` ở gốc repo → trong Worker Settings / Variables and Secrets thêm hai secret runtime ở trên → kiểm tra Deployments và Bindings. Nút Deploy có thể tạo repository khác; khi cập nhật phải dùng repo thực sự liên kết với Worker.

### Cách B: Wrangler CLI trên Windows

Từ gốc repo (không phải `tests api`):

```powershell
npm.cmd ci
npx.cmd wrangler login
# Chỉ tạo database mới nếu chưa có D1 thử nghiệm
npx.cmd wrangler d1 create banknoti-test
```

Mở `wrangler.jsonc`, đặt `name` Worker riêng và sửa binding D1 tương ứng. Lấy `database_id` thực từ Cloudflare; không dùng giá trị mẫu:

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

Sau khi kiểm tra đúng Worker và D1 thử nghiệm:

```powershell
npm.cmd test
npm.cmd run deploy
npx.cmd wrangler secret put BANK_API_KEY
npx.cmd wrangler secret put BANK_READ_KEY
```

Nhập giá trị mỗi secret khi được hỏi. Deploy chạy migration 0001–0004 rồi deploy Worker; không tự tạo thêm D1. Migration `0004_full_description.sql` nâng giới hạn memo lên 512 Unicode code points và giữ dữ liệu hiện có. Không chạy lại ALTER thủ công ngoài hệ thống migration.

Lấy URL tại Workers & Pages → Worker → Overview / Domains & Routes. Kiểm tra health bằng nút trong APK hoặc Shortcuts ở mục 7. Kết quả dự kiến `{"status":"ok","schema":251}`. GET không có khóa hợp lệ trả 401 khi cấu hình secret đúng. Root `/` có thể trả 404.

### API nhật ký V2

Mọi endpoint dùng `X-API-Key` trong header. Không gửi `rawText` hoặc khóa trong URL.

| Method / endpoint | Quyền |
| --- | --- |
| GET `/api/health` | BANK_API_KEY; kiểm tra schema, không ghi |
| GET `/api/transactions?type=IN&limit=200` | BANK_READ_KEY; lọc IN/OUT, tối đa 200 |
| POST `/api/transactions` | BANK_API_KEY; ghi/bổ sung trường thiếu |
| POST `/api/transactions/enrich` | BANK_API_KEY; chỉ bổ sung trường trống của dòng khớp |
| DELETE `/api/transactions?confirm=delete-all` | BANK_READ_KEY; xóa toàn bộ, không hoàn tác trong app |

Payload chuẩn: `transactionNumber` (64 hex thường), `amount` (số nguyên dương ≤10¹²), `currency` (`VND`), `type` (`IN`/`OUT`), `transactionDate` (ISO UTC có Z). `description` (1–512 điểm mã Unicode, qua lọc riêng tư), `provider` (ID danh mục) là tùy chọn; bỏ trường nếu thiếu. Body tối đa 8 KiB. Bản ghi cũ có thể trả `null` ở GET. Xem [đặc tả API V2](docs/API.md). Không dùng API ghi để giả mạo giao dịch live.

<a id="android"></a>
## 6. Cài đặt Android APK

**Đã có APK 2.5.3:** không cần cập nhật vì Dashboard V3.1 chạy riêng. Nếu cài mới: vào [GitHub Actions → Build APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml) → Run workflow (branch `main`, cần quyền repo) → chờ job thành công → Artifacts `BankNotiAndroid-debug` → giải nén `app-debug.apk`. Artifact giữ 30 ngày. Kiểm tra commit, version và chữ ký trước khi cài; không gỡ ứng dụng cũ chỉ vì lỗi chữ ký.

Build cục bộ từ gốc repo nếu có JDK 17, SDK 35, Build Tools 35.0.0 và Gradle 8.9:

```powershell
gradle wrapper --gradle-version 8.9
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. Có thể dùng `Build-Android.ps1`.

**Cấu hình:** mở app → chọn đúng ngân hàng/ví của bạn → Lưu lựa chọn. Dùng **Parser Test Lab** với mẫu giả lập trước (không tạo giao dịch, không cần cấp Notification Access). Nếu dùng nhật ký cục bộ, giữ đồng bộ tắt. Nếu đồng ý nhận thông báo, cấp quyền Android và bật nhận trong Cài đặt quyền riêng tư. Nhập URL gốc `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev` (không có path hoặc query) cùng `BANK_API_KEY` của Worker riêng → **Lưu cấu hình / thiết lập** → đọc và xác nhận đồng bộ nếu muốn → **Kiểm tra kết nối API (không ghi)**.

Parser hỗ trợ nhiều mẫu VCB `Ref`, Agribank, Techcombank, TPBank và ví điện tử; không phải OCR ảnh, không đảm bảo mọi định dạng. Lịch sử lọc theo nội dung, chiều tiền, ngày, số tiền (1.000 bản ghi gần nhất). Payload lưu bằng Room và Android Keystore AES-GCM, gửi nền qua WorkManager. Thông báo ẩn, thiếu dữ liệu, mâu thuẫn hoặc chứa thông tin xác thực có thể bị bỏ qua. Bộ lọc không phát hiện được mọi thông tin riêng tư.

**Memo thiếu trên D1:** kiểm tra phiên bản Worker, quyền đồng bộ, trạng thái hàng đợi và thử Parser Test Lab. Khi nâng cấp từ bản cũ, Room migration 1→2 đưa các bản ghi đã gửi vào hàng đợi bổ sung. Worker chỉ điền trường trống nếu dữ liệu và định danh khớp; không tạo lại dòng D1 đã xóa, không khôi phục phần trước đây không lưu, vẫn tôn trọng lựa chọn từ chối chia sẻ cũ. Xem [Samsung Bixby Routines](SAMSUNG_ROUTINES.md); Routines không thay thế Notification Access.

<a id="ios"></a>
## 7. iPhone / Phím tắt (Shortcuts)

Repo tham khảo [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api), nhưng shortcut gốc dùng `rawText` và ID MD5 khác hợp đồng V2. Chỉ đổi URL/key của shortcut gốc không đủ. Hiện chưa có file shortcut tương thích hoặc tự động đọc thông báo iOS được kiểm thử đầu cuối. Không dùng shortcut không rõ nguồn gốc để thu thập thông báo tài chính.

Tạo phím tắt **kiểm tra kết nối, không ghi dữ liệu** trên Worker thử nghiệm:

1. Mở **Phím tắt → +**, đặt tên `Lunna API Health`.
2. Thêm hành động **URL**, nhập `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/health` và thay hostname bằng Worker riêng.
3. Thêm **Yêu cầu nhập liệu (Ask for Input)**, kiểu Văn bản, lời nhắc `BANK_API_KEY thử nghiệm`.
4. Thêm **Lấy nội dung của URL (Get Contents of URL)**, chọn biến URL từ bước 2; Method = GET; Headers thêm `X-API-Key` với biến nhập liệu bước 3.
5. Thêm **Hiển thị kết quả (Show Result)** từ Get Contents of URL. Chạy thủ công, nhập khóa thử nghiệm, cho phép kết nối đúng hostname nếu iOS hỏi. Dự kiến `{"status":"ok","schema":251}`.
6. Khi đổi Worker, sửa hành động URL và dùng khóa mới tương ứng. Không lưu secret trong shortcut chia sẻ.

Tham khảo [Apple Shortcuts](https://support.apple.com/guide/shortcuts/welcome/ios) và [yêu cầu API](https://support.apple.com/en-lamr/guide/shortcuts/apd58d46713f/ios). Khả năng trigger phụ thuộc iOS và ứng dụng; V3.1 không bổ sung parser hay automation iOS. Không truy cập Gateway PC bằng localhost iPhone.

<a id="checkout"></a>
## 8. Checkout V2: chạy demo, đổi URL và đọc lịch sử

Tại `tests api/` (sau khi `Set-Location` đúng repo):

```powershell
py -m pip install -r requirements.txt
py server.py
```

Mở [127.0.0.1:8765](http://127.0.0.1:8765), nhập số tiền demo, tạo QR giả lập rồi thử nút **Giả lập thanh toán thành công**. Không cần Cloudflare, không dùng QR demo để chuyển tiền. Dừng bằng `Ctrl+C`. V2 lưu đơn trong RAM, hết hạn 10 phút, khởi động lại mất đơn. Có thể chạy đồng thời V2 (8765) và V3 (8766); nếu cần đổi cổng V2 dùng `py server.py --port 8775`.

### Đổi URL Worker và `key.txt`

V2 chưa có tham số `--api-url` hoặc màn hình đổi Worker. Mở `tests api/server.py` và tìm biến `API` đầu file:

```python
API = 'https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/transactions?type=IN&limit=200'
```

Thay đúng hostname Worker do bạn quản lý, giữ endpoint/query nếu muốn đọc tiền vào. Không dùng URL mặc định của tác giả với khóa của bạn. Lưu và khởi động lại. Tạo file key nếu chưa có, không ghi đè file đã tồn tại:

```powershell
if (!(Test-Path '.\key.txt')) { Copy-Item '.\key.txt.example' '.\key.txt' }
notepad.exe '.\key.txt'
```

Dán một dòng `BANK_READ_KEY` (giá trị thuần hoặc `BANK_READ_KEY=...`), không phải BANK_API_KEY. Không lưu khóa thật trong `key.txt.example`. Sau khi lưu, chạy:

```powershell
py server.py --live
```

`--live` của **V2** chỉ là chế độ đọc nhật ký Worker, không xác minh thanh toán. Kết nối thành công sẽ in `API read OK`. Mở trang 8765 → **Đối chiếu lịch sử Cloudflare → Tải lịch sử** → chọn bản ghi → nhập số tiền/nội dung dự kiến → đối chiếu. Có thể so toàn bộ nội dung (phân biệt hoa/thường, dấu, khoảng trắng, dấu câu; chuẩn hóa NFC) hoặc tìm mã đơn `DH` + 10 chữ cái. Tối đa 200 giao dịch IN từ API. Không dùng chế độ này để giả lập tiền thật.

| V2 status | Ý nghĩa |
| --- | --- |
| `waiting` / `expired` | Chưa thấy ứng viên / đã hết hạn chờ |
| `review` | Thiếu/sai trường hoặc nhiều ứng viên |
| `matched` | Khớp số tiền và mã đơn; chưa xác minh thanh toán |
| `demo_success` | Thành công mô phỏng |

Nếu chỉ đọc lịch sử, không tạo QR live. QR live V2 có thể gửi thông tin người nhận, mã đơn và số tiền tới dịch vụ VietQR; không dùng thông tin tài khoản mặc định. Các giá trị `RECEIVER` và phần hiển thị mặc định ở `index.html` phải được cấu hình riêng, không công khai thông tin cá nhân. Chưa có hộp thoại đồng ý riêng cho dịch vụ ảnh QR. V3.1 không có QR chuyển tiền thật và không thay thế xác minh chính thức.

<a id="testing"></a>
## 9. Kiểm thử và bảo toàn chức năng cũ

Từ gốc repo, chạy script hồi quy. Dùng `-SkipAndroid` nếu chưa cài công cụ build; bỏ tham số này nếu đã có SDK/JDK/Gradle.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File 'tests api/Regression.ps1' -SkipAndroid
```

Chỉ chạy V3.1 (không cần Worker hoặc khóa thật):

```powershell
$env:PYTHONPATH = (Resolve-Path 'tests api').Path
try { py -m unittest discover -s 'tests api/tests' -v }
finally { Remove-Item Env:PYTHONPATH -ErrorAction SilentlyContinue }
```

| Bộ test | Kết quả đã ghi nhận | Giới hạn |
| --- | --- | --- |
| V3.1 Gateway + Admin + Webhook | 35/35 trên Linux (báo cáo ZIP) | Cần chạy lại Windows và CI sau khi cập nhật |
| V3.0.2 trên Windows Python 3.14 | 25/25 | Đã sửa lỗi đóng SQLite trong V3.0.2 |
| Worker V2.5.2 | 12/12 trong lượt hồi quy Windows V3.0.2 | Chưa chạy lại trong lượt tạo README |
| Checkout V2 | 4/4 trong lượt hồi quy Windows V3.0.2 | Không ghi dữ liệu live |
| Android | Chạy riêng trên GitHub Actions hoặc máy có SDK | Không coi là PASS nếu dùng -SkipAndroid |

Kỳ vọng script V3.1 có **51 bài test Python/Node** (35 + 12 + 4), cộng kiểm tra cú pháp JS; Android test/build tính riêng. Không tuyên bố 51/51 khi chưa có kết quả của phiên bản hiện tại. [Báo cáo V3.1](tests%20api/REPORT-V3.1.md) · [GitHub Actions](https://github.com/hunglunnanew/BankNotiAndroid/actions). Workflow `v3-sandbox.yml` bổ sung kiểm thử Windows/Linux và Android; cần commit/push rồi kiểm tra đúng lượt chạy. Browser tự động trong môi trường tạo ZIP bị chặn localhost; hãy kiểm tra giao diện thủ công.

**Checklist:** đăng nhập admin đúng/sai khóa; tạo merchant, kiểm tra scope chỉ đọc; tạo/hủy/mô phỏng đơn; lọc và phân trang; khởi động lại giữ dữ liệu; webhook retry khi receiver tắt/bật; backup; khóa màn hình, dark mode và kích thước nhỏ. Không sử dụng giao dịch thật cho test.

<a id="troubleshooting"></a>
## 10. Lỗi thường gặp

| Hiện tượng | Cách xử lý |
| --- | --- |
| `can't open file C:\WINDOWS\system32\server.py` | Chạy `Set-Location` trước; hoặc dùng đường dẫn tuyệt đối tới file Python |
| `Lunna V3 SANDBOX ...` và lệnh sau không chạy | Server đang chạy liên tục; mở terminal khác để tạo khóa/receiver |
| `/admin` báo 404 | Kiểm tra đã chép đủ ZIP V3.1, khởi động lại đúng Gateway và port 8766 |
| `unrecognized arguments --v3` | Chạy installer ở `tests api` hoặc dùng `gateway_server.py serve` |
| 401 / 403 | Kiểm tra loại khóa, scope, Host/Origin, Worker đúng; admin key khác merchant key |
| 422 | Sai payload, dữ liệu mơ hồ, memo bị chặn, mode live ở V3 hoặc schema không đúng |
| 500 / 503 ở Worker | Kiểm tra DB binding, secret runtime, migration 0004; không tạo lại D1 tùy tiện |
| `key.txt` không hợp lệ | Một dòng khóa đọc của Worker đúng; không dùng placeholder |
| Không thấy lịch sử V3.1 | V3 chỉ có SQLite sandbox; mở Checkout V2 để đọc D1 |
| `WinError 32` khi test | Dùng V3.0.2 trở lên; dừng tiến trình đang giữ database; không bỏ qua lỗi cleanup |
| Port đã được sử dụng | Dừng server cũ hoặc chọn cổng khác và mở URL tương ứng |
| Thiếu Gradle/JDK/SDK | Dùng `-SkipAndroid` có ghi nhận bỏ qua; chạy Build APK trên Actions |
| Thiếu module Python | `py -m pip install -r 'tests api/requirements.txt'` từ gốc repo |
| Webhook không tới | Đúng signing secret/merchant/port, bật dispatcher trong Dashboard, xem cursor; không chạy hai dispatcher cùng đích |

<a id="maintenance"></a>
## 11. Bảo mật, Git và cấu trúc repository

```text
BankNotiAndroid/
├── app/                        # Android Kotlin
├── cloudflare-worker/          # Worker, migrations D1
├── tests api/
│   ├── server.py               # Entry V2 + nhánh --v3 sau installer
│   ├── index.html / app.js / history.js / style.css  # V2
│   ├── gateway.py / gateway_server.py / admin.py     # V3.1
│   ├── webhook.py / install_gateway.py
│   ├── static/                 # Dashboard + Sandbox V3
│   ├── examples/ / sdk/ / docs/ / tests/
│   ├── Regression.ps1
│   ├── key.txt.example
│   ├── key.txt                 # Riêng tư, không commit
│   └── data/                   # SQLite sandbox + backup, không commit
├── tests/                      # Worker, Checkout, parser
├── docs/API.md
├── .github/workflows/
├── wrangler.jsonc / package.json
├── AGENTS.md                   # Hướng dẫn cho AI coding agents
└── README.md
```

Backup từ Dashboard chỉ sao lưu SQLite sandbox dưới `tests api/data/`, **không phải D1**; có thể chứa secret. Không chia sẻ backup. Khôi phục thử trên bản sao và cổng khác sau khi tắt webhook trùng đích; xem [V3.1.md](tests%20api/docs/V3.1.md). Giữ `key.txt`, `data/`, SQLite và secret ngoài Git. Nếu secret đã lộ, đổi khóa; `.gitignore` không xóa lịch sử đã commit. Không mở server local ra Internet.

Cập nhật README riêng (chạy ở gốc repo):

```powershell
git status
git check-ignore -v -- 'tests api/key.txt' 'tests api/data/sandbox.sqlite3'
git ls-files -- ':(glob)**/key.txt' ':(glob)**/*.sqlite3' ':(glob)**/*.sqlite3-*'
git add -- README.md
git diff --cached --stat
```

Chỉ commit khi staging đúng nội dung mong muốn, không có khóa thật hoặc database. Để cập nhật V3.1 code, sau khi kiểm thử có thể stage `"tests api" .github/workflows/v3-sandbox.yml` riêng và kiểm tra kỹ diff. Sau đó:

```powershell
git commit -m 'docs: unify Lunna Banking Hub V3.1 setup and integration guide'
git push origin main
git status
```

Không build APK hoặc deploy Worker chỉ vì sửa README.

<a id="ai-integration"></a>
## 12. Dành cho AI Coding Agents: tự setup và tích hợp vào website

> [!TIP]
> Nếu bạn sử dụng ChatGPT, Codex, Claude Code, Gemini CLI, Cursor, GitHub Copilot hoặc trợ lý lập trình khác, hãy cung cấp URL repository, mã nguồn website của bạn và prompt bên dưới. AI có quyền truy cập workspace có thể thực hiện các bước local; AI chỉ có quyền chat sẽ cung cấp hướng dẫn hoặc bản vá. `AGENTS.md` là hướng dẫn bổ sung cho các agent hỗ trợ định dạng này, không phải công cụ tự triển khai.

### 12.1. Chọn đúng chế độ tích hợp

| Nhu cầu của website | Module sử dụng | Giới hạn hiện tại |
| --- | --- | --- |
| Thử luồng tạo đơn, xem trạng thái, hủy đơn | Gateway V3.1 REST API | Sandbox local, không có tiền thật |
| Thử sự kiện trạng thái đơn và retry | V3.1 webhook + receiver local | Cùng máy, đường dẫn `/webhook/sandbox` |
| Xem hoặc đối chiếu nhật ký cá nhân được phép | Worker V2.5.2 / Checkout V2 | Chỉ là dữ liệu thông báo, không xác minh thanh toán |
| Thanh toán thật và tự động giao hàng | Nhà cung cấp thanh toán chính thức | Chưa có adapter live trong repo; cần thiết kế riêng và xác minh điều kiện sử dụng |

Không kết nối website công khai trực tiếp tới Gateway hiện tại: Gateway giới hạn loopback, Host/Origin và không hỗ trợ webhook remote. Một website đã deploy có thể có bản chạy local để tích hợp sandbox; `127.0.0.1` trên hosting không trỏ tới PC người dùng. Không dùng tunnel, reverse proxy công khai hoặc sửa các giới hạn bảo mật để biến sandbox thành production.

### 12.2. Master Prompt: sao chép và đưa cho AI

```text
Bạn là kỹ sư tích hợp phần mềm phụ trách website của tôi.
Repo tham chiếu: https://github.com/hunglunnanew/BankNotiAndroid
Mục tiêu: tích hợp Lunna Banking Hub V3.1 vào website hiện tại ở chế độ sandbox local, giữ nguyên các chức năng và thiết kế đang có.

1. Khảo sát trước khi sửa: đọc README.md, AGENTS.md (nếu có), tests api/docs/API.md, V3.1.md, WEBHOOK.md, gateway_server.py, gateway.py, admin.py, SDK và tests. Kiểm tra phiên bản thực tế của repo. Đọc cấu trúc website đích, framework, backend, database, giỏ hàng, luồng checkout, auth, test và quy ước code. Không tự giả định framework hay endpoint chưa tồn tại.
2. Lập kế hoạch ngắn, chọn phương án tương thích nhất với stack hiện có. Tạo nhánh hoặc bản vá riêng nếu có quyền; không ghi đè thay đổi của người dùng. Nếu chưa có workspace, yêu cầu đúng nguồn còn thiếu hoặc cung cấp hướng dẫn có thể chạy được.
3. Cài đặt Gateway local theo README. Tạo merchant thử nghiệm riêng; hướng dẫn người dùng cấp khóa tối thiểu. Không đọc, yêu cầu dán vào chat, in hoặc commit key.txt, secret thật hay database riêng tư. Không tạo lại admin key nếu người dùng đã có. Dùng cấu hình môi trường và .env.example chỉ chứa placeholder. Kiểm tra GET /api/v3/health.
4. Tích hợp phía backend website: tạo đơn bằng POST /api/v3/orders; đọc trạng thái bằng GET /api/v3/orders/{id}; hủy nếu cần. Tính tổng tiền từ dữ liệu giỏ hàng đáng tin cậy ở backend, không tin số tiền từ browser. Dùng orderId ổn định cho retry, lưu id nội bộ và mapping đơn hàng theo người sở hữu. Không gửi khóa ra frontend. Nếu website chỉ có frontend tĩnh, thêm backend local tối thiểu hoặc giải thích giới hạn thay vì nhúng key.
5. Tích hợp UI phù hợp giao diện sẵn có: nút checkout sandbox, trạng thái đang chờ/hết hạn/hủy/mô phỏng thành công, thông báo lỗi và thử lại. Dùng checkoutPath từ API như đường dẫn sandbox local; kiểm tra đường dẫn trước khi tạo liên kết. Luôn hiển thị rõ SANDBOX / KHÔNG PHẢI THANH TOÁN THẬT. Không tạo QR chuyển tiền thật.
6. Nếu cần webhook, dùng receiver local /webhook/sandbox, xác minh HMAC theo tài liệu, kiểm tra mode, id sự kiện, merchant mapping, đơn và số tiền. Chống xử lý lặp bằng lưu bền vững id sự kiện trước ACK thành công. Chỉ cập nhật trạng thái thử nghiệm. Không giao hàng, cấp dịch vụ hay ghi nhận doanh thu thật từ SIMULATED_SUCCESS, matched hoặc verified=false. Không chạy hai dispatcher cho cùng merchant/cổng.
7. Bảo mật: giữ Gateway loopback, giữ kiểm tra Host/Origin, scope, xác thực, giới hạn dữ liệu; không mở port công khai hay tự deploy. Không dùng BANK_API_KEY/BANK_READ_KEY cho V3; không dùng admin key cho API website. Không đưa dữ liệu giả vào Worker/D1 thật. Nếu yêu cầu thanh toán production, dừng ở thiết kế riêng cho nhà cung cấp chính thức và nêu phần cần phê duyệt; không giả vờ đã tích hợp live.
8. Kiểm thử: chạy hồi quy repo và website; dùng dữ liệu giả lập riêng. Kiểm tra tạo/đọc/hủy/hết hạn, retry cùng orderId, sai key/scope, truy cập đơn của người khác, webhook sai chữ ký/lặp, mất kết nối, restart và không có secret trong bundle/log/git. Kiểm tra giao diện thực tế nếu có môi trường trình duyệt.
9. Bàn giao: cung cấp danh sách file thay đổi, lệnh setup/run/test đúng OS, biến môi trường mẫu, cách cấu hình merchant/receiver, hướng dẫn rollback và kết quả test thực tế. Ghi rõ phần chưa làm hoặc bị chặn. Không tự commit/push/deploy, xoay khóa, xóa dữ liệu hoặc phát sinh chi phí nếu chưa có chỉ dẫn rõ ràng.

Ưu tiên tái sử dụng framework và cấu trúc hiện có; không viết lại toàn bộ website nếu không cần. Chỉ triển khai chức năng được mã nguồn hỗ trợ, không bịa API, SDK hoặc kết quả kiểm thử.
```

### 12.3. Bản đồ mã nguồn để AI đọc

| Tệp | Vai trò |
| --- | --- |
| [`AGENTS.md`](AGENTS.md) | Quy tắc cho coding agent, ranh giới tích hợp và tiêu chí hoàn thành |
| [`tests api/docs/API.md`](tests%20api/docs/API.md) | Hợp đồng REST, scope, payload, trạng thái và lỗi |
| [`tests api/docs/V3.1.md`](tests%20api/docs/V3.1.md) | Setup, Dashboard, Admin API, backup |
| [`tests api/docs/WEBHOOK.md`](tests%20api/docs/WEBHOOK.md) | HMAC, retry, cursor, receiver local |
| [`tests api/gateway.py`](tests%20api/gateway.py) | Logic đơn, lưu SQLite, sự kiện |
| [`tests api/gateway_server.py`](tests%20api/gateway_server.py) | HTTP routing, CLI, xác thực và giới hạn local |
| [`tests api/admin.py`](tests%20api/admin.py) | Quản trị merchant, key, webhook, backup |
| [`tests api/sdk/lunna.py`](tests%20api/sdk/lunna.py) | Python client backend local |
| [`tests api/examples/shop.py`](tests%20api/examples/shop.py) | Ví dụ tạo/đọc đơn |
| [`tests api/examples/webhook_receiver.py`](tests%20api/examples/webhook_receiver.py) | Receiver minh họa xác minh sự kiện |
| [`tests api/tests/`](tests%20api/tests/) | Hành vi được kiểm thử của V3 |
| [`docs/API.md`](docs/API.md) | Worker V2, hợp đồng riêng cho nhật ký |

### 12.4. Kiến trúc tích hợp website thử nghiệm

```mermaid
flowchart LR
    UI[Frontend website local] -->|API của website| BE[Backend website local]
    BE -->|X-Lunna-Key| GW[Gateway 127.0.0.1:8766]
    BE --> ORD[(DB đơn hàng thử nghiệm)]
    GW --> SQL[(SQLite sandbox)]
    GW -->|HMAC sandbox| WH[Receiver local /webhook/sandbox]
    WH --> ORD
```

Đây là kiến trúc đề xuất cho website đích, không phải module đã cài sẵn trong repo. Frontend gọi backend của chính website; backend xác thực người dùng, quản lý quyền sở hữu đơn và lấy giá từ giỏ hàng tin cậy. Backend gọi Gateway trên cùng máy. Website chỉ lưu trạng thái thử nghiệm, tách riêng khỏi luồng giao hàng thật.

**Cấu hình đề xuất cho backend website** (tên biến do website đích định nghĩa; Gateway V3.1 không tự đọc các biến này):

```dotenv
LUNNA_BASE_URL=http://127.0.0.1:8766
LUNNA_SANDBOX_KEY=REPLACE_LOCALLY_WITH_MERCHANT_KEY
LUNNA_MODE=sandbox
# Chỉ cần nếu backend có receiver:
LUNNA_WEBHOOK_SECRET=REPLACE_LOCALLY_WITH_SIGNING_SECRET
```

Lưu placeholder trong `.env.example`. Khóa thực chỉ nhập cục bộ vào secret store hoặc môi trường backend; không thêm tiền tố biến public như `NEXT_PUBLIC_`, `VITE_`, không ghi log. Khóa tích hợp bình thường chỉ cần `orders:read,orders:write`; chỉ thêm `events:read` nếu đọc event và cấp `sandbox:simulate` cho bộ test riêng, không cho khách hàng.

### 12.5. Setup local dành cho người tích hợp

Nếu chưa clone repository, chạy ở thư mục làm việc mong muốn:

```powershell
git clone https://github.com/hunglunnanew/BankNotiAndroid.git
Set-Location -LiteralPath 'BankNotiAndroid' -ErrorAction Stop
Set-Location -LiteralPath 'tests api' -ErrorAction Stop
py install_gateway.py
# Chỉ chạy nếu chưa có merchant thử nghiệm tên website-test
py server.py --v3 merchant website-test
py server.py --v3 key website-test --scopes 'orders:read,orders:write'
py server.py --v3 serve
```

Giữ server chạy, dùng terminal khác để kiểm tra health. Nếu đã clone thì dùng checkout hiện tại, không clone đè. Nếu muốn Dashboard, tạo admin key một lần trước `serve`, hoặc dùng terminal khác; chạy lại lệnh admin-key sẽ vô hiệu khóa cũ. Lưu các khóa được tạo tại máy người dùng, không đưa vào prompt. Để kiểm thử mô phỏng, cấp một khóa test riêng có scope phù hợp và sử dụng giao diện sandbox. Webhook tùy chọn dùng Dashboard bật dispatcher và receiver như mục 4.

### 12.6. Tiêu chí nghiệm thu cho AI và người dùng

- [ ] Website cũ vẫn chạy; bản tích hợp dùng stack hiện có và tài liệu setup rõ ràng.
- [ ] Gateway health hoạt động local; merchant key chỉ nằm ở backend; secret không nằm trong frontend, Git hoặc log.
- [ ] Tạo/đọc/hủy đơn theo API thực tế; retry không nhân đôi đơn; lỗi, hết hạn và mất kết nối được xử lý.
- [ ] Không đọc chéo đơn của người khác; số tiền do backend tính; không gắn scope mô phỏng vào frontend.
- [ ] Nếu dùng webhook: chữ ký sai bị từ chối, sự kiện lặp không tạo tác dụng phụ, ACK sau xử lý bền vững.
- [ ] Tất cả trạng thái đều ghi rõ sandbox; không kích hoạt giao hàng, thu tiền hoặc xác nhận đã nhận tiền thật.
- [ ] Hồi quy repository và website được chạy; kết quả PASS/FAIL/SKIP có bằng chứng, không báo PASS cho phần chưa chạy.
- [ ] Có danh sách file đổi, hướng dẫn cấu hình, rollback và các giới hạn còn lại.


---

<div align="center">

**Lunna Banking Hub · Developed by [hunglunnanew](https://github.com/hunglunnanew)**

[Android API](https://developer.android.com/reference/android/service/notification/NotificationListenerService) · [Cloudflare Workers](https://developers.cloudflare.com/workers/) · [D1](https://developers.cloudflare.com/d1/) · [GitHub Actions](https://github.com/hunglunnanew/BankNotiAndroid/actions)

Tham khảo [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api) của Nguyễn Duy Khoa (MIT). Giữ nguyên [NOTICE.txt](NOTICE.txt) và [LICENSE-original-MIT.txt](LICENSE-original-MIT.txt) khi phân phối phần mã chuyển thể.

</div>
