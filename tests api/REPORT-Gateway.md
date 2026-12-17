# Báo cáo tích hợp Gateway

- Nguồn: ZIP sandbox V3.0.1 đã tạo trước đó. Di chuyển module vào `tests api`, sửa đường dẫn CI, regression, docs và test import. Không chứa server.py cũ để tránh hạ cấp hoặc mất chức năng lịch sử.
- Installer bổ sung tùy chọn `--v3` tại entrypoint, không sửa logic cũ. Kiểm thử idempotence, giữ CLI cũ, dispatch CLI mới, từ chối layout không hỗ trợ, giữ CRLF và BOM.
- Kiểm thử trực tiếp trên gói tích hợp: 24/24 PASS (21 test Gateway/webhook + 3 test installer); JavaScript syntax PASS. Kiểm tra `--help` trên bản Checkout V1.4.1 có sẵn: output không đổi; `--v3 --help` hoạt động.
- Không thể tải source hiện tại từ raw.githubusercontent.com do DNS bị chặn trong môi trường thực thi. Chưa chạy hồi quy bản Checkout mới nhất, Worker hoặc Android APK tại đây; cần chạy Regression.ps1 trên repo của người dùng và CI trước khi phát hành. Không xác nhận tương thích toàn bộ cho tới khi các kiểm thử đó đạt.
- Không deploy, không gọi Cloudflare live, không chứa key.txt hay database. Gateway vẫn sandbox loopback, không xác nhận thanh toán live. iOS tự động và V3.1 nhà cung cấp thanh toán chính thức chưa triển khai.

## V3.0.2 — Windows SQLite hotfix

- Log Windows Python 3.14: 24 test, 6 lỗi trong tearDown vì SQLite receiver chưa đóng handle; HTTPError cũng chưa đóng rõ ràng.
- Sửa receiver: `closing()` ngoài context transaction để commit/rollback rồi đóng connection; server đợi handler kết thúc trước khi đóng. Sửa test đọc SQLite và HTTPError, đóng HTTP response của dispatcher.
- Thêm test giữ tham chiếu connection, kiểm tra đã đóng rồi xóa database, không dựa vào garbage collection.
- Thực chạy trên Linux Python 3.13.5: 25/25 PASS (9.246s), bật ResourceWarning, không có ResourceWarning trong output; Python/JS syntax PASS.
- Thêm CI Windows/Python 3.14, chưa chạy CI mới hoặc Windows thật. Chưa chạy hồi quy Worker/Checkout/Android cũ. Không thay đổi server.py cũ, APK, Worker, D1, key.txt hoặc dữ liệu. Sandbox vẫn cách ly, không xử lý thanh toán live.
