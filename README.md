# Smart Card quản lý mượn/trả thiết bị — Giai đoạn 1–5

Applet Java Card Classic, công cụ host `javax.smartcardio`, backend Spring Boot/MySQL, React Admin, Java Card Agent và Student Desktop JavaFX. Hướng dẫn Giai đoạn 1–2 bên dưới được giữ lại; Giai đoạn 3 xem [hướng dẫn Admin](docs/ADMIN_WEB_USER_GUIDE.md), [Card Agent](docs/CARD_AGENT_SETUP_GUIDE.md), [kiến trúc](docs/PHASE3_ARCHITECTURE.md) và [kết quả kiểm thử](docs/PHASE3_TEST_REPORT.md). Giai đoạn 4 xem [cài đặt/chạy/test JavaFX](docs/STUDENT_APP_SETUP_GUIDE.md), [hướng dẫn sinh viên](docs/STUDENT_APP_USER_GUIDE.md), [kiến trúc](docs/PHASE4_ARCHITECTURE.md) và [báo cáo](docs/PHASE4_TEST_REPORT.md).

**Chính sách PIN mới có ưu tiên cao nhất:** mọi thẻ phát hành/cấp lại dùng PIN mặc định `123456`, bắt buộc đổi PIN trong Applet trước đọc dữ liệu/ký nghiệp vụ. PIN mới đúng sáu chữ số ASCII, khác PIN hiện tại và khác mặc định; phải xác thực lại sau đổi. Không reset PIN, không tự thay đổi thẻ đã phát hành. [Chi tiết và rủi ro PIN công khai](docs/PIN_POLICY_UPDATE.md); hướng dẫn PIN tạm ngẫu nhiên ở tài liệu cũ đã được thay thế bởi chính sách này. Cơ chế mật mã, Card Secret riêng và atomic key rewrapping được giữ nguyên.

## Giai đoạn 5 — Tích hợp và sửa lỗi

Đã [sửa INSTALL6985 trên JAVACOS thực tế](docs/JAVACOS_INSTALL_DEBUG_REPORT.md): SCP02/C-MAC, INSTALL9000, registry có instance, SELECT9000, GET_CARD_STATUS000000009000. `scripts/InstallJavacosApplet.ps1 -Mode Plan` chỉ kiểm tra offline; Inspect chỉ đọc; InstallPublic provision public point hiện có bằng GP authenticated, còn Install kiểm tra thêm private keystore tại prompt kín. Không cài lại instance đã tồn tại; không reset/xóa/tải lại package để thử. Issuer-private-key verification/phát hành và JavaFX E2E native còn cần chạy tiếp.

Giai đoạn 5: [khởi động toàn hệ thống](docs/FULL_SYSTEM_STARTUP_GUIDE.md), [test thủ công từng bước](docs/FULL_SYSTEM_E2E_GUIDE.md), [JAVACOS/INSTALL issuer](docs/JAVACOS_INSTALLATION_GUIDE.md), [báo cáo lỗi](docs/PHASE5_BUG_REPORT.md) và [kết quả thực tế](docs/PHASE5_TEST_REPORT.md). Chạy `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestPhase5.ps1` sau regression để kiểm thử Browser/JavaFX trên schema_test. JAVACOS vẫn cần profile test riêng; không coi jCardSim PASS là nghiệm thu native. Dùng `CheckEnvironment.ps1` và `CheckCardReader.ps1` để chẩn đoán mà không ghi dữ liệu chip.

## Chạy Giai đoạn 4 — Student JavaFX

```powershell
Set-Location E:\SmartCard_CuoiKi
# Backend đang chạy trên 8080; Student App không cần Agent hoặc issuer keystore:
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartStudentApp.ps1 -Build
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\TestStudentApp.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\BuildStudentApp.ps1 -Package
```

JDK21 + JavaFX21.0.13; token chỉ trong RAM, hồ sơ và ảnh đọc từ chip. Full-system test Admin Website + JavaFX thật + Backend/MySQL + Agent + cùng Applet giả lập có hướng dẫn bốn terminal trong [setup](docs/STUDENT_APP_SETUP_GUIDE.md). Chạy simulator không thay thế nghiệm thu thẻ/reader vật lý, JAVACOS, KDF latency, power-cut hoặc secure messaging; chưa tuyên bố production-ready.

## Chạy Giai đoạn 3

```powershell
Set-Location E:\SmartCard_CuoiKi
# Cần cấu hình DB_USERNAME/DB_PASSWORD theo hướng dẫn Backend, MySQL8 port8081.
powershell -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1 -Build
# Website http://127.0.0.1:3000. Agent chạy riêng terminal để nhập kín keystore/PIN:
powershell -ExecutionPolicy Bypass -File .\scripts\StartCardAgent.ps1 -Build -IssuerKeystore 'C:\duong-dan-rieng\issuer.p12' -IssuerAlias 'alias-hien-co'
# Kiểm thử:
powershell -ExecutionPolicy Bypass -File .\scripts\TestAdminWeb.ps1
powershell -ExecutionPolicy Bypass -File .\scripts\TestCardAgent.ps1
# Dừng đúng Backend/Website do StartAdminSystem tạo:
powershell -ExecutionPolicy Bypass -File .\scripts\StopAdminSystem.ps1
```

Issuer keystore/alias trong ví dụ là placeholder, phải thay bằng issuer đã provision trên Applet. Không có tài khoản hoặc mật khẩu Admin mặc định; dùng bootstrap Giai đoạn2 khi chưa có Admin. Agent dùng pairing token riêng, không mở HTTP port8765 và không nhận Admin password/token. Browser E2E test thật chạy trên schema `_test`, hướng dẫn riêng trong tài liệu Admin; không đánh dấu phần cứng PASS khi chỉ chạy jCardSim.

## Chạy kiểm thử

Máy hiện tại có JDK 21 và Maven. Tại thư mục dự án:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test.ps1
# Sau lần tải dependency đầu tiên:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test.ps1 -Offline
```

Dependency được giữ trong `.tools/m2`; báo cáo JUnit tại `target/surefire-reports`. jCardSim dùng `com.klinec:jcardsim:3.0.5.11`; Maven bật `com.licel.jcardsim.randomdata.secure=1`. Không dùng RNG mặc định xác định của simulator để phát hành thẻ.

## Build CAP cho Java Card 3.0.4

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/BuildCap.ps1
```

Script biên dịch bằng JDK 8 và `api_classic.jar` 3.0.4 đã tìm thấy trong bộ JAVACOS; converter Oracle nhắm `-target 3.0.4`, bật verification mặc định, không bật hỗ trợ `int`. Máy khác truyền `-SdkHome`, `-ToolsHome`, `-Jdk8Home`, hoặc đặt `JC304_HOME`, `JC_TOOLS_HOME`, `JDK8_HOME`.

CAP: `target/cap/vn/edu/smartcard/javacard/smartcard.cap`. Log converter: `target/cap-build.log`. Build trên API thật và chạy kiểm thử trên jCardSim là hai bằng chứng riêng; không thay thế thử nghiệm thẻ vật lý.

## Cấu trúc

| Thư mục | Nội dung |
|---|---|
| `smartcard-applet/src/main/java/vn/edu/smartcard` | Source duy nhất đưa vào CAP |
| `host-tests/src/main/java/vn/edu/smartcard/host` | Client APDU dùng chung cho PC/SC và simulator |
| `host-tests/src/test/java/vn/edu/smartcard` | Kiểm thử APDU, test vector, fault injection chỉ trong JVM |
| `scripts` | Build, test và tổng hợp báo cáo |
| `docs` | Kiến trúc, APDU, quản lý khóa và hướng dẫn JCIDE |

Package AID: `F0455155495001`; Applet AID: `F045515549500101`. Đây là AID thử nghiệm mới vì thư mục ban đầu không có Applet/AID/INS/source.

## Tài liệu

- [Kiến trúc và sơ đồ](docs/PHASE1_ARCHITECTURE.md).
- [Hợp đồng APDU và TLV](docs/APDU_SPECIFICATION.md).
- [Quản lý khóa](docs/KEY_MANAGEMENT.md).
- [Thiết kế bảo mật và giới hạn](docs/SECURITY_DESIGN.md).
- [Build, cài đặt và thử trên JCIDE](docs/JCIDE_TEST_GUIDE.md).
- [Kết quả và phần chưa xác minh](docs/PHASE1_TEST_REPORT.md).
- [Interface cho giai đoạn sau](docs/PHASE2_INTERFACES.md).

Phát hành/cấp lại dùng `CardClient.defaultPin()` theo chính sách PIN123456 ở đầu tài liệu; helper `temporaryPin()` chỉ còn dành cho tương thích/kiểm thử. Sinh viên bắt buộc đổi PIN lần đầu; không ghi PIN/APDU chứa PIN vào log. PIN mặc định công khai có rủi ro trước kích hoạt, không tương đương PIN tạm ngẫu nhiên.

## Backend Giai đoạn 2

Backend độc lập tại `backend/`, Java21/Spring Boot3.5.16, Flyway và MySQL8. Trên máy hiện tại MySQL8 chạy **8081**; cổng3306 thuộc MySQL9.5. Copy `.env.example` thành `.env`, cấu hình DB credentials cục bộ; không commit `.env`.

```powershell
# Build và kiểm thử trên schema MySQL test riêng:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestBackend.ps1
# Chạy và hỏi thông tin Admin ban đầu tại terminal nếu chưa cấu hình:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/StartBackend.ps1 -BootstrapAdmin
```

Không có password Admin mặc định. Chỉ bootstrap khi admin_users còn trống; password được hash bằng BCrypt. Swagger sau khi chạy: `http://127.0.0.1:8080/swagger-ui/index.html`. Dừng bằng Ctrl+C. Root POM và BuildCap vẫn chỉ dành cho Giai đoạn1; không chạy backend bằng root `mvn spring-boot:run`.

- [Setup MySQL/Workbench và biến môi trường](docs/DATABASE_SETUP_GUIDE.md).
- [Kiến trúc backend](docs/PHASE2_ARCHITECTURE.md), [schema](docs/DATABASE_DESIGN.md), [ERD](docs/DATABASE_ERD.md).
- [API](docs/REST_API_SPECIFICATION.md), [OpenAPI JSON](docs/OPENAPI_PHASE2.json).
- [Authentication](docs/AUTHENTICATION_FLOW.md), [issuance](docs/CARD_ISSUANCE_FLOW.md), [transaction proof](docs/TRANSACTION_AUTHORIZATION.md), [mượn/trả](docs/BORROW_RETURN_FLOW.md).
- [Bảo mật và giới hạn](docs/PHASE2_SECURITY_DESIGN.md), [báo cáo kiểm thử](docs/PHASE2_TEST_REPORT.md), [interface Giai đoạn3](docs/PHASE3_INTERFACES.md).

Các kiểm thử backend dùng **MySQL thật và chữ ký Applet jCardSim thật**; jCardSim chỉ có ở test classpath. Các mục JAVACOS/thẻ vật lý chưa nghiệm thu của Giai đoạn1 vẫn được ghi riêng, không coi backend PASS là nghiệm thu chip.

## Trusted Card Agent

Quy trình mượn/trả mới: [Admin xác nhận kiểm tra thực tế](docs/ADMIN_PHYSICAL_CONFIRMATION.md) — sinh viên ký khi gửi yêu cầu; Admin bàn giao/nhận trả bằng tài khoản, ghi chú và checkbox.

Các lệnh bật/tắt dự án theo từng bước: [StratProject.md](StratProject.md).

Đăng ký thiết bị một lần bằng `scripts/RegisterTrustedAgent.ps1`, sau đó chạy toàn hệ thống bằng `powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1 -AutoStartAgent`. Windows DPAPI CurrentUser bảo vệ khóa thiết bị và mật khẩu Issuer nếu người dùng chủ động đồng ý ghi nhớ; không thay đổi Applet hoặc tự ghi thẻ.

Xem [hướng dẫn vận hành](docs/TRUSTED_CARD_AGENT_USER_GUIDE.md), [thiết kế và API](docs/TRUSTED_CARD_AGENT_DESIGN.md), [báo cáo kiểm thử](docs/TRUSTED_CARD_AGENT_TEST_REPORT.md).
