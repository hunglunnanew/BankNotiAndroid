# Lunna Checkout Gateway 3.0.1 – tích hợp trực tiếp tests api

Đây là bản ghép module sandbox V3.0.1 vào thư mục Checkout hiện có. Không phải V3.1 live. Không có thư mục v3 mới, không thay APK, Worker, D1, migrations, hoặc key.txt. Không ghi đè giao diện cũ (index.html, app.js, history.js, style.css) hay server.py bằng bản cũ. Giao diện Gateway nằm trong static/ và vẫn dùng cổng riêng. Các tệp mới không đụng đến cơ sở dữ liệu ngân hàng.

## Cài đặt

1. Dừng Checkout đang chạy. Sao lưu thay đổi riêng. Giải nén ZIP tại thư mục gốc repository, để thư mục `tests api` được hợp nhất với thư mục đang có (không xóa trước). Nếu đã tùy chỉnh `.gitignore` hoặc workflow `v3-sandbox.yml`, hợp nhất các quy tắc thay vì ghi đè tùy chỉnh.
2. Từ PowerShell trong repository chạy:

```powershell
cd "C:\Users\ASUS\Desktop\BankNotiAndroid_GitHub"
py "tests api/install_gateway.py"
```

Installer chỉ bổ sung nhánh `--v3` vào khối `__main__` của server.py hiện tại, không thay đổi các hàm cũ. Nếu không nhận ra cấu trúc, installer từ chối sửa. Có thể bỏ qua installer và dùng `gateway_server.py` trực tiếp thay cho `server.py --v3`. Không cần deploy Cloudflare.

3. Nếu trước đây đã tạo DB tại `v3/data`, dừng toàn bộ Gateway/dispatcher/receiver. Có thể giữ thư mục cũ và dùng `--db` khi chạy từng tiến trình, hoặc sao chép thư mục data sang `tests api/data` **chỉ khi đích chưa tồn tại**. Không ghi đè database hiện có, không commit DB/secret; nếu hai bên đã có dữ liệu, giữ riêng hai DB. Không cần xóa thư mục v3 cũ.

## Chạy

```powershell
cd "C:\Users\ASUS\Desktop\BankNotiAndroid_GitHub\tests api"
py server.py --v3 merchant demo-shop
py server.py --v3 key demo-shop --scopes orders:read,orders:write,sandbox:simulate,events:read
py server.py --v3 serve
```

Chỉ tạo merchant/key khi chưa có trong DB. Lưu signing secret và API Key sandbox riêng, không chia sẻ. Mở http://127.0.0.1:8766. Tạo đơn, nhấn Giả lập, kiểm tra trạng thái SIMULATED_SUCCESS. Không có PAID thật. Checkout cũ tiếp tục dùng `py server.py` trên cổng 8765; chế độ đọc nhật ký hiện hữu không bị sửa. Không mở server sandbox ra Internet.

Webhook: mở hai PowerShell bổ sung trong `tests api`:

```powershell
py examples/webhook_receiver.py
```

```powershell
py webhook.py demo-shop
```

Receiver hỏi signing secret; dispatcher chỉ gửi loopback. Xem [WEBHOOK.md](docs/WEBHOOK.md) và [API.md](docs/API.md). SDK Python tại sdk/lunna.py; ví dụ `py examples/shop.py`. API sử dụng X-Lunna-Key, không dùng BANK_API_KEY hay BANK_READ_KEY. Khóa sandbox lưu hash, signing secret nằm trong SQLite cục bộ chưa mã hóa; bảo vệ thư mục data. Các sự kiện chỉ là sandbox.

## Kiểm thử

Từ thư mục repository:

```powershell
$env:PYTHONPATH = (Resolve-Path 'tests api').Path
py -m unittest discover -s 'tests api/tests' -v
node --check 'tests api/static/app.js'
Remove-Item Env:PYTHONPATH
powershell -NoProfile -ExecutionPolicy Bypass -File 'tests api/Regression.ps1'
```

Script hồi quy cần Python, Node 22.13+, JDK 17, Android SDK 35, Gradle 8.9. Dùng `-SkipAndroid` nếu chưa có SDK; khi đó phải chạy Android CI riêng. CI mới không deploy hay ghi giao dịch thật. Cần chạy bộ hồi quy trên chính repository trước khi commit. Xem REPORT-Gateway.md.

## Git

```powershell
git check-ignore -v -- 'tests api/key.txt' 'tests api/data/sandbox.sqlite3'
git add -- 'tests api' .github/workflows/v3-sandbox.yml
git diff --cached --stat
git ls-files -- ':(glob)**/key.txt' ':(glob)**/*.sqlite3' ':(glob)**/*.sqlite3-*'
```

Kiểm tra không có secret, DB, thay đổi ngoài ý muốn. Sau đó commit và push. Không tích hợp thanh toán live chính thức, iOS tự động hoặc webhook Internet trong gói này.
