# Webhook sandbox V3.0.1

Chỉ chạy trên máy tính local, không có tiền thật. Không dùng API key ngân hàng, không đẩy dữ liệu ngân hàng hoặc đơn live vào đây. Không mở port ra Internet. Receiver ví dụ chỉ lưu ID sự kiện để chống lặp; không giao hàng hoặc cấp quyền dịch vụ.

## 1. Chuẩn bị

Từ thư mục gốc repo, nếu chưa tạo merchant, chạy:

```powershell
py "tests api/gateway_server.py" merchant demo-shop
py "tests api/gateway_server.py" key demo-shop --scopes orders:read,orders:write,sandbox:simulate,events:read
```

Giữ signing secret và key sandbox riêng. Nếu đã có merchant thì bỏ qua bước tạo; dùng signing secret đã lưu. Không chia sẻ khóa trong chat hoặc commit Git. Nếu mất secret, tạo merchant sandbox mới.

## 2. Ba cửa sổ PowerShell (đều ở thư mục gốc)

Cửa sổ 1: `py "tests api/gateway_server.py" serve`

Cửa sổ 2: `py "tests api/examples/webhook_receiver.py"` rồi nhập signing secret của merchant. Receiver mở 127.0.0.1:8768.

Cửa sổ 3: `py "tests api/webhook.py" demo-shop`

Mở http://127.0.0.1:8766, tạo đơn sandbox và chọn Giả lập. Receiver sẽ hiện `sandbox.order.created`, `sandbox.order.simulated`. Các sự kiện tạo trước đó cũng được giao lần đầu. Không cần thao tác trên tài khoản ngân hàng. Ctrl+C dừng từng chương trình.

Đổi port receiver: thêm `--port 8769` vào cả lệnh cửa sổ 2 và 3. Dispatcher chỉ gửi đến `127.0.0.1`, đường dẫn cố định `/webhook/sandbox`; không nhận URL bên ngoài. Với database sandbox khác, dùng `--db` tương ứng trong dispatcher và gateway; receiver có database ID riêng.

## 3. Hợp đồng

POST JSON event, `X-Lunna-Signature` HMAC-SHA256 trên JSON canonical (sort keys, không khoảng trắng phân cách, UTF-8), `X-Lunna-Event-ID`, `X-Lunna-Mode: sandbox`. Receiver xác minh chữ ký và chế độ, lưu ID bền vững trước khi trả 2xx. Sự kiện mang `mode: sandbox`, `verified: false`, không có trạng thái PAID. Nếu receiver lỗi, dispatcher giữ cursor và retry với backoff tối đa 60 giây; chỉ cập nhật cursor khi có 2xx. Giao ít nhất một lần, có thể lặp khi mất ACK; receiver phải deduplicate. Chạy một dispatcher cho mỗi merchant/port để tránh gửi song song dư thừa. Đổi port tạo cursor riêng và replay các sự kiện cũ. Không theo redirect. Đây không phải hệ thống webhook production, không có DLQ hoặc TLS remote.

## 4. Các phần chưa triển khai

- iPhone: server sandbox chỉ lắng nghe loopback PC. Không thể dùng localhost iPhone để truy cập PC; chưa có shortcut tự động hoặc kiểm thử thiết bị. Cần thiết kế nguồn dữ liệu được iOS hỗ trợ và được người dùng cấp quyền; không gửi nội dung thông báo thô.
- Live: cần tích hợp chính thức có môi trường sandbox, xác thực webhook của nhà cung cấp, đối chiếu đơn và chống replay. Không thay thế xác minh ngân hàng bằng dữ liệu notification hoặc mô phỏng. Chưa có provider live được cấu hình.

## V3.1: tự động gửi trong Gateway

Có thể bật dispatcher ngay trong trang `/admin`, mục Webhook & sự kiện. Chỉ cần chạy receiver mẫu ở cửa sổ riêng, chọn merchant/cổng local và bật. Không chạy dispatcher CLI cho cùng merchant/cổng đồng thời. Cấu hình và cursor giữ trong SQLite sandbox. Các giới hạn loopback/HMAC/giả lập vẫn giữ nguyên.
