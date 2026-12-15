# API V2.4

Nhật ký thử nghiệm từ thông báo, không phải API ngân hàng chính thức hay chứng từ thanh toán. Chỉ thử với dữ liệu giả lập trên Worker/D1 do mình quản lý.

- POST `/api/transactions`: header `X-API-Key` với `BANK_API_KEY`. 5 trường bắt buộc: transactionNumber (64 hex), amount (số nguyên VND dương, tối đa 10^12), currency (`VND`), type (`IN`/`OUT`), transactionDate (ISO UTC). Tùy chọn `description` (1–120 ký tự, lọc dữ liệu nhạy cảm) và `provider` (ID nhãn có trong danh mục; không phải package hay văn bản tự do). Không nhận rawText, sourceLabel, số tài khoản hay khóa xác thực. Hai trường tùy chọn không nhận null khi POST. App chỉ gửi các trường này khi duyệt riêng từng bản ghi.
- GET `/api/transactions`: `BANK_READ_KEY`, có `limit` (1–200) và `type`. Trả trường cũ cùng description/provider (null nếu thiếu), currency VND.
- GET `/api/health`: `BANK_API_KEY`, xác minh quyền ghi và truy vấn schema D1, không tạo bản ghi. Response 200 `{"status":"ok","schema":24}`. Không gửi giao dịch qua endpoint này.
- DELETE `/api/transactions?confirm=delete-all`: khóa đọc/xóa, thao tác không thể hoàn tác từ app; không dùng trên dữ liệu cần giữ.

Mã HTTP: 201 mới, 200 thành công/trùng, 401 sai khóa, 422 dữ liệu không hợp lệ, 503 thiếu cấu hình, 500 lỗi xử lý/schema. Không gửi khóa trong URL, log, ảnh hay GitHub. Duplicate POST không cập nhật dữ liệu cũ.

Migration 0002_description.sql và 0003_provider.sql thêm cột nullable, giữ nguyên bản ghi cũ. Dùng lệnh deploy từ thư mục gốc sau khi xác nhận đúng database. Không dùng SQL ALTER thủ công cùng với migration. Payload V2.2/V2.3 vẫn hợp lệ sau nâng cấp.

Ví dụ JSON giả lập (không phải giao dịch thực):

```json
{"transactionNumber":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa","amount":50000,"currency":"VND","type":"IN","transactionDate":"2026-12-15T00:00:00Z","description":"TEST Thanh toán DH001","provider":"tpbank_mobile"}
```

Đọc bằng khóa đọc, không dùng khóa ghi để đọc danh sách. Không đưa khóa thật vào code.
