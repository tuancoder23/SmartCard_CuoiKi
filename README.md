# Smart Card quản lý mượn/trả thiết bị — Giai đoạn 1 và 2

Applet Java Card Classic, công cụ host `javax.smartcardio`, kiểm thử jCardSim và backend Spring Boot/MySQL. Các hướng dẫn Giai đoạn 1 bên dưới được giữ nguyên; hướng dẫn Backend Giai đoạn 2 ở cuối trang. Chưa triển khai JavaFX hoặc React.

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

PIN cố định chỉ xuất hiện trong fixture kiểm thử và ví dụ hướng dẫn. Công cụ phát hành thực tế phải dùng `CardClient.temporaryPin()`, bàn giao PIN qua kênh riêng và không ghi PIN/APDU chứa PIN vào log.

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
