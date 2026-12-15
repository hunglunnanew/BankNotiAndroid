# API V2

Đây là nhật ký thông báo cá nhân, không phải API xác thực giao dịch ngân hàng.

- POST `/api/transactions`: khóa ghi `BANK_API_KEY` trong `X-API-Key`, chỉ 5 trường `transactionNumber` (SHA-256 dạng hex), `amount` (số nguyên VND dương), `currency` (VND), `type` (IN/OUT), `transactionDate` (UTC ISO, thời điểm nhận thông báo). Không nhận rawText hoặc dữ liệu tài khoản.
- GET `/api/transactions`: khóa quản trị `BANK_READ_KEY` trong header; tùy chọn `limit`, `type`.
- DELETE `/api/transactions?confirm=delete-all`: khóa quản trị; xóa tất cả bản ghi từ D1. Không xóa bản ghi trên điện thoại.

Mã HTTP: 201 tạo mới, 200 thành công/trùng, 401 sai khóa, 422 sai payload, 503 thiếu cấu hình. Không dùng query string chứa khóa. Không ghi khóa vào README, GitHub Issues hoặc ảnh chụp. Chỉ dùng Worker và tài khoản do mình quản lý.
