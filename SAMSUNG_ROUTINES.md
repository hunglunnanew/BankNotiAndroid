# Bixby Routines – Samsung A12 Android 12

Trên Android 11/12, Samsung gọi tính năng là Bixby Routines; các bản mới gọi Modes and Routines. Khả năng cung cấp và hành động phụ thuộc model/firmware.

1. Tìm Bixby Routines trong Cài đặt. Nếu không có thì bỏ qua; không cần sideload APK hoặc chỉnh hệ thống.
2. Nếu hỗ trợ: tạo routine Khi đang sạc → Mở ứng dụng BankNotiAndroid (để xem trạng thái, nếu hành động này có trên máy). Không mở app ngân hàng hoặc nhập mã tự động.
3. Kiểm tra trạng thái nhận và đồng bộ trong giao diện. Không cấp quyền thông báo cho ứng dụng khác không cần thiết.
4. Nếu nền bị trì hoãn, kiểm tra cài đặt pin riêng của BankNotiAndroid. Không tắt toàn bộ tính năng bảo vệ hệ thống.

Routines không đọc thông báo, không tự gửi dữ liệu, không thay thế quyền Notification Access. Kotlin + WorkManager vận hành độc lập. Chưa xác minh A12 cụ thể có Routines.
