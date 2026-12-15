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

## Mục lục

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
| Ngân hàng/ví | Có thể chọn nguồn đã cài; parser chỉ nhận mẫu hỗ trợ |
| Phiên bản | Repository V2.1.0; APK versionName 2.0.0 |

Có hai chế độ: lưu cục bộ (không cần Cloudflare) và đồng bộ tùy chọn (cần Worker, D1, hai secret). Chỉ dữ liệu tối thiểu được đồng bộ: số tiền VND, chiều IN/OUT, thời điểm quan sát và mã định danh. Không gửi tên ngân hàng, số tài khoản, số dư, nội dung chuyển khoản hay thông báo thô.

## 2. Tải APK trên GitHub

1. Đăng nhập GitHub.
2. Mở [Actions → Build APK](https://github.com/hunglunnanew/BankNotiAndroid/actions/workflows/android-build.yml).
3. Chọn lượt chạy có dấu tích xanh. [Build #4](https://github.com/hunglunnanew/BankNotiAndroid/actions/runs/49458395634) đã thành công ngày 15/12/2026.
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
4. Sao chép URL HTTPS gốc, ví dụ minh họa `https://banknoti-lunna.example-subdomain.workers.dev`. Thay bằng địa chỉ thực tế được cấp; không dùng nguyên địa chỉ minh họa.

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

Mở PowerShell hoặc CMD, thay URL ví dụ bằng URL Worker của bạn:

```text
curl.exe -i "https://YOUR-WORKER.YOUR-SUBDOMAIN.workers.dev/api/transactions"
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
| Lịch sử trên thiết bị | Xem tối đa 50 bản ghi gần nhất |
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

Chỉ 5 trường được chấp nhận khi ghi: `transactionNumber`, `amount`, `currency`, `type`, `transactionDate`. VND là tiền tệ hiện hỗ trợ. Thời gian là thời điểm quan sát thông báo, không nhất thiết là thời gian thực hiện giao dịch.

Payload cục bộ và khóa ghi được mã hóa khi lưu bằng Android Keystore; metadata hàng đợi không mã hóa. Không lưu hoặc gửi văn bản thông báo thô. Lọc OTP theo quy tắc không phải bảo đảm tuyệt đối. Tạm dừng hoặc tắt đồng bộ không nhất thiết hủy request đang gửi; xóa trên máy không xóa bản ghi D1. Chỉ dùng dữ liệu giả lập trong quá trình đánh giá hệ thống.

## 8. Xử lý lỗi

| Hiện tượng | Cách kiểm tra |
|---|---|
| Vui lòng điền vào trường này | Dán đủ hai khóa đã tạo ở mục 3 |
| Deploy lỗi | Xem deployment/build log, kiểm tra đúng repo, root và deploy command |
| D1 migration lỗi | Kiểm tra database đã tạo, binding `DB`, database_id và quyền triển khai |
| HTTP 401 | Nếu không gửi khóa thì bình thường; nếu có khóa thì kiểm tra đúng loại secret |
| HTTP 404 | Kiểm tra đúng Worker URL, path `/api/transactions`; root trả 404 là dự kiến |
| HTTP 503 | Kiểm tra hai secret runtime khác nhau, đủ dài và binding DB |
| HTTP 422 | Dữ liệu sai định dạng hoặc không đủ đúng 5 trường |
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

**Trạng thái xác minh:** GitHub Actions Build APK #4 đã thành công, gồm unit test và tạo artifact. [REPORT.md](REPORT.md) ghi lại kiểm thử cục bộ ban đầu. Chưa xác minh triển khai Cloudflare trên tài khoản thực, hoạt động toàn bộ trên Samsung A12 thật hoặc tương thích parser với mọi ngân hàng/ví. Không coi APK debug là sản phẩm đã kiểm định bảo mật.

Maintainer: [hunglunnanew](https://github.com/hunglunnanew). Tham khảo [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api), Nguyễn Duy Khoa, MIT. Giữ [giấy phép gốc](LICENSE-original-MIT.txt). Backend Android tách riêng dự án iOS.

Tài liệu chính thức: [Deploy to Cloudflare](https://developers.cloudflare.com/workers/platform/deploy-buttons/), [Cloudflare build configuration](https://developers.cloudflare.com/workers/ci-cd/builds/configuration/), [Cloudflare Secrets](https://developers.cloudflare.com/workers/configuration/secrets/), [D1](https://developers.cloudflare.com/d1/get-started/), [GitHub Actions artifacts](https://docs.github.com/en/actions/how-tos/manage-workflow-runs/download-workflow-artifacts), [Android NotificationListenerService](https://developer.android.com/reference/android/service/notification/NotificationListenerService).
