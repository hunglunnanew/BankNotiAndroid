# API V2.5.2

Ứng dụng gửi JSON tới Worker đã cấu hình sau khi người dùng đồng ý đồng bộ. Mỗi yêu cầu dùng header `X-API-Key`.

| Endpoint | Khóa | Kết quả |
|---|---|---|
| POST `/api/transactions` | `BANK_API_KEY` | HTTP 201 với `created` khi tạo mới. Khi trùng mã, trả 200 với `enriched` nếu đã điền trường thiếu hoặc `duplicate_ignored` nếu dữ liệu giữ nguyên. |
| POST `/api/transactions/enrich` | `BANK_API_KEY` | Điền trường thiếu cho giao dịch đã gửi từ phiên bản cũ. Nếu D1 đã xóa giao dịch thì yêu cầu được bỏ qua. |
| GET `/api/transactions` | `BANK_READ_KEY` | Danh sách hỗ trợ `limit` từ 1 đến 200 và bộ lọc `type`. Trường tùy chọn trả về `null` nếu còn trống. |
| GET `/api/health` | `BANK_API_KEY` | Kiểm tra schema và migration. Khi sẵn sàng trả về `{"status":"ok","schema":251}`. |
| DELETE `/api/transactions?confirm=delete-all` | `BANK_READ_KEY` | Xóa toàn bộ giao dịch trên D1. |

Hai endpoint POST nhận cùng một cấu trúc. Năm trường bắt buộc gồm `transactionNumber` (64 chữ số hex viết thường), `amount` (số nguyên dương đến 10¹²), `currency` (`VND`), `type` (`IN` hoặc `OUT`) và `transactionDate` (ISO UTC). API nhận thêm `description` dài 1–512 điểm mã Unicode và `provider` thuộc danh mục ngân hàng/ví. Bỏ qua trường tùy chọn khi thiếu. Giá trị `null` cho trường tùy chọn, trường lạ và nội dung bị bộ lọc riêng tư chặn đều trả HTTP 422. Thân yêu cầu tối đa 8 KiB.

Android tra mã gói hoặc tên ứng dụng trong danh mục để xác định `provider`. Với ứng dụng được chọn thủ công mà danh mục chưa biết, payload bỏ qua `provider`. Tên tự nhập và mã gói chỉ dùng cục bộ.

Khi bổ sung dữ liệu, Worker đối chiếu mã giao dịch, số tiền, chiều và thời điểm. Một lần gửi lại chỉ điền `description` hoặc `provider` còn trống. Migration `0004_full_description.sql` mở rộng giới hạn D1 và giữ dữ liệu hiện có. Để áp dụng trên Worker do bạn quản lý, kiểm tra binding `DB` rồi chạy `npm run deploy` từ thư mục gốc.

Ví dụ giao dịch giả lập sau khi ứng dụng tách trường chuyển khoản của VCB

```json
{
  "transactionNumber": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
  "amount": 310000,
  "currency": "VND",
  "type": "IN",
  "transactionDate": "2026-12-15T00:00:00Z",
  "provider": "vcb_digibank",
  "description": "DH12345678 – Đặng  Hà, đợt 2!"
}
```
