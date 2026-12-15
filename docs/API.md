# API V2.3

Đây là nhật ký thông báo cá nhân, không phải API xác thực giao dịch ngân hàng.

- POST `/api/transactions`: khóa ghi `BANK_API_KEY` trong `X-API-Key`, 5 trường bắt buộc `transactionNumber` (SHA-256 dạng hex), `amount` (số nguyên VND dương), `currency` (VND), `type` (IN/OUT), `transactionDate` (UTC ISO, thời điểm nhận thông báo). V2.3 nhận thêm trường description tùy chọn (chuỗi 1–120 ký tự, đã lọc, không nhận null khi POST); không nhận rawText, sourceLabel hoặc dữ liệu tài khoản.
- GET `/api/transactions`: khóa quản trị `BANK_READ_KEY` trong header; tùy chọn `limit`, `type`. Trả description (null với bản ghi cũ hoặc không có nội dung).
- DELETE `/api/transactions?confirm=delete-all`: khóa quản trị; xóa tất cả bản ghi từ D1. Không xóa bản ghi trên điện thoại.

Mã HTTP: 201 tạo mới, 200 thành công/trùng, 401 sai khóa, 422 sai payload, 503 thiếu cấu hình. Không dùng query string chứa khóa. Không ghi khóa vào README, GitHub Issues hoặc ảnh chụp. Chỉ dùng Worker và tài khoản do mình quản lý.

Migration `0002_description.sql` thêm cột description, giữ nguyên bản ghi cũ. Cần áp dụng migration trước khi triển khai Worker mới. Duplicate POST không sửa dữ liệu cũ. Chỉ dùng dữ liệu giả lập khi kiểm thử.
