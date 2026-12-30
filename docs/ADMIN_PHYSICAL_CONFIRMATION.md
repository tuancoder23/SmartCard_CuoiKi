# Mượn/trả: Admin xác nhận kiểm tra thực tế

Ngày kiểm chứng: 30/12/2026. Bản thay đổi đã được kiểm thử trên database `_test` và Applet jCardSim riêng. Backend đang phục vụ người dùng cần khởi động lại để áp dụng; không tự thay đổi simulator hoặc dữ liệu thẻ hiện có.

## Nghiệp vụ trước và sau

| Bước | Trước | Sau |
|---|---|---|
| Sinh viên gửi yêu cầu mượn | PIN + RSA Challenge–Response | Giữ nguyên |
| Admin phê duyệt | Tài khoản Admin, kiểm tra điều kiện và giữ chỗ | Giữ nguyên |
| Admin bàn giao | Cần thêm proof BORROW_HANDOVER của sinh viên | Admin kiểm tra thực tế, ghi chú và tích checkbox |
| Sinh viên gửi yêu cầu trả | PIN + RSA Challenge–Response | Giữ nguyên |
| Admin nhận lại | Cần thêm proof RETURN_CONFIRMATION của sinh viên | Admin kiểm tra thực tế, ghi tình trạng/ghi chú và tích checkbox |

```mermaid
sequenceDiagram
    participant Student as Sinh viên / JavaFX
    participant Card as Smart Card
    participant Backend
    participant Admin as Admin Website
    Student->>Card: VERIFY PIN + ký BORROW_REQUEST
    Student->>Backend: Gửi yêu cầu mượn có chữ ký
    Admin->>Backend: Phê duyệt và giữ chỗ
    Admin->>Backend: Bàn giao: physicallyChecked=true, note
    Backend->>Backend: Kiểm tra quyền/trạng thái/giữ chỗ, tạo phiếu, Audit
    Student->>Card: VERIFY PIN + ký RETURN_REQUEST
    Student->>Backend: Gửi yêu cầu trả có chữ ký
    Admin->>Backend: Nhận lại: physicallyChecked=true, condition, note
    Backend->>Backend: Kiểm tra trạng thái, cập nhật lịch sử/thiết bị/phí/Audit
```

Hai hành động Admin không dùng lại chữ ký yêu cầu ban đầu và không sinh challenge mới. Sinh viên theo dõi trạng thái sau khi gửi yêu cầu; JavaFX giữ chức năng hủy yêu cầu hiện có, đăng nhập, đổi PIN và ký khi gửi yêu cầu.

## API và DTO

### Bàn giao

`POST /api/v1/admin/borrow-requests/{id}/handover`

DTO mới: `BorrowService.Confirmation` / TypeScript `HandoverConfirmation`.

Website đọc một lần API chi tiết yêu cầu hiện có khi mở dialog để kiểm tra eligibility/giữ chỗ/thẻ/thiết bị trước khi bật nút xác nhận; không polling proof. Backend kiểm tra lại trạng thái dưới khóa tại thời điểm commit, vì snapshot trên giao diện có thể thay đổi sau khi tải.

```json
{
  "physicallyChecked": true,
  "note": "Đã kiểm tra danh tính, số serial và thiết bị hoạt động tốt"
}
```

Backend xác thực Admin còn hiệu lực, liên kết sinh viên/thẻ, thẻ ACTIVE chưa hết hạn, yêu cầu APPROVED, giữ chỗ chưa hết hạn, thiết bị RESERVED và các điều kiện mượn hiện có. Sau thành công: yêu cầu FULFILLED, thiết bị BORROWED, một BorrowRecord được tạo. Lần xác nhận tiếp theo bị từ chối, không tạo thêm bản ghi hoặc Audit thành công.

### Nhận lại

`POST /api/v1/admin/return-requests/{id}/confirm`

DTO: `ReturnService.Confirmation` / TypeScript `ReturnConfirmation`.

```json
{
  "physicallyChecked": true,
  "condition": "DAMAGED",
  "repairFee": 150000,
  "note": "Đã nhận lại thiết bị, kiểm tra màn hình bị hỏng",
  "exceptionReason": null
}
```

`condition`: GOOD / DAMAGED / LOST. DAMAGED phải có repairFee hợp lệ. Ghi chú bắt buộc, tối đa 1000 ký tự. Thiếu checkbox, checkbox false hoặc ghi chú rỗng đều bị từ chối ở MVC và được kiểm tra lại tại Service.

Backend khóa BorrowRecord và ReturnRequest, kiểm tra yêu cầu PENDING/chưa trả, liên kết yêu cầu mượn–sinh viên–thẻ–thiết bị, thiết bị BORROWED rồi cập nhật trong cùng transaction. GOOD → AVAILABLE, DAMAGED → MAINTENANCE, LOST → LOST. Thời điểm nhận, quá hạn, giá trị thay thế, phí sửa chữa, hệ số mất và quy tắc vi phạm giữ nguyên. Thẻ/sinh viên không còn khả dụng sau khi đã gửi yêu cầu trả không cản Admin tiếp nhận thiết bị.

Endpoint trả ngoại lệ `/admin/borrow-records/{id}/exceptional-return` được giữ cho tình huống hiện có, vẫn yêu cầu lý do xác minh và thẻ/quyền sinh viên không khả dụng; nay cũng yêu cầu checkbox và ghi chú. Không mở rộng quyền nhận trả ngoại lệ.

### Các API liên quan

- `POST /user/transactions/challenge` chỉ tạo BORROW_REQUEST và RETURN_REQUEST; hai purpose Admin cũ bị từ chối 400.
- `POST /user/transactions/{id}/authorize` đã ngừng phục vụ luồng cũ: phiên User hợp lệ nhận 410 `ADMIN_CONFIRMATION_REQUIRED`.
- `POST /user/borrow-requests` và `POST /user/return-requests` tiếp tục yêu cầu challengeId + signature hợp lệ, gắn đúng sinh viên/card/session/purpose/context.
- `challengeId` / `evidenceId` không nằm trong DTO xác nhận Admin. Client cũ phải cập nhật đồng bộ; Backend không chấp nhận các field cũ để giả lập xác nhận mới.
- Endpoint metadata proof cũ và các liên kết lịch sử được giữ để tương thích/tra cứu dữ liệu đã có, không còn polling hoặc dùng cho xác nhận mới.
- OpenAPI xuất độc lập từ Backend test: [OPENAPI_ADMIN_CONFIRMATION.json](OPENAPI_ADMIN_CONFIRMATION.json).

## Audit và migration

Flyway mới `V6__admin_physical_confirmations.sql`:

- Cho phép `borrow_records.handover_authorization_id` NULL đối với giao dịch Admin mới. Giữ nguyên FK và mọi giá trị proof đã có.
- Thêm các cột nullable vào AuditLog: studentId, equipmentId, businessRequestId, beforeState, afterState, note.
- Không sửa V1–V5, không DROP/reset dữ liệu, không xóa challenge/signature cũ. Cột `return_requests.confirmation_authorization_id` giữ nguyên; giao dịch mới không điền proof vào đó.

Audit chứa actorType/actorId (Admin), hành động, entity, thời gian, Student ID, Device ID, Request ID nghiệp vụ, trạng thái trước/sau và ghi chú. `requestId` sẵn có vẫn là mã trace HTTP, không bị đổi thành Request ID nghiệp vụ. Audit được ghi cùng transaction nghiệp vụ, không có success audit cho xác nhận thất bại hoặc trùng lặp.

Trên Website → **Nhật ký hệ thống**, mở rộng dòng bàn giao/nhận trả để xem thông tin kiểm tra. Các dòng Audit cũ không có thông tin mở rộng vẫn được giữ.

## File thay đổi

| Thành phần | File |
|---|---|
| Backend nghiệp vụ / DTO | BorrowController.java, BorrowService.java, BorrowRecord.java, ReturnService.java |
| Validation dùng chung | common/AdminInspection.java |
| Challenge và API cũ | auth/TransactionAuthorizer.java |
| Audit và read models | audit/AuditLog.java, audit/AuditService.java, dashboard/DashboardService.java, dashboard/AdminReadModels.java |
| Database | db/migration/V6__admin_physical_confirmations.sql |
| Website | api/types.ts, features/ProofDialog.tsx, features/BorrowDetail.tsx, pages/Workflows.tsx |
| JavaFX | api/BackendApi.java, controller/MainController.java, service/StudentCoordinator.java, viewmodel/DisplayRow.java |
| Build | backend/pom.xml: cho phép override thư mục build launcher, mặc định giữ nguyên |
| Test / fixture | AdminPhysicalConfirmationTest; các test BorrowReturnRules, TransactionSecurity, SmartCardEndToEnd, Concurrency, read models, MySqlContext và IntegrationSupport; BrowserFixture; frontend contract/physical-confirmation/E2E; JavaFX BackendApi/DisplayRow/JavaFxView |

Tên file `ProofDialog.tsx` được giữ để hạn chế thay đổi import; nội dung đã chuyển thành dialog kiểm tra thực tế, không có dropdown proof hay polling proof.

## Bằng chứng kiểm thử

| Suite | Kết quả | Log |
|---|---:|---|
| Backend / MySQL `_test` / Applet integration | 96 PASS | `.tools/admin-confirmation-backend.log` |
| Frontend unit + contract | 42 PASS | `.tools/admin-confirmation-web-tests.log` |
| JavaFX / native FXML / card protocol | 67 PASS | `.tools/admin-confirmation-javafx.log` |
| Browser Admin E2E | 1 PASS | `.tools/admin-confirmation-e2e.log` |
| Browser Admin + JavaFX/shared-jCardSim E2E | 1 PASS | `.tools/admin-confirmation-e2e.log` |
| Tổng trong lượt này | **207 PASS / 0 FAIL** | Không cộng lại lượt chạy trùng |

Đã kiểm tra: checkbox/ghi chú bắt buộc; User/không đăng nhập không xác nhận được; chưa APPROVED không bàn giao; một Request tạo đúng một BorrowRecord; hai phiên Admin cạnh tranh chỉ một lần bàn giao/nhận trả; phí hư hỏng không ghi trùng; card bị khóa không được bàn giao; hết hạn giữ chỗ và điều kiện mượn vẫn chặn; yêu cầu sinh viên vẫn cần PIN/chữ ký; proof cũ vẫn đọc theo đúng owner/session; Audit đầy đủ; JavaFX không còn action nhập PIN cho bàn giao/nhận trả.

Test cũ được cập nhật theo nghiệp vụ mới, không xóa test để đạt PASS. Test metadata proof cũ dùng fixture archive có chữ ký Applet hợp lệ, không gọi endpoint tạo purpose đã ngừng. Expected migration tăng từ 5 lên 6 vì có V6. Hai test network outcome JavaFX vẫn kiểm tra không tự retry mutation, nay dùng BORROW_REQUEST còn được hỗ trợ. Ảnh E2E trong `docs/screenshots/phase3-*` và `phase4-*` được làm mới bằng dữ liệu tổng hợp.

Frontend production build, JavaFX JAR và Backend JAR đóng gói đều PASS. Applet/AID/APDU, host card client, Card Agent, Trusted Agent và Spring Security không có thay đổi source trong lượt này; các test liên quan trong Backend/JavaFX vẫn qua.

## Khởi động lại để áp dụng

Chờ các tác vụ ghi/cá nhân hóa/đồng bộ thẻ hoàn tất. Đóng JavaFX cũ; dừng Agent tương tác bằng Ctrl+C nếu có. Chạy trong PowerShell:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StopAdminSystem.ps1
```

Nếu Backend được mở thủ công từ terminal khác, dừng tại terminal đó bằng Ctrl+C. Launcher không dừng tiến trình không thuộc quyền sở hữu. Giữ MySQL và JCIDE/JAVACOS chạy.

Backend đã đóng gói sẵn trong thư mục riêng để tránh ghi đè JAR đang dùng. Sau khi Backend cũ đã dừng, cài bản đã kiểm chứng rồi khởi động:

```powershell
Copy-Item -LiteralPath .\backend\target\admin-confirmation\equipment-backend-0.2.0-SNAPSHOT.jar -Destination .\backend\target\launcher\equipment-backend-0.2.0-SNAPSHOT.jar -Force
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1
```

Backend mới tự áp dụng V6 bằng Flyway, giữ toàn bộ lịch sử và credential. Mở lại Website và đăng nhập Admin. Nếu muốn build lại từ source thay vì copy JAR, dùng `StartAdminSystem.ps1 -Build` sau khi dừng bản cũ.

Nếu cần Agent tương tác cho các tác vụ thẻ, mở terminal riêng:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartCardAgent.ps1 -Trusted
```

Mở JavaFX trong terminal riêng:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartStudentApp.ps1
```

Trusted Agent đã cấu hình ghi nhớ mật khẩu có thể dùng `StartAdminSystem.ps1 -AutoStartAgent` thay cho cách chạy Agent tương tác. Không cần đăng ký lại Agent hoặc INSTALL lại Applet.

## Giới hạn và blocker

- JAVACOS E2E ghi dữ liệu: **NOT_RUN** trong lượt này. Simulator hiện tại chứa Applet/thẻ đã phát hành; chưa có thẻ/profile test riêng được xác nhận có thể ghi an toàn. Không reset hoặc ghi lại nó. E2E đầy đủ đã chạy trên một Applet jCardSim dùng chung cho Agent và JavaFX trong schema test riêng.
- Bản runtime đang phục vụ người dùng chưa được tự restart hoặc tự migrate; cần áp dụng theo các lệnh trên. Nếu tài khoản migration không đủ quyền ALTER, cần cấu hình tài khoản migration hiện có đúng quyền, không reset MySQL.
- Xác nhận của Admin dựa vào kiểm tra thực tế và trách nhiệm tài khoản/Audit; hệ thống không còn bằng chứng chữ ký mới của sinh viên tại thời điểm bàn giao/nhận lại. Đây là thay đổi nghiệp vụ được yêu cầu, không tuyên bố tương đương cơ chế hai lần ký trước đó.
