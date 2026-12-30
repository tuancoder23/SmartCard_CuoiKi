# Khởi động toàn hệ thống

## Kiểm tra ban đầu — Terminal 1

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/CheckEnvironment.ps1
```

Cần JDK21/Maven/Node và MySQL80 trên 8081. Build CAP còn cần JDK8/Java Card SDK theo `BuildCap.ps1`. Không dùng MySQL9.5 port3306. DB credentials đọc từ `.env` cục bộ, không dán lên terminal có ghi transcript. Không chạy bootstrap/reset Admin development.

## Regression và E2E tự động — schema test

Từ Terminal 1 chạy lần lượt, đợi mỗi lệnh kết thúc thành công:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test.ps1 -Offline
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestBackend.ps1 -Offline
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestCardAgent.ps1 -Offline
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestAdminWeb.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestStudentApp.ps1 -Offline
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestPhase5.ps1
```

`TestPhase5` dùng port18080/18766/18768/18769/3000, tài khoản synthetic, schema `smartcard_equipment_management_test`; khởi chạy browser, JavaFX thật và Applet jCardSim dùng chung rồi dừng đúng process nó tạo. Không chạy song song với test Backend hoặc fixture cũ. Script từ chối port đang chiếm, không kill process ngoài dự án. Cần dependency/classpath đã tạo khi setup Giai đoạn4; nếu thiếu xem `STUDENT_APP_SETUP_GUIDE.md`. Đây không phải kiểm thử JAVACOS.

Nếu Website dev3000 đang chạy, dùng bản Admin đã build ở cổng test riêng:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestPhase5.ps1 -WebPort 13000 -Preview
```

Preview không biên dịch lại dependencies hoặc bỏ command lock của dev server. Test vẫn trỏ Backend18080/schema_test, Website người dùng3000/Backend8080 giữ nguyên. Hai cấu hình Playwright chỉ nhận URL test loopback.

## Chạy thủ công với JAVACOS test

Trước hết hoàn thành [cài đặt/profile riêng](JAVACOS_INSTALLATION_GUIDE.md). Không Run/reset simulator cũ vì chỉ có một card được phát hành trước đó. Cần Admin riêng trên schema `_test`; không chuyển tài khoản/mật khẩu hoặc reset Admin development để dùng cho test. Nếu chưa có tài khoản test có quyền, dừng tại bước đăng nhập và chuẩn bị tài khoản qua quy trình quản trị được phép.

Terminal 1 — Backend test; để cửa sổ chạy:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/StartIntegrationBackend.ps1
```

Kỳ vọng HTTP18080, MySQL8 8081/schema_test. Kiểm tra terminal không có lỗi DB/Flyway. Script không tự tạo/reset Admin.

Terminal 2 — Website trỏ cùng Backend test:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/StartAdminWeb.ps1 -BackendUrl http://127.0.0.1:18080
```

Mở `http://127.0.0.1:3000`, đăng nhập Admin test. Nếu lỗi, Developer Tools → Network kiểm tra `/api/v1/auth/me` và `/admin/card-agents`, không xuất HAR chứa Authorization/capability.

Terminal 3 — Card Agent thật, sau khi có mã pairing trong Website:

```powershell
Set-Location E:\SmartCard_CuoiKi
$issuerAlias = Read-Host 'Alias issuer da kiem tra bang keytool'
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/StartCardAgent.ps1 -Build -IssuerKeystore .tools/local-issuer/issuer.p12 -IssuerAlias $issuerAlias -BackendUrl http://127.0.0.1:18080
```

Nhập kín mật khẩu keystore, sau đó mã pairing. Giữ terminal hoạt động; không gửi mật khẩu Admin/PIN cho Backend. Website phải có Agent connected rồi reader/card present. Nếu token hết hạn, tạo pairing mới và khởi động Agent lại; không tắt kiểm tra connected.

Terminal 4 — Student JavaFX; chỉ bấm kết nối sau khi Agent đã phát hành xong và nhả reader:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/StartStudentApp.ps1 -Build -Offline -BackendUrl http://127.0.0.1:18080/api/v1
```

Không cần issuer private key trong JavaFX. Nếu reader busy, đóng Debug Shell và đăng xuất ứng dụng đang giữ card; không reset simulator.

## Dừng

Đăng xuất và đóng JavaFX; đợi Agent hết job, Ctrl+C Terminal3; Ctrl+C Terminal2 và Terminal1. Giữ nguyên MySQL và dữ liệu simulator. Chỉ dừng runtime test sau khi đã ghi nhận kết quả, không bấm reset/xóa package.

Đối với môi trường development có sẵn (thao tác thủ công do người dùng quyết định), lệnh cũ `StartAdminSystem.ps1`/`StopAdminSystem.ps1` vẫn dùng Backend8080 + Website3000 và giữ tài khoản hiện có. Không dùng các fixture hoặc test ghi dữ liệu vào schema development.
