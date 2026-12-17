<div align="center">

# Lunna Banking Hub · BankNotiAndroid

**Nhật ký biến động số dư Android · Cloudflare API · Checkout & Developer Sandbox**

[![Build APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml/badge.svg)](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml)
[![Backend tests](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/backend-test.yml/badge.svg)](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/backend-test.yml)
![Android](https://img.shields.io/badge/Android-2.5.3-3DDC84?logo=android&logoColor=white)
![Worker](https://img.shields.io/badge/Worker-2.5.2-F38020?logo=cloudflare&logoColor=white)
![Hub](https://img.shields.io/badge/Hub-3.1_Sandbox-536DFE)

Ứng dụng Kotlin quản lý nhật ký giao dịch từ thông báo ngân hàng trên Android, đồng bộ tùy chọn qua Cloudflare Workers + D1 và thử nghiệm tích hợp website qua API, Checkout và Webhook.

**[📱 Android](#android) · [🍎 iPhone / iOS](#ios) · [☁️ Cloudflare](#cloudflare) · [🖥️ Dashboard](#dashboard) · [🔌 API](#integration) · [🤖 AI Coding Agents](#ai-integration)**

[Build / tải APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml) · [Báo lỗi](https://github.com/hunglunnanew/BankNotiAndroid/issues)

</div>

> [!IMPORTANT]
> Đây là dự án quản lý nhật ký cá nhân và kiểm thử tích hợp, không phải API chính thức của ngân hàng hoặc cổng thanh toán production. `matched` chỉ phản ánh việc khớp nhật ký; `SIMULATED_SUCCESS` chỉ là mô phỏng. Không dùng các trạng thái này để xác nhận thanh toán thật, giao hàng hoặc ghi nhận doanh thu. Chỉ sử dụng thiết bị, dữ liệu và hạ tầng thuộc quyền quản lý của bạn.

## Bắt đầu từ đâu?

| Nhu cầu | Giải pháp | Hướng dẫn |
| --- | --- | --- |
| Android / Samsung | BankNotiAndroid APK | [Cài Android](#android) |
| iPhone / iOS | Dự án iOS của Nguyễn Duy Khoa, Shortcuts + Worker riêng | [GitHub iOS](https://github.com/khoa95hg/ios-bank-noti-api) · [Hướng dẫn](#ios) |
| Lưu nhật ký online | Cloudflare Worker + D1 | [Triển khai Worker](#cloudflare) |
| Thử nghiệm website / Checkout / Webhook | Lunna Banking Hub V3.1 sandbox | [Dashboard](#dashboard) · [API](#integration) |
| Đọc nhật ký Android từ D1 | Checkout V2 local | [Checkout V2](#checkout) |

## Mục lục

[1. Tổng quan](#overview) · [2. Cài đặt V3.1](#dashboard) · [3. Dashboard](#admin) · [4. API & Webhook](#integration) · [5. Cloudflare](#cloudflare) · [6. Android](#android) · [7. iPhone](#ios) · [8. Checkout V2](#checkout) · [9. Kiểm thử](#testing) · [10. Xử lý lỗi](#troubleshooting) · [11. Bảo mật & cấu trúc](#maintenance) · [12. Tích hợp bằng AI](#ai-integration)

<a id="overview"></a>
## 1. Tổng quan & kiến trúc

| Module | Phiên bản | Vai trò |
| --- | --- | --- |
| Android APK | 2.5.3 (versionCode 28) | Parser thông báo, lịch sử cục bộ, đồng bộ có sự đồng ý |
| Cloudflare Worker | 2.5.2 (schema 251) | REST API nhật ký, D1, chống trùng, bổ sung trường thiếu |
| Checkout V2 | `tests api/server.py` | Demo QR và đối chiếu lịch sử D1 |
| Lunna Banking Hub | 3.1.0-sandbox | Dashboard, Merchant, API Key, đơn hàng, webhook HMAC, backup SQLite |
| iPhone | Dự án bên ngoài | [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api), không phải APK hoặc module tích hợp sẵn |

```mermaid
flowchart TD
    A[Android APK] --> B[Parser và Room]
    B -->|Đồng bộ tùy chọn| C[Worker Android]
    C --> D[(D1 Android)]
    E[Checkout V2 local] -->|Đọc nhật ký| C
    F[iPhone Shortcuts] --> G[Worker iOS riêng]
    G --> H[(D1 iOS riêng)]
    I[Backend website thử nghiệm] --> J[Gateway V3.1 local]
    J --> K[(SQLite sandbox)]
    J -->|Webhook HMAC| L[Receiver local]
```

Ba luồng không tự hợp nhất. Worker iOS gốc khác schema và hợp đồng API của Android. V3.1 không đọc trực tiếp D1 và không có adapter xác minh thanh toán live. Nâng cấp Dashboard không bắt buộc build lại APK hoặc triển khai lại Worker V2 đang hoạt động.

**Yêu cầu:** Android 8.0+ (minSdk 26), không root; build APK cần JDK 17, Gradle 8.9, SDK 35, Build Tools 35.0.0. PC cần Git, Python 3.10+, PowerShell 5.1+; Node.js >= 22.13 cho Worker. iPhone xem yêu cầu trong repository iOS gốc.

<a id="dashboard"></a>
## 2. Cài đặt và chạy V3.1

Nếu cài mới, mở PowerShell tại thư mục muốn lưu dự án:

```powershell
git clone https://github.com/hunglunnanew/BankNotiAndroid.git
Set-Location -LiteralPath 'BankNotiAndroid' -ErrorAction Stop
Set-Location -LiteralPath 'tests api' -ErrorAction Stop
py install_gateway.py
```

Nếu đã clone, bỏ bước clone và chạy installer từ `tests api`. Nếu nâng cấp bằng ZIP, hợp nhất vào gốc repository; giữ `key.txt`, `data/` và Checkout V2 cũ.

Tạo khóa admin một lần:

```powershell
py server.py --v3 admin-key
```

Lưu khóa `lunna_admin_...` riêng tư. Chạy lại sẽ xoay vòng khóa và vô hiệu hóa khóa admin trước đó. Khởi động Gateway:

```powershell
py server.py --v3 serve
```

| Địa chỉ mặc định | Chức năng |
| --- | --- |
| [127.0.0.1:8766/admin](http://127.0.0.1:8766/admin) | Dashboard quản trị |
| [127.0.0.1:8766/](http://127.0.0.1:8766/) | Trang checkout sandbox |
| [127.0.0.1:8766/api/v3/health](http://127.0.0.1:8766/api/v3/health) | Health công khai, local |
| [127.0.0.1:8765/](http://127.0.0.1:8765/) | Checkout V2 (khởi động riêng) |
| `127.0.0.1:8768` | Receiver webhook thử nghiệm |

Giữ terminal chạy; mở terminal khác để thao tác. Dừng bằng Ctrl+C. Đổi port bằng `py server.py --v3 serve --port 8877`. Server V3 chỉ chạy loopback; không mở ra Internet. Nếu installer không phù hợp, dùng `py gateway_server.py serve` tại `tests api`.

<a id="admin"></a>
## 3. Sử dụng Dashboard

Dashboard gồm tổng quan, quản lý đơn, website/merchant, API Key theo scope, webhook và sự kiện, Playground API, backup và nhật ký quản trị.

Quy trình thử nghiệm: tạo merchant `demo-shop` nếu chưa có; lưu signing secret; tạo merchant key có quyền `orders:read`, `orders:write`, `sandbox:simulate`, `events:read` theo nhu cầu test. Mở trang checkout `/`, nhập merchant key, mã `DEMO-001` và số tiền mô phỏng `50000`. Thử tạo, hủy, mô phỏng đơn; kiểm tra kết quả trong Dashboard. Không chuyển tiền thật.

| Trạng thái V3 | Ý nghĩa |
| --- | --- |
| `PENDING` | Chờ mô phỏng |
| `SIMULATED_SUCCESS` | Mô phỏng thành công, không xác minh tiền thật |
| `CANCELLED` | Đã hủy |
| `EXPIRED` | Hết hạn |

Khóa admin không thay thế merchant key. Khóa admin chỉ giữ trong bộ nhớ phiên trang; có thể cần đăng nhập lại sau khi reload. Backup Dashboard chỉ sao lưu SQLite sandbox, không sao lưu D1. Xem [Admin API & V3.1](tests%20api/docs/V3.1.md).

<a id="integration"></a>
## 4. Tích hợp website qua API & Webhook (sandbox)

Base URL: `http://127.0.0.1:8766`. Backend website trên cùng máy dùng header `X-Lunna-Key`. Admin dùng `X-Lunna-Admin` và prefix `/api/v3/admin/`. Không đưa API key vào frontend.

| Method | Endpoint dưới `/api/v3` | Scope |
| --- | --- | --- |
| GET | `/health` | Public |
| POST | `/orders` | orders:write |
| GET | `/orders?limit=50&offset=0` | orders:read |
| GET | `/orders/{id}` | orders:read |
| POST | `/orders/{id}/cancel` | orders:write |
| POST | `/orders/{id}/simulate` | sandbox:simulate |
| GET | `/events?after=0&limit=50` | events:read |
| GET | `/public/{token}` | Token checkout public sandbox |

Ví dụ tạo đơn trên PowerShell (chỉ sandbox):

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
    $order = Invoke-RestMethod -Method POST -Uri "$base/api/v3/orders" -Headers $headers -ContentType 'application/json' -Body $body
    $order | ConvertTo-Json -Depth 5
    Invoke-RestMethod -Uri "$base/api/v3/orders/$($order.id)" -Headers $headers
} finally { Remove-Variable key,secure,headers -ErrorAction SilentlyContinue }
```

`orderId` là mã đơn của website (1–64 ký tự ASCII chữ, số, `_`, `-`), `amount` nguyên 1.000–100.000.000 VND, `expiresIn` từ 60–3600 giây (mặc định 600). Dùng `id` nội bộ để truy vấn, `checkoutPath` cho trang checkout sandbox. Retry cùng mã và dữ liệu không tạo trùng. V3 không hỗ trợ mode live.

**Webhook:** tạo merchant và giữ signing secret; mở terminal khác tại `tests api`, chạy `py examples/webhook_receiver.py`, nhập secret. Trong Dashboard → Webhook & sự kiện, chọn merchant và port 8768, bật gửi tự động. Gateway đã có dispatcher nền. Receiver kiểm tra `X-Lunna-Signature` (HMAC-SHA256 JSON canonical), `X-Lunna-Event-ID` và `X-Lunna-Mode: sandbox`; deduplicate bền vững trước khi ACK 2xx. Không chạy hai dispatcher cùng đích. Chỉ gửi tới receiver loopback.

Tài liệu: [REST API & SDK](tests%20api/docs/API.md) · [Webhook](tests%20api/docs/WEBHOOK.md) · [SDK Python](tests%20api/sdk/lunna.py) · [Ví dụ website](tests%20api/examples/shop.py). Chưa có SDK PHP/JS chính thức.

<a id="cloudflare"></a>
## 5. Triển khai Cloudflare Workers + D1 (Android / Checkout V2)

Nếu Worker 2.5.2 schema 251 đang hoạt động, không cần deploy lại chỉ vì nâng cấp Dashboard. Nếu nâng cấp Worker cũ, sao lưu và thử migration trên D1 thử nghiệm trước.

[![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/hunglunnanew/BankNotiAndroid)

| Khóa | Mục đích |
| --- | --- |
| `BANK_API_KEY` | Ghi nhật ký, bổ sung trường thiếu, health |
| `BANK_READ_KEY` | Đọc nhật ký và có quyền xóa toàn bộ D1; không phải read-only thuần túy |
| `lunna_admin_...` | Admin V3 local |
| `lunna_sandbox_...` | Merchant V3 theo scope |
| Signing secret | Xác minh webhook sandbox |

Hai secret Worker khác nhau, ít nhất 24 ký tự; nên tạo ngẫu nhiên bằng trình quản lý mật khẩu. Không dùng mật khẩu ngân hàng hoặc đặt secret trong URL.

**Cloudflare Dashboard:** đăng nhập, chọn repository Android, cấu hình Worker và D1 riêng, binding `DB`, deploy command `npm run deploy`. Thêm hai secret runtime tại Settings / Variables and Secrets. Kiểm tra đúng repository được liên kết trước khi cập nhật.

**Wrangler CLI:** từ gốc repo:

```powershell
npm.cmd ci
npx.cmd wrangler login
# Chỉ tạo DB mới nếu chưa có D1 thử nghiệm:
npx.cmd wrangler d1 create banknoti-test
```

Sửa `wrangler.jsonc` với tên Worker và database ID thực tế. Ví dụ cấu trúc (không dùng placeholder làm ID thực):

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

Sau khi xác minh đúng Worker và D1 thử nghiệm:

```powershell
npm.cmd test
npm.cmd run deploy
npx.cmd wrangler secret put BANK_API_KEY
npx.cmd wrangler secret put BANK_READ_KEY
```

Deploy áp dụng migration 0001–0004; không tự tạo D1. Migration 0004 nâng giới hạn memo lên 512 Unicode code points. Không chạy lại ALTER thủ công. Lấy URL Worker tại Overview / Domains & Routes. Health kỳ vọng `{"status":"ok","schema":251}`. Root `/` có thể trả 404.

### REST API nhật ký V2

Mọi endpoint dùng header `X-API-Key`. Không gửi `rawText`, khóa qua query URL hoặc dữ liệu xác thực tài chính.

| Method / Endpoint | Khóa |
| --- | --- |
| GET `/api/health` | BANK_API_KEY |
| GET `/api/transactions?type=IN&limit=200` | BANK_READ_KEY |
| POST `/api/transactions` | BANK_API_KEY |
| POST `/api/transactions/enrich` | BANK_API_KEY (chỉ bổ sung trường trống) |
| DELETE `/api/transactions?confirm=delete-all` | BANK_READ_KEY (xóa toàn bộ, không hoàn tác) |

Payload gồm `transactionNumber` (64 ký tự hex thường), `amount` nguyên dương ≤10¹², `currency` (`VND`), `type` (`IN`/`OUT`), `transactionDate` (ISO UTC có Z). `description` (1–512 điểm mã Unicode sau lọc), `provider` (ID danh mục) là tùy chọn; bỏ trường nếu thiếu. Body tối đa 8 KiB. Xem [đặc tả API V2](docs/API.md). Không ghi giao dịch giả vào sổ thật.

<a id="android"></a>
## 6. 📱 Cài đặt Android APK

**Tải APK:** mở [GitHub Actions → Build APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml), chọn workflow chạy thành công trên `main`, tải artifact `BankNotiAndroid-debug` và giải nén `app-debug.apk`. Nếu cần, người có quyền repo có thể Run workflow. Artifact giữ 30 ngày. Kiểm tra commit, version và chữ ký trước khi cài; không gỡ bản đang dùng chỉ vì lỗi chữ ký.

**Build local:** cần JDK 17, SDK 35, Build Tools 35.0.0 và Gradle 8.9:

```powershell
gradle wrapper --gradle-version 8.9
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

APK ở `app/build/outputs/apk/debug/app-debug.apk`. Có thể dùng [Build-Android.ps1](Build-Android.ps1).

**Cấu hình trên điện thoại:**

1. Mở app, chọn ngân hàng/ví của chính bạn rồi lưu.
2. Thử Parser Test Lab bằng dữ liệu giả lập trước; không cần cấp Notification Access cho bước này.
3. Nếu đồng ý nhận thông báo, bật quyền Android và cấu hình quyền riêng tư trong app.
4. Nếu muốn đồng bộ, nhập URL gốc `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev` (không path/query) và `BANK_API_KEY` của Worker riêng. Lưu cấu hình, đọc và xác nhận đồng bộ.
5. Chọn Kiểm tra kết nối API (không ghi). Nếu chỉ cần lịch sử local, giữ đồng bộ tắt.

Hỗ trợ nhiều mẫu thông báo ngân hàng và ví (không đảm bảo mọi định dạng); lịch sử lọc theo nội dung, chiều tiền, ngày, số tiền, tối đa 1.000 bản ghi gần nhất. Dữ liệu lưu qua Room và Android Keystore AES-GCM; WorkManager xử lý gửi nền. Bộ lọc riêng tư không phát hiện được mọi dữ liệu nhạy cảm. Không thu thập OTP, mật khẩu hoặc thông báo thô. Xem [Samsung Routines](SAMSUNG_ROUTINES.md), [V2.5](V2.5-UPDATE.md).

<a id="ios"></a>
## 7. 🍎 iPhone / iOS: sử dụng ios-bank-noti-api

**Nếu sử dụng iPhone, hãy chuyển sang repository iOS gốc, không tải APK Android.**

<div align="center">

[![GitHub iOS](https://img.shields.io/badge/GitHub-ios--bank--noti--api-181717?style=for-the-badge&logo=github)](https://github.com/khoa95hg/ios-bank-noti-api)

[![Deploy iOS Worker](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/khoa95hg/ios-bank-noti-api)

[![iOS Shortcuts](https://img.shields.io/badge/iOS-Shortcuts-007AFF?style=for-the-badge&logo=apple&logoColor=white)](https://www.icloud.com/shortcuts/2aada5e0d0044376a72bfe3a7f8ca717)
[![Video guide](https://img.shields.io/badge/Video-Huong_dan-FF0000?style=for-the-badge&logo=youtube&logoColor=white)](https://youtu.be/Fxo0AQ1sL0Y)

</div>

Dự án [khoa95hg/ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api) do Nguyễn Duy Khoa phát triển. Theo tài liệu tác giả, giải pháp hướng tới thông báo biến động số dư ACB ONE qua iPhone Shortcuts, Cloudflare Worker và D1. Ngân hàng khác cần quy tắc parser riêng. Luồng iOS chưa được kiểm thử đầu cuối trong BankNotiAndroid.

### A. Quy trình kết nối iPhone qua dự án gốc

1. Mở [README iOS](https://github.com/khoa95hg/ios-bank-noti-api#readme) và làm theo hướng dẫn triển khai tại đó.
2. Tạo Worker và D1 riêng cho iOS trên Cloudflare; kiểm tra binding `DB` và thiết lập secret `BANK_API_KEY` riêng. Không tái sử dụng D1 hoặc khóa của Android.
3. Lấy URL HTTPS của Worker iOS. Xem [phím tắt tác giả cung cấp](https://www.icloud.com/shortcuts/2aada5e0d0044376a72bfe3a7f8ca717) và [video hướng dẫn](https://youtu.be/Fxo0AQ1sL0Y). Kiểm tra toàn bộ hành động, URL đích và dữ liệu sẽ gửi trước khi cấp quyền hoặc nhập khóa.
4. Làm theo hướng dẫn Shortcuts của repo gốc với Worker và khóa iOS của bạn. Khả năng trigger phụ thuộc phiên bản iOS, ứng dụng nguồn và quyền thực tế; nếu không có trigger tương ứng thì không coi như đã kết nối tự động.
5. Kiểm thử bằng dữ liệu giả lập đã loại bỏ thông tin định danh trên môi trường riêng. Bản iOS gốc có thiết kế truyền `rawText`, vì vậy cần đánh giá và điều chỉnh riêng tư trước khi dùng dữ liệu thực. Không gửi OTP, mật khẩu, mã xác thực, số dư hoặc thông báo chứa dữ liệu nhạy cảm.

### B. Android và iOS có dùng chung API được không?

| Đặc điểm | BankNotiAndroid V2.5.2 | ios-bank-noti-api gốc |
| --- | --- | --- |
| Nguồn | Android Notification Access | iPhone Shortcuts (theo tài liệu upstream) |
| Payload | Các trường chuẩn hóa | `rawText`, phân tích ở Worker |
| Mã giao dịch | 64 ký tự hex thường | MD5, 32 ký tự theo luồng mặc định |
| Thời gian | ISO UTC có Z | Định dạng do parser iOS trả về |
| Khóa | BANK_API_KEY ghi / BANK_READ_KEY đọc | BANK_API_KEY theo repo gốc |
| D1 | Schema và migration Android | Schema iOS riêng |
| Gateway V3.1 | Chưa đọc trực tiếp D1 | Chưa có adapter |

**Không chỉ thay URL và key của Shortcuts gốc rồi trỏ vào Worker Android.** Hai API không tương thích trực tiếp. Muốn hợp nhất trong tương lai cần adapter chuẩn hóa, chống trùng liên thiết bị, kiểm soát dữ liệu và kiểm thử độc lập. Chưa có sẵn trong repo này.

### C. Kiểm tra Worker Android từ iPhone (tùy chọn, không ghi)

Nếu chỉ muốn thử kết nối Worker Android từ iPhone, tạo Shortcut thủ công: thêm URL `https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/health`; thêm Ask for Input để nhập khóa ghi thử nghiệm; thêm Get Contents of URL (GET, header `X-API-Key` lấy từ biến nhập liệu); thêm Show Result. Kết quả dự kiến `{"status":"ok","schema":251}`.

Health không có nghĩa đã đồng bộ giao dịch iPhone. Không lưu khóa thật vào Shortcut chia sẻ hoặc đặt khóa trong URL. Gateway V3.1 chỉ chạy loopback PC, không truy cập được qua localhost của iPhone.

Tài liệu: [Apple Shortcuts](https://support.apple.com/guide/shortcuts/welcome/ios) · [Mã nguồn iOS](https://github.com/khoa95hg/ios-bank-noti-api) · [API Android](docs/API.md).

<a id="checkout"></a>
## 8. Checkout V2: demo và đối chiếu lịch sử

Từ `tests api`:

```powershell
py -m pip install -r requirements.txt
py server.py
```

Mở [127.0.0.1:8765](http://127.0.0.1:8765), dùng số tiền demo, thử chức năng mô phỏng. Không cần Worker và không chuyển tiền thật. V2 lưu đơn trong RAM, hết hạn 10 phút, khởi động lại mất đơn. Có thể đổi port bằng `py server.py --port 8775`.

Nếu cần đọc nhật ký Worker Android riêng, sửa biến `API` ở đầu `tests api/server.py`:

```python
API = 'https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/transactions?type=IN&limit=200'
```

Tạo file key nếu chưa có, không ghi đè file hiện có:

```powershell
if (!(Test-Path '.\key.txt')) { Copy-Item '.\key.txt.example' '.\key.txt' }
notepad.exe '.\key.txt'
```

Điền một dòng `BANK_READ_KEY` (giá trị thuần hoặc dạng `BANK_READ_KEY=...`). Không commit file. Sau đó `py server.py --live`. Kỳ vọng console in `API read OK`. Trong trang 8765, mở đối chiếu lịch sử, tải bản ghi và đối chiếu số tiền/nội dung. `--live` ở V2 chỉ đọc nhật ký, không phải xác minh thanh toán.

| Status V2 | Ý nghĩa |
| --- | --- |
| `waiting` / `expired` | Chờ / hết hạn |
| `review` | Thiếu, sai hoặc nhiều ứng viên |
| `matched` | Khớp nhật ký, chưa xác minh thanh toán |
| `demo_success` | Mô phỏng thành công |

QR live V2 có thể gửi thông tin người nhận, mã đơn và số tiền tới VietQR. Không dùng tài khoản mặc định; nếu chỉ đọc lịch sử, không tạo QR live. V3.1 không có QR chuyển tiền thật.

<a id="testing"></a>
## 9. Kiểm thử

Từ gốc repository:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File 'tests api/Regression.ps1' -SkipAndroid
```

Bỏ `-SkipAndroid` nếu đã có SDK/JDK/Gradle. Chạy riêng V3.1:

```powershell
$env:PYTHONPATH = (Resolve-Path 'tests api').Path
try { py -m unittest discover -s 'tests api/tests' -v }
finally { Remove-Item Env:PYTHONPATH -ErrorAction SilentlyContinue }
```

Các mốc test ghi nhận trong README trước đây: V3.1 35/35 trên Linux, Worker 12/12 và Checkout V2 4/4 trong lượt hồi quy V3.0.2 Windows. Đây là kết quả lịch sử, không phải kết quả kiểm thử lại của bản tài liệu này. Kỳ vọng hồi quy V3.1 gồm 51 test Python/Node cộng kiểm tra cú pháp JS; Android chạy riêng. Xem [REPORT V3.1](tests%20api/REPORT-V3.1.md) và [GitHub Actions](https://github.com/hunglunnanew/BankNotiAndroid/actions). Không cần gọi ngân hàng thật hoặc deploy để chạy test sandbox.

<a id="troubleshooting"></a>
## 10. Lỗi thường gặp

| Hiện tượng | Kiểm tra |
| --- | --- |
| 401 / 403 | Đúng loại khóa, Worker, scope, Host/Origin |
| 422 | Payload, schema, trường bị chặn, hoặc dùng live trong V3 |
| 500 / 503 Worker | Secret runtime, D1 binding, migration |
| `/admin` trả 404 | Đúng Gateway V3.1 và port 8766 |
| `unrecognized arguments --v3` | Chạy installer hoặc `gateway_server.py serve` |
| Không thấy lịch sử D1 trong V3 | V3 dùng SQLite sandbox độc lập; dùng Checkout V2 |
| Không nhận giao dịch iPhone | Kiểm tra repo iOS, trigger thực tế, Worker riêng, parser; không trỏ vào Worker Android |
| Port đã được sử dụng | Dừng server cũ hoặc đổi port |
| `can't open file ...server.py` | Mở terminal tại đúng `tests api` |
| Webhook không đến | Signing secret, merchant, port, dispatcher và cursor |
| Thiếu module Python | `py -m pip install -r 'tests api/requirements.txt'` tại gốc repo |
| Thiếu Android SDK | Ghi nhận bỏ qua Android hoặc chạy Build APK trên Actions |

<a id="maintenance"></a>
## 11. Bảo mật và cấu trúc repository

```text
BankNotiAndroid/
├── app/                       # Android Kotlin
├── cloudflare-worker/          # Worker, D1 migrations
├── tests api/                  # Checkout V2 và Gateway V3.1
│   ├── server.py
│   ├── gateway.py / gateway_server.py / admin.py
│   ├── webhook.py / install_gateway.py
│   ├── static/ / examples/ / sdk/ / docs/ / tests/
│   ├── Regression.ps1
│   └── key.txt.example
├── docs/API.md
├── tests/
├── .github/workflows/
├── wrangler.jsonc / package.json
├── AGENTS.md
└── README.md
```

- Không commit `key.txt`, `.env`, `.dev.vars`, SQLite, `data/`, backup hoặc signing key. File mẫu chỉ chứa placeholder. Nếu lộ khóa, xoay vòng và kiểm tra lịch sử Git; `.gitignore` không xóa dữ liệu đã commit.
- Không thu thập OTP, mật khẩu, mã xác thực hoặc thông báo thô trong BankNotiAndroid. Dùng quyền tối thiểu, HTTPS và hạ tầng riêng.
- Backup Dashboard chỉ chứa SQLite sandbox, có thể chứa secret; không chia sẻ. Thử khôi phục trên bản sao và cổng khác, tránh webhook trùng đích.
- Không mở hoặc tunnel Gateway V3 ra Internet. Không coi notification-derived record hoặc sandbox event là xác minh thanh toán.

<a id="ai-integration"></a>
## 12. Dành cho AI Coding Agents: tích hợp website

Đọc [AGENTS.md](AGENTS.md) và [REST API & SDK](tests%20api/docs/API.md), [Admin API](tests%20api/docs/V3.1.md), [Webhook](tests%20api/docs/WEBHOOK.md), mã nguồn và test trước khi chỉnh sửa. Giữ thiết kế và stack hiện có của website; tích hợp bằng adapter nhỏ ở backend.

### Setup local

Từ `tests api` (chỉ tạo merchant nếu chưa có):

```powershell
py install_gateway.py
py server.py --v3 merchant website-test
py server.py --v3 key website-test --scopes 'orders:read,orders:write'
py server.py --v3 serve
```

Cấu hình đề xuất cho backend website (tên biến do website định nghĩa):

```dotenv
LUNNA_BASE_URL=http://127.0.0.1:8766
LUNNA_SANDBOX_KEY=REPLACE_LOCALLY_WITH_MERCHANT_KEY
LUNNA_MODE=sandbox
LUNNA_WEBHOOK_SECRET=REPLACE_LOCALLY_WITH_SIGNING_SECRET
```

Khóa chỉ lưu trong môi trường backend hoặc secret store; không dán vào prompt, frontend, Git hoặc log. Signing secret chỉ cần khi có receiver. Dùng scope test riêng cho mô phỏng.

### Prompt mẫu dành cho AI

> Hãy tích hợp website hiện tại với Lunna Banking Hub V3.1 ở chế độ sandbox local. Đọc AGENTS.md, tài liệu API, webhook, implementation và tests trước. Giữ nguyên framework, giao diện và chức năng hiện có. Tạo adapter backend dùng X-Lunna-Key, tính số tiền từ dữ liệu giỏ hàng tin cậy, duy trì mapping orderId/id, kiểm tra quyền sở hữu đơn, retry idempotent, xử lý lỗi và hết hạn. Hiển thị rõ trạng thái mô phỏng; không kích hoạt giao hàng, xác nhận thanh toán thật hoặc doanh thu. Nếu có webhook, xác minh chữ ký HMAC, mode, ID và chống trùng bền vững trước ACK. Chạy test repository và website, ghi PASS/FAIL/SKIP thực tế, danh sách file đổi, cấu hình, rollback và giới hạn. Không deploy, xoay khóa hoặc làm lộ dữ liệu thật.

### Checklist nghiệm thu

- [ ] Website cũ vẫn chạy, Gateway health hoạt động local.
- [ ] Secret chỉ ở backend, scope phù hợp; không đọc chéo đơn.
- [ ] Tạo, đọc, hủy, retry và xử lý lỗi/hết hạn đúng hợp đồng.
- [ ] Webhook (nếu dùng) xác minh chữ ký, chống trùng và ACK đúng.
- [ ] Trạng thái sandbox không kích hoạt giao dịch hoặc giao hàng thật.
- [ ] Test được ghi kết quả thật; có tài liệu setup, rollback, giới hạn.

---

<div align="center">

**Lunna Banking Hub · Developed by [hunglunnanew](https://github.com/hunglunnanew)**

[Android API](https://developer.android.com/reference/android/service/notification/NotificationListenerService) · [Cloudflare Workers](https://developers.cloudflare.com/workers/) · [D1](https://developers.cloudflare.com/d1/) · [GitHub Actions](https://github.com/hunglunnanew/BankNotiAndroid/actions)

Dự án iOS tham khảo: [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api) của Nguyễn Duy Khoa (MIT). Giữ nguyên [NOTICE.txt](NOTICE.txt) và [LICENSE-original-MIT.txt](LICENSE-original-MIT.txt) khi phân phối phần mã chuyển thể.

</div>
