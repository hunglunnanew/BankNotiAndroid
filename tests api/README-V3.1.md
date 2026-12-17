# Lunna Banking Hub V3.1 — Unified Dashboard (sandbox)

Gói cập nhật kế thừa V3.0.2 và chép thẳng vào `tests api`, không tạo thư mục `v3`. Giữ nguyên mã Checkout V2, APK, Cloudflare Worker/D1, file khóa và database hiện có. Chỉ các file gateway sandbox và CI được bổ sung/cập nhật.

- Dashboard quản trị tại `/admin`, responsive và dark mode.
- Tổng quan, danh sách đơn có lọc/phân trang, Merchant, cấp/thu hồi API Key, cấu hình webhook cục bộ, sự kiện, Playground, sao lưu và nhật ký quản trị.
- Khóa admin tách biệt khóa merchant, chỉ loopback. Webhook thử nghiệm tự chạy trong Gateway khi bật; không cần chạy dispatcher riêng.

## Bắt đầu nhanh

```powershell
cd "C:\Users\ASUS\Desktop\BankNotiAndroid_GitHub - Copy\tests api"
py install_gateway.py
py server.py --v3 admin-key
py server.py --v3 serve
```

Mở http://127.0.0.1:8766/admin. Chỉ chạy `admin-key` khi tạo/đổi khóa; không chạy mỗi lần mở. Khóa admin cũ bị thu hồi khi chạy lại lệnh. Tạo Merchant và API Key trong Dashboard rồi thử đơn ở `/`.

Xem [hướng dẫn chi tiết](docs/V3.1.md), [REST API](docs/API.md), [Webhook](docs/WEBHOOK.md), [báo cáo](REPORT-V3.1.md). Chỉ sandbox, không chuyển tiền, không xác nhận thanh toán thật. Không commit `key.txt`, database, backup hay bí mật.
