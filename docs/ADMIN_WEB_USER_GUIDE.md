# Hướng dẫn sử dụng Website Admin

## 1. Chuẩn bị và chạy

PowerShell tại workspace, Java21/Maven, Node24.12 trở lên, MySQL8 tại127.0.0.1:8081. Không dùng MySQL9.5 port3306. Cấu hình `.env` theo DATABASE_SETUP_GUIDE.md; không đưa password vào Git. Không có Admin password mặc định. Nếu chưa có Admin, dùng bootstrap Giai đoạn2 trong terminal:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -ExecutionPolicy Bypass -File .\scripts\StartBackend.ps1 -Build -BootstrapAdmin
```

Script hỏi kín mật khẩu ban đầu; chỉ tạo khi bảng Admin chưa có tài khoản. Với Admin đã tồn tại, dùng thông tin của người quản trị, không reset database hoặc password. Dừng Backend foreground bằng Ctrl+C trước khi dùng StartAdminSystem để tránh trùng port8080.

```powershell
# Lần đầu: cài dependency và build Backend, chạy Backend/Website ở chế độ phát triển.
powershell -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1 -Build
# Những lần sau, sau khi đã build:
powershell -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1
# Mở http://127.0.0.1:3000
```

StartAdminSystem không tự dừng process khác. Nếu port8080 hoặc3000 đã dùng, đọc lỗi và kiểm tra process trước. Hai process được ghi PID/start time vào `.tools/admin-system-processes.json`; log không chứa credential tại `.tools/admin-system-*.log`.

Card Agent chạy terminal tương tác riêng để người dùng nhập kín mật khẩu keystore/PIN:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\StartCardAgent.ps1 -Build `
  -IssuerKeystore 'C:\duong-dan-rieng\issuer.p12' -IssuerAlias 'alias-hien-co'
```

Đây là placeholder; dùng issuer đã provision trên Applet, không tạo khóa mới. Trên Website mở Card Agent → tạo mã pairing, nhập mã tại Agent. Không đưa Admin token hoặc password sang Agent. Chi tiết xem CARD_AGENT_SETUP_GUIDE.md.

Dừng: Ctrl+C tại terminal Agent. Backend/Website do StartAdminSystem tạo:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\StopAdminSystem.ps1
```

Script chỉ dừng PID có start time và command line đúng workspace; không dừng MySQL/process người dùng khác. Nếu chạy từng terminal bằng StartBackend/StartAdminWeb, dùng Ctrl+C tại terminal tương ứng.

## 2. Đăng nhập và các màn hình

Token Admin chỉ ở RAM, refresh trang phải đăng nhập lại. 401 hoặc hết hạn đưa về đăng nhập; logout gọi revoke Backend. Không dùng tài khoản sinh viên cho cổng Admin, không có đăng ký công khai.

Kiểm tra thực tế tại đợt bàn giao: database chính có 0 Admin, MySQL8.0.13, 3 migration thành công, 18 bảng nghiệp vụ + Flyway history. Anh/chị cần chạy lệnh bootstrap ở trên để tự chọn username/password trước lần đăng nhập chính thức; tài khoản test E2E chỉ tồn tại ở schema `_test`, không được coi là tài khoản chính.

| Màn hình | Thao tác chính |
|---|---|
| Tổng quan | Chỉ số thực từ Backend, phân bố trạng thái thiết bị, bồi thường chưa thanh toán; số liệu dẫn tới danh sách |
| Sinh viên | Tạo/sửa hồ sơ, ảnh gốc JPEG/PNG, tìm mã/tên, lọc trạng thái, phân trang, tab hồ sơ/thẻ/yêu cầu/mượn/lịch sử/vi phạm, khóa quyền |
| Smart Card | Backend status, ngày phát hành, fingerprint, phiên bản đồng bộ, khóa/mở/thu hồi Backend, thao tác chip qua Agent, mở lại phiên |
| Danh mục | Tạo và tra cứu danh mục thiết bị |
| Thiết bị | Tạo/sửa, tìm mã/tên/serial, lọc danh mục/status, chi tiết/lịch sử, trạng thái hợp lệ do Backend kiểm tra |
| Yêu cầu mượn | Duyệt giữ chỗ hoặc từ chối có lý do; 409 phải tải lại |
| Bàn giao | Yêu cầu APPROVED, chờ fresh student proof rồi xác nhận vật lý; không tạo phiếu chỉ vì duyệt |
| Trả thiết bị | Chờ proof xác nhận trả, kiểm tra GOOD/DAMAGED/LOST, nhập chi phí sửa chữa thực tế; Backend tính phí và cập nhật |
| Vi phạm/bồi thường | Phí chính thức, trạng thái thanh toán, xác nhận đã thu đủ theo chứng từ |
| Lịch sử | Lọc sinh viên/thiết bị qua mã/tên, thời gian/status; xem chi tiết; trả ngoại lệ khi đủ điều kiện |
| Nhật ký | Actor, hành động, đối tượng, thời điểm, kết quả; lọc và phân trang; không dữ liệu xác thực |
| Cài đặt | Chỉ các policy Backend hỗ trợ; xác nhận trước thay đổi, có audit |

Ảnh gốc tối đa8MiB/16 triệu pixel, không giảm xuống4KiB ở Website. Giới hạn byte TLV trên chip thấp hơn độ dài hồ sơ Backend, wizard sẽ báo lỗi khi vượt. Cần chỉnh dữ liệu phù hợp, không cắt âm thầm tên/địa chỉ.

## 3. Phát hành / cấp lại / đồng bộ

Theo CARD_ISSUANCE_UI_FLOW.md. Chọn sinh viên ACTIVE đủ ảnh và không có thẻ sống; pairing Agent; chọn reader có Applet chưa phát hành; Backend tạo session/CardID/snapshot; Agent ghi thẻ; Backend đăng ký RSA → pending verification. Website không tự đặt ACTIVE. PIN phát hành luôn `123456`; sinh viên bắt buộc đổi và nhập lại trước đọc dữ liệu/ký giao dịch.

PIN công khai có nguy cơ người giữ thẻ kích hoạt trước sinh viên; bàn giao trực tiếp, xác minh người nhận và đổi ngay. Không ngang mức PIN tạm ngẫu nhiên. Admin không được đọc hoặc reset PIN. Thẻ đã phát hành trước đây không bị tự đổi PIN/ghi đè.

Cấp lại: thu hồi thẻ cũ trước (không đảo ngược), phát hành thẻ mới từ cùng studentId; giữ lịch sử. Thẻ mới có CardID/khóa/salt riêng, mặc định123456. Đồng bộ chỉ ghi vào đúng card fingerprint và cần sinh viên nhập PIN kín tại Agent; cập nhật Backend không tự sửa chip.

Nếu ghi dở, giữ nguyên thẻ/phiên và kiểm tra trực tiếp. Không chạy lại INIT, không tự cấp CardID khác. Nếu đã finalize nhưng mất ACK, mở lại mã phiên để reconcile; nếu thiếu fingerprint hoặc chip ISSUING, làm theo quy trình cách ly/manual. MySQL rollback không xóa dữ liệu đã ghi chip.

## 4. Bàn giao / trả / ngoại lệ

```mermaid
flowchart TD
  R[Student gửi yêu cầu có proof] --> A[Admin duyệt]
  A --> S[Thiết bị RESERVED / TTL]
  S --> P[Student ký BORROW_HANDOVER mới]
  P --> H[Admin kiểm tra vật lý và xác nhận]
  H --> B[Borrow record / BORROWED]
  B --> Q[Student yêu cầu trả có proof]
  Q --> F[Student ký RETURN_CONFIRMATION mới]
  F --> I[Admin kiểm tra tình trạng và nhận thực tế]
  I --> C[Backend tính phí / trả / audit]
  B -->|Thẻ không khả dụng| E[Admin trả ngoại lệ có xác minh danh tính và lý do]
  E --> C
```

Ở Giai đoạn3 chưa có JavaFX sinh viên. Kiểm thử dùng Host Tool/test harness; UI chờ bằng chứng thật, không có nút bỏ qua PIN. Ứng dụng sinh viên Giai đoạn4 phải tích hợp PHASE4_INTERFACES.md. Khi proof hết hạn, yêu cầu sinh viên xác thực lại; không dùng proof request cũ cho handover/return.

Yêu cầu trả chưa phải tiếp nhận: returnedAt chỉ có khi Admin xác nhận vật lý. Hư hỏng/mất/quá hạn do Backend tính phí, không tự tính chính thức ở browser. Trả ngoại lệ qua Lịch sử chỉ khi Backend cho phép thẻ/quyền sinh viên không khả dụng; ghi rõ kết quả xác minh >=10 ký tự và audit, không giả bằng chứng PIN. Vi phạm/nợ không chặn trả.

## 5. Kiểm thử tự động

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -ExecutionPolicy Bypass -File .\scripts\Test.ps1 -Offline
powershell -ExecutionPolicy Bypass -File .\scripts\TestBackend.ps1 -Offline
powershell -ExecutionPolicy Bypass -File .\scripts\TestCardAgent.ps1 -Offline
powershell -ExecutionPolicy Bypass -File .\scripts\TestAdminWeb.ps1 -Install
# Tùy chọn: kiểm tra start/health/auth/stop; cần cổng8080/3000 đang trống.
powershell -ExecutionPolicy Bypass -File .\scripts\TestAdminSystem.ps1
```

Browser E2E riêng, không dùng database chính. Dừng Website port3000 nếu đang chạy ở chế độ thông thường. Terminal1:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\StartBrowserFixture.ps1 -Build
```

Fixture chỉ chấp nhận MySQL8 loopback8081, schema kết thúc `_test`; tạo Admin ngẫu nhiên riêng, không reset bảng hoặc thay tài khoản người dùng. Applet jCardSim mới cùng issuer chỉ dành test; Agent thực dùng CardWorker/CardClient. Thông tin test được ghi vào `.tools/browser-fixture.json` bị Git ignore, không in password/token ra console. Không đưa file này vào báo cáo/Git.

Terminal2:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\StartAdminWeb.ps1 -BackendUrl http://127.0.0.1:18080
```

Terminal3:

```powershell
Set-Location E:\SmartCard_CuoiKi\admin-web
npx.cmd playwright install chromium
npm.cmd run test:e2e
```

Chạy lại toàn bài cần dừng fixture bằng Ctrl+C và khởi tạo fixture mới để có thẻ UNISSUED mới; không reset thẻ đã phát hành giữa bài. Không dùng Playwright trace/video chứa credential; cấu hình đã tắt. Screenshot tại docs/screenshots, báo cáo JSON tại admin-web/test-results. Kết thúc Ctrl+C fixture và Website; chỉ xóa file credential test trong `.tools` khi không dùng nữa, không xóa schema/history để chạy lại.
