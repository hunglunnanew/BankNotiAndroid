# Hotfix V3.0.2

Giải nén vào thư mục gốc dự án đã cài V3.0.1 Checkout Integrated. Cho phép chép đè các file trùng tên. Không cần chạy lại install_gateway.py. Dừng Gateway và webhook sandbox trước khi cập nhật. Không xóa thư mục data.

Tại thư mục gốc, chạy PowerShell:

```powershell
$env:PYTHONPATH = (Resolve-Path 'tests api').Path
py -W default::ResourceWarning -m unittest discover -s 'tests api/tests' -v
Remove-Item Env:PYTHONPATH -ErrorAction SilentlyContinue
```

Kỳ vọng 25 test OK. Sau đó chạy bộ hồi quy:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File 'tests api/Regression.ps1'
```

Nếu thiếu Android SDK/Gradle, có thể dùng `-SkipAndroid` để kiểm tra các phần còn lại; không coi đó là kiểm thử Android đã đạt.

Phiên bản health mới: 3.0.2-sandbox. Không chứa bí mật, không sửa dữ liệu thật, không triển khai live. Xem REPORT-Gateway.md về phạm vi xác minh.
