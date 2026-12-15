# BankNotiAndroid · Lunna Edition

**Android 12 / Samsung Galaxy A12 · Kotlin · Cloudflare Workers & D1 · Bixby Routines (tùy chọn)**

Ứng dụng nhật ký giao dịch cá nhân dựa trên thông báo Android, lấy cảm hứng từ [ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api). Có thể dùng cục bộ không cần Cloudflare. Backend và dữ liệu tách riêng dự án iOS. Không phải API chính thức của ngân hàng, không chứng minh thanh toán đã hoàn tất.

[![Deploy to Cloudflare](https://deploy.workers.cloudflare.com/button)](https://deploy.workers.cloudflare.com/?url=https://github.com/YOUR_GITHUB_OWNER/BankNotiAndroid)

> **Thiết lập nút trên:** sau khi tải mã nguồn lên GitHub, bấm biểu tượng bút chì ở README.md, thay `YOUR_GITHUB_OWNER/BankNotiAndroid` trong URL nút bằng `chủ-repo/tên-repo` thực tế. Commit thay đổi. Nút yêu cầu repository public và có thể tạo một repo mới trong tài khoản Cloudflare/GitHub khi triển khai. Nếu muốn repo private hoặc không muốn tạo repo mới, dùng cách nhập repo trực tiếp bên dưới.

## 1. Tải mã nguồn lên GitHub

1. Giải nén ZIP vào một thư mục. `README.md`, `app/`, `.github/`, `package.json` và `wrangler.jsonc` phải ở cùng cấp thư mục gốc.
2. Mở [GitHub New Repository](https://github.com/new), tạo repo `BankNotiAndroid` (private nếu chỉ dùng cá nhân; public nếu muốn dùng nút Deploy to Cloudflare). Không tạo README/gitignore mặc định nếu định push bằng Git.
3. Đưa tất cả mã nguồn, gồm cả thư mục ẩn `.github`, lên repo. Cách đáng tin cậy trên Windows: mở PowerShell tại thư mục vừa giải nén rồi chạy (thay URL bằng URL repo mới của bạn):

```powershell
git init
git add .
git commit -m "Initial BankNotiAndroid"
git branch -M main
git remote add origin https://github.com/YOUR_GITHUB_OWNER/BankNotiAndroid.git
git push -u origin main
```

Nếu dùng nút Add file → Upload files của GitHub, kiểm tra `.github/workflows/` và `.gitignore` có thực sự được tải lên. Nếu thiếu workflow, dùng Git CLI như trên. Không upload dữ liệu giao dịch, khóa API, mật khẩu, file `.dev.vars` hay APK chứa cấu hình cá nhân.

## 2. Build và tải APK ngay trên GitHub

1. Mở tab [Actions](../../actions) của repo. Nếu GitHub yêu cầu bật Actions, bật cho repo này.
2. Chọn workflow **Build APK** → **Run workflow** → branch `main` → **Run workflow**.
3. Sau khi workflow hoàn tất thành công, mở lượt chạy đó, tìm **Artifacts** và tải `BankNotiAndroid-debug`.
4. Giải nén artifact để lấy `app-debug.apk`. Cài trên thiết bị của bạn sau khi kiểm tra mã nguồn và kết quả build. Không cần root. APK debug không phải bản production ký chính thức; các lần build trên runner mới có thể có chữ ký debug khác nhau.

Nếu build lỗi, mở bước Gradle trong log và xem thông báo lỗi. Không có APK được build sẵn trong ZIP.

## 3. Triển khai Cloudflare (tùy chọn)

### Cách A: Deploy to Cloudflare

1. Sửa URL nút Deploy ở đầu README cho đúng repo public của bạn.
2. Bấm nút, đăng nhập Cloudflare và chọn kết nối GitHub. Chọn tên Worker và D1 mới, tránh dùng database iOS hiện tại.
3. Khi được hỏi secret, tạo hai chuỗi ngẫu nhiên riêng, ít nhất 32 ký tự, lưu trong trình quản lý mật khẩu. `BANK_API_KEY` dùng ghi, `BANK_READ_KEY` dùng đọc/xóa và không nhập vào Android. Không sử dụng giá trị ví dụ làm khóa thật.
4. Giữ root directory ở thư mục gốc và deploy command `npm run deploy`. Cloudflare cấp D1 binding `DB` khi thiết lập; deploy script chạy migration trên binding này trước khi deploy.
5. Sau deploy, mở Worker → Settings → Variables and Secrets để xác nhận cả hai secret đã có (nếu chưa, thêm dưới dạng Secret). Kiểm tra binding `DB` và bảng `transactions` trong D1. Sao chép URL `https://...workers.dev`.

### Cách B: Kết nối repository trực tiếp trên Cloudflare

Mở [Cloudflare Dashboard](https://dash.cloudflare.com/) → Workers & Pages → Create → Import a repository (tên mục có thể thay đổi). Chọn repo của bạn, root `/`, deploy command `npm run deploy`. Tạo D1 mới, xác nhận binding `DB` và UUID trong cấu hình repo. Nếu quy trình import chưa tự cấp D1 trước migration, dùng cách CLI bên dưới để khởi tạo trước. Thêm hai secret như cách A.

### Cách C: CLI dự phòng

Cần Node.js 22 và Git. Tại thư mục gốc repo:

```powershell
npm install
npx wrangler login
npx wrangler d1 create banknoti-lunna
```

Thêm `database_id` do Cloudflare trả về vào mục `d1_databases` trong `wrangler.jsonc` (giữ binding `DB`). Sau đó:

```powershell
npm run db:migrations:apply
npx wrangler deploy
npx wrangler secret put BANK_API_KEY
npx wrangler secret put BANK_READ_KEY
```

Kiểm tra cấu hình secret trong Dashboard; không gửi khóa lên GitHub. Worker từ chối yêu cầu nếu hai khóa thiếu hoặc giống nhau. Không sử dụng D1 chung với bản iOS.

## 4. Thiết lập trên Samsung A12

1. Mở app, chọn từng ngân hàng/ví điện tử của mình đã cài.
2. Đọc giải thích quyền, cấp Notification Access và nhấn Tiếp tục nhận.
3. Mở lịch sử để kiểm tra bản ghi cục bộ.
4. Nếu muốn đồng bộ: nhập URL Worker `https://...workers.dev` (không có path, query hay dấu `/` cuối), nhập khóa ghi `BANK_API_KEY`, lưu và chủ động bật đồng bộ. Không nhập khóa đọc/xóa.
5. Nếu firmware có Bixby Routines, xem [hướng dẫn Routines](SAMSUNG_ROUTINES.md). Nếu không có, app vẫn chạy độc lập.

## 5. Phạm vi và quyền riêng tư

- Hỗ trợ chọn mọi app ngân hàng/ví có biểu tượng mở. Parser nhận mẫu VND phổ biến; không bảo đảm tất cả ngân hàng. Chỉ xử lý nguồn được chọn, không thu thập toàn bộ thông báo.
- Mặc định tạm dừng nhận, tắt đồng bộ. Bỏ qua mẫu không nhận diện, OTP, xác thực, quảng cáo và thông báo giao dịch thất bại theo quy tắc. Không đọc SMS hoặc mật khẩu. Không lưu/gửi nội dung thông báo thô.
- Chỉ gửi số tiền, chiều IN/OUT, thời điểm nhận và mã định danh; không gửi tên ngân hàng, nội dung chuyển khoản, số tài khoản, số dư. Payload cục bộ và khóa ghi mã hóa bằng Android Keystore; metadata hàng đợi không mã hóa.
- Có thể tắt đồng bộ, tạm dừng, thu hồi quyền hoặc xóa dữ liệu cục bộ. Yêu cầu đã gửi có thể vẫn hoàn tất; xóa cục bộ không xóa D1. Chỉ dùng với thiết bị và tài khoản của mình.
- Đối chiếu với sao kê chính thức. Không dùng thông báo để tự động xác nhận thanh toán hoặc giao hàng. Có thể bỏ sót/trùng thông báo do định dạng, giới hạn hệ thống hoặc thay đổi nguồn.

## 6. Build và kiểm thử trên máy tính

Android Studio, JDK 17, SDK 35, Gradle 8.9. Nếu không dùng GitHub Actions, chạy `gradle wrapper --gradle-version 8.9` rồi `gradlew.bat :app:testDebugUnitTest :app:assembleDebug` hoặc script `Build-Android.ps1`.

Backend: `npm test` (Node 22.13+; dùng SQLite bộ nhớ giả lập D1, không cần secret thật). Xem [đặc tả API](docs/API.md) và [báo cáo kiểm thử](REPORT.md).

## 7. Nguồn và giấy phép

Kiến trúc tham khảo [khoa95hg/ios-bank-noti-api](https://github.com/khoa95hg/ios-bank-noti-api), MIT, Nguyễn Duy Khoa. Giữ [thông báo giấy phép gốc](LICENSE-original-MIT.txt). Đây là bản client Android và Worker riêng, không ghi đè repo iOS.

Tài liệu: [Cloudflare Deploy buttons](https://developers.cloudflare.com/workers/platform/deploy-buttons/), [Android NotificationListenerService](https://developer.android.com/reference/android/service/notification/NotificationListenerService).
