# Báo cáo kiểm thử V3.1

Cơ sở: ZIP tích hợp V3.0.1 + hotfix Windows V3.0.2 đã cung cấp. Không truy cập server live, không sử dụng khóa thật. Không ghi đè file legacy hoặc cấu hình Worker.

| Kiểm tra tại môi trường thực thi | Kết quả |
|---|---|
| 25 test V3.0.2 trước cập nhật | PASS |
| 25 test V3.0.2 sau cập nhật | PASS |
| 10 test admin mới (DB, HTTP, phân quyền, backup, webhook nền, migration bổ sung) | PASS |
| Tổng test hiện tại | 35/35 PASS |
| Node --check static/app.js và static/admin.js | PASS |
| Python compile và kiểm tra ZIP | Xem lệnh kiểm tra đóng gói |
| Browser UI tự động | BLOCKED: Chromium ERR_BLOCKED_BY_ADMINISTRATOR khi truy cập localhost; chưa kiểm thử thao tác UI |
| Windows Python 3.14 với V3.1 | Chưa chạy; CI được giữ lại |
| Worker V2.5.2 và Checkout V2 | Không đổi; 12+4 test đã đạt trong log V3.0.2 của người dùng, chưa chạy lại cho V3.1 tại đây |
| Android build/device và Cloudflare deploy | Chưa chạy |

Python 3.13.5; Node 22.16.0; SQLite tạm. Không khẳng định không có lỗi. Bản V3.1 là nâng cấp sandbox cục bộ, không tích hợp nhà cung cấp thanh toán live hoặc iOS tự động.

## Checklist UI Windows

- Mở /admin, khóa admin sai bị từ chối; khóa hợp lệ mở trang.
- Tạo merchant mới, khóa chỉ đọc không thể tạo đơn; khóa có đủ quyền tạo/giả lập/hủy đơn tại /.
- Lọc đơn theo website/trạng thái; trang chi tiết chỉ sandbox.
- Bật receiver, cấu hình cổng, tạo đơn, xem cursor; dừng receiver và bật lại để thử retry.
- Tạo backup, xem audit, kiểm tra file nằm trong data/ và git ignore.
- Kiểm tra màn hình nhỏ, dark mode, logout và khóa bí mật không xuất hiện trong URL.
- Chạy Regression.ps1 trên repository thực tế và kiểm tra GitHub Actions Android.
