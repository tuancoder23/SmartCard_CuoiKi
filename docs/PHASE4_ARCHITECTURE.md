# Giai đoạn 4 — Student Desktop

Ứng dụng JavaFX độc lập dành cho sinh viên, tích hợp Applet và Backend hiện có. Không dùng WebView, tài khoản mật khẩu sinh viên, kết nối MySQL trực tiếp hoặc Issuer Private Key.

## Thành phần và luồng dữ liệu

```mermaid
flowchart LR
  UI[FXML + CSS / MainController] --> C[StudentCoordinator]
  C --> S[SessionManager / generation]
  C --> API[BackendApi / Java HttpClient]
  API --> B[Spring Boot / ROLE_USER]
  B --> DB[(MySQL)]
  C --> CM[CardConnectionManager]
  CM --> W[student-card-owner / hàng đợi hữu hạn]
  W --> CC[CardProtocol + CardClient dùng chung]
  CC --> PCSC[PC/SC exclusive]
  PCSC --> CHIP[Applet / OwnerPIN / RSA]
```

`controller` chỉ cập nhật control trên FX thread. `service` chạy HTTP trên worker nghiệp vụ; `smartcard` chạy toàn bộ APDU và đóng kết nối trên một worker sở hữu duy nhất. `dto` ánh xạ contract Backend, `viewmodel` định dạng tiếng Việt, `session` giữ token/PII trong RAM, `auth` kiểm tra PIN ASCII và xóa byte buffer. Queue nghiệp vụ, APDU và logout tối đa 32 tác vụ; một cờ busy từ chối thao tác nghiệp vụ chồng nhau. Monitor và polling có một tác vụ định kỳ, không tạo task mới theo mỗi nhịp khi tác vụ trước còn chạy.

## Trạng thái

```mermaid
stateDiagram-v2
 [*] --> WAITING
 WAITING --> PIN_REQUIRED: chọn reader / SELECT / preflight Backend
 PIN_REQUIRED --> FIRST_CHANGE: OwnerPIN chấp nhận PIN mặc định
 FIRST_CHANGE --> PIN_REQUIRED: CHANGE_PIN / hủy xác thực
 PIN_REQUIRED --> AUTHENTICATED: VERIFY / RSA LOGIN / ROLE_USER / đọc chip
 AUTHENTICATED --> PIN_REQUIRED: đổi PIN thành công / revoke token cũ
 AUTHENTICATED --> WAITING: logout / rút thẻ / phiên hết hiệu lực
 FIRST_CHANGE --> WAITING: rút thẻ hoặc hủy
 PIN_REQUIRED --> WAITING: mất kết nối
```

`generation` tăng khi reset; mỗi callback phải khớp phiên trước khi cài dữ liệu. Card connection có generation riêng. Nếu token đăng nhập về sau logout, client không cài phiên và gửi thu hồi token vừa nhận. Mảng ảnh được xóa trước khi bỏ tham chiếu, các nhãn, ImageView, bảng và dialog bị xóa khi đổi generation.

## Backend bổ sung tối thiểu

`StudentReadModels` bổ sung 8 operations: workspace và các danh sách có tìm kiếm/phân trang/join. Chủ thể lấy từ USER session đã được `auth.live` kiểm tra; không cho query `studentId` thay đổi quyền sở hữu. Không đổi schema, workflow ghi, hợp đồng challenge hoặc cơ chế xác minh proof. Read model dùng transaction thông thường vì kiểm tra session cần khóa/refresh trên MySQL.

Metadata proof VERIFIED chỉ dùng để hiển thị trạng thái chờ Admin; quyền commit vật lý vẫn do các service Giai đoạn 2 kiểm tra owner, session, purpose, target, TTL và chữ ký. Không xuất signature hay token qua read model.

## Runtime và test

Java 21.0.9, JavaFX 21.0.13, Maven 3.9.11, Jackson 2.21.4, JUnit 5.12.2, TestFX 4.0.18, JavaFX Maven Plugin 0.0.8. Phiên bản JavaFX 21.x được đối chiếu metadata Maven Central; cách chạy theo [OpenJFX](https://openjfx.io/openjfx-docs/). JavaFX được chạy trên Windows thực tế trong TestFX và full-system test.

Production launcher luôn tạo `CardReaders.Pcsc`. Simulator, issuer test key, remote transport và UI automation bridge nằm trong `src/test`, không có cờ môi trường chuyển production sang simulator. Full-system test dùng một Simulator trong Backend test fixture, Agent và JavaFX nhận quyền truy cập độc quyền theo lượt.

JDK8, SDK Java Card 3.0.4, Applet, KDF, quản lý khóa và BuildCap giữ nguyên. Những giới hạn phần cứng nằm trong [báo cáo](PHASE4_TEST_REPORT.md).
## Cập nhật polling/render Giai đoạn 5

Read nền (`pollWorkspace`/`backgroundPage`) chạy trên cùng business worker hữu hạn, không publish busy cho toàn giao diện. Foreground vẫn dùng busy gate, được xếp sau read đang chạy; không rơi thao tác vì poll đang chiếm gate. Mỗi callback giữ generation/card identity và lỗi401 của phiên hiện tại vẫn xóa dữ liệu/khóa màn hình. Callback phiên cũ không vô hiệu hóa phiên mới.

Controller chỉ thay rows có dữ liệu khác, giữ ID đang chọn và bỏ response query cũ. Cập nhật category/reader giữ selection; spinner luôn managed, chỉ thay visibility. Polling/PCSC keepalive/removal/TTL vẫn hoạt động.65 Student tests và hai E2E trên schema_test đã PASS sau thay đổi.
