# Cài đặt và chạy ứng dụng sinh viên

## Điều kiện

Windows đã cài JDK21 và Maven; Backend đang chạy, MySQL8 được Backend cấu hình qua `.env` hiện có. Student App không đọc `.env` chứa mật khẩu MySQL, không cần issuer keystore và không cần Card Agent để đăng nhập.

Thẻ thật cần driver reader, dịch vụ Windows Smart Card và Applet đúng AID. Đóng CardTool/Agent đang giữ reader trước khi kết nối Student App.

## Terminal chạy thông thường

```powershell
Set-Location E:\SmartCard_CuoiKi
java -version
mvn -version
# Nếu hệ thống quản trị chưa chạy:
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1 -Build
# Student App chạy riêng, Backend mặc định 8080:
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartStudentApp.ps1 -Build
```

Backend ở địa chỉ khác:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartStudentApp.ps1 -BackendUrl 'https://backend.example.edu.vn/api/v1'
```

HTTP chỉ được phép với loopback `127.0.0.1`/`localhost`; máy chủ từ xa phải dùng HTTPS có chứng thư hợp lệ. Không tắt TLS verification. Các biến không chứa secret: `SMARTCARD_API_URL`, `SMARTCARD_HTTP_TIMEOUT_SECONDS` (mặc định 15), `SMARTCARD_MONITOR_MILLIS` (250), `SMARTCARD_POLL_SECONDS` (10). Timeout HTTP 1–60 giây, monitor tối thiểu 100ms, polling tối thiểu 2 giây.

## Test desktop và đóng gói

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\TestStudentApp.ps1
# Sau khi đã tải dependency, có thể thêm -Offline.
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\BuildStudentApp.ps1 -Package
```

TestFX mở cửa sổ JavaFX thật; cần phiên desktop Windows tương tác. Không cần thẻ vật lý hoặc Backend cho các test của module desktop. JAR tại `student-desktop/target/student-desktop-0.4.0-SNAPSHOT.jar`, dependency tại `target/lib`. Phải giữ `lib` cùng JAR khi sao chép. Chạy bằng `java -jar ...` hoặc script.

`-Package` tạo `target/package-<timestamp>/SmartCardStudent/SmartCardStudent.exe` cùng runtime JDK; chuyển cả thư mục `SmartCardStudent`, không chỉ tệp EXE. Đây là app-image, không phải bộ cài MSI. Runtime có `java.smartcardio`; thiếu module này khiến launcher không khởi động. `.tools/student-build.json` ghi đường dẫn và SHA256 bản build mới nhất. Không cần quyền Admin để tạo app-image.

## Full-system E2E: 4 terminal test riêng

Lần chạy phải bắt đầu bằng fixture mới, chưa ghép Agent, chưa phát hành thẻ. Fixture chỉ dùng MySQL8 `127.0.0.1:8081` với schema kết thúc `_test`; không dùng database chính. Cần `DB_USERNAME`, `DB_PASSWORD` trong `.env` hiện có. Không in các giá trị này ra màn hình. Backend production 8080 có thể giữ nguyên; fixture dùng 18080.

Nếu Website cũ đang chiếm cổng 3000, dừng đúng terminal Website đó hoặc dùng `StopAdminSystem.ps1` nếu do script hệ thống tạo. Không tự kill tiến trình không rõ nguồn gốc.

Terminal 1:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartStudentFixture.ps1 -Build
# Chờ: PHASE4 FIXTURE READY
```

Terminal 2:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartAdminWeb.ps1 -BackendUrl 'http://127.0.0.1:18080'
```

Terminal 3:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartStudentUiFixture.ps1 -Build
# Chờ cửa sổ JavaFX và PHASE4 JAVA FX UI READY
```

Terminal 4:

```powershell
Set-Location E:\SmartCard_CuoiKi
# Chỉ lần đầu / máy mới:
Push-Location .\admin-web
npm ci
npx playwright install chromium
Pop-Location
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\TestFullSystem.ps1
```

Kỳ vọng: `1 passed`; báo cáo `admin-web/reports/phase4-e2e.json`, screenshot `docs/screenshots/phase4-*.png`. Test điều khiển control của JavaFX và trình duyệt thật, không gọi service sinh viên thay UI. PIN test là dữ liệu tổng hợp, không dùng trên thẻ người thật. Không chia sẻ `.tools/phase4-fixture.json`: chứa credential/capability ngẫu nhiên dành riêng cho test và đã bị Git ignore.

Sau test: đóng JavaFX test, Ctrl+C ở terminal fixture và Website test. Lần E2E kế tiếp phải khởi động lại fixture/JavaFX để có một thẻ logic mới. Không cộng nhiều lần chạy một test vào tổng PASS.

## Hồi quy

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test.ps1 -Offline
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\TestBackend.ps1 -Offline
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\TestCardAgent.ps1 -Offline
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\TestAdminWeb.ps1
```

Browser E2E Giai đoạn 3 vẫn dùng `StartBrowserFixture.ps1 -Build`, Website test trỏ 18080 và `TestAdminWeb.ps1 -E2E`; chạy riêng sau khi dừng fixture Giai đoạn 4 vì cùng dùng cổng 18080. Không chạy hai fixture này đồng thời.
