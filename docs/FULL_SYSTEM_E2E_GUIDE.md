# E2E thủ công từ hồ sơ đến trả thiết bị

Thực hiện trên profile JAVACOS test riêng và schema `_test`, sau [startup](FULL_SYSTEM_STARTUP_GUIDE.md). Giữ cùng một card từ đầu đến cuối. Nếu card đang ACTIVE của người dùng thì không bắt đầu lại luồng phát hành. Hiện profile native riêng chưa sẵn sàng: hướng dẫn này là quy trình để chạy tiếp, không phải bằng chứng đã PASS.

## Chuẩn bị và phát hành

1. **Terminal1:** chạy `CheckEnvironment.ps1`; xác nhận MySQL8081, Backend test18080, Website3000. Nếu Backend lỗi DB, xem terminal Backend và `.env` cục bộ; không đổi sang3306.
2. **Terminal1:** dùng `keytool -list -keystore .tools/local-issuer/issuer.p12 -storetype PKCS12`, nhập kín password để xác định alias. Xuất public point bằng `InitializeIssuer.ps1` theo [issuer guide](ISSUER_KEYSTORE_GUIDE.md); không tạo key thay thế card cũ.
3. **Terminal1:** chạy `BuildCap.ps1`, kiểm tra CAP/hash/log theo [JAVACOS guide](JAVACOS_INSTALLATION_GUIDE.md). Build fail thì dừng, không lấy CAP không rõ nguồn.
4. **JCIDE:** mở `.tools/jcide/EquipmentCard-Phase5/EquipmentCard.jcproj`. Xác định profile/storage test riêng trước khi Run. Chưa xác định được thì BLOCKED, không reset Default cũ.
5. **Terminal1/GlobalPlatform:** kiểm tra registry rồi cài CAP với raw public point chỉ trên card test. Nếu6985, giữ log đã che secret và phân biệt INSTALL for load/for install; không xóa để thử.
6. **Terminal1:** `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/CheckCardReader.ps1 -Inspect`. Kỳ vọng SELECT9000, status00000000. Nếu statusACTIVE/ISSUING không INIT lại.
7. **Website3000:** đăng nhập Admin test. Vào Card Agent, tạo mã pairing; **Terminal3** chạy Agent và nhập mã. Kỳ vọng heartbeat cập nhật, connected=true. Hết hạn thì pairing lại, không dùng token Admin làm token Agent.
8. **Website → Sinh viên:** thêm mã sinh viên synthetic duy nhất, họ tên, ngày sinhYYYY-MM-DD, giới tính, lớp/khoa/email/điện thoại hợp lệ. Tải ảnh JPG/PNG hợp lệ. Lưu hồ sơ, kiểm tra ảnh/profileVersion. Không nhập PIN trong form Admin.
9. **Website → Phát hành Smart Card:** chọn Agent connected và đúng reader có card. Nếu không chọn được, đọc cảnh báo mới: Agent chưa kết nối/chưa có reader/chưa có thẻ hoặc lỗi API. Kiểm tra Network `/admin/card-agents` và terminal Agent.
10. Bấm **Tạo phiên phát hành từ Backend**. Ghi Card ID/issuance ID công khai để đối soát. Kỳ vọng Backend sinh Card ID; không sửa DB hoặc tự chọn Card ID khác để vượt lỗi.
11. Bấm **Cá nhân hóa thẻ qua Agent**, xác nhận đúng card test UNISSUED. Theo dõi INITIALIZED/PROFILE_WRITTEN/PHOTO_WRITTEN và SUCCEEDED. Kỳ vọng card Backend ISSUED_PENDING_VERIFICATION; Agent nhả reader. Nếu job FAILED/ACK mất, giữ card/session và dùng luồng đối soát; không bấm ISSUE mới.

## Kích hoạt và đọc chip

12. **JavaFX Terminal4:** chọn cùng reader và Kết nối thẻ. Kiểm tra Card ID trùng bước10. Không mở Debug Shell/SELECT lại trong chuỗi xác thực.
13. Nhập PIN mặc định123456 trong JavaFX. Kỳ vọng FIRST_CHANGE; chưa được đọc profile/photo, login Backend hoặc giao dịch.
14. Nhập PIN mới sáu chữ số ASCII, khác123456; xác nhận lại. Người dùng tự giữ PIN kín; không ghi vào ảnh/log/report. PIN sai định dạng/cùng mặc định phải bị từ chối.
15. Sau đổi thành công, nhập lại PIN mới để đăng nhập. Kỳ vọng Backend xác minh chữ ký RSA của card, chuyển ACTIVE; JavaFX hiện tên/ảnh đọc từ chip. Nếu login thất bại, ghi mã lỗi và số lượt còn lại; không thử PIN liên tục.
16. **Website → Thẻ:** tải lại, xác nhận ACTIVE. **JavaFX → Thông tin cá nhân:** so hồ sơ và ảnh với snapshot đã phát hành; đồng bộ cần Admin nếu Backend đã thay đổi sau đó.

## Mượn và bàn giao

17. **Website → Danh mục/Thiết bị:** tạo danh mục và thiết bị synthetic AVAILABLE, GOOD, giá thay thế hợp lệ; ghi equipmentCode/ID. **JavaFX → Danh sách thiết bị:** tải lại/tìm mã, kiểm tra đúng dữ liệu.
18. Chọn thiết bị, bấm **Gửi yêu cầu mượn**, nhập lý do/ngày dự kiến nhận/trả. Xem nội dung giao dịch, nhập lại PIN để ký BORROW_REQUEST. Kỳ vọng có đúng một yêu cầu PENDING trong Website và JavaFX. Nếu OUTCOME_UNKNOWN thì xác thực lại và tra cứu trước thao tác tiếp.
19. **Website → Yêu cầu mượn:** xem chi tiết đúng sinh viên/thiết bị, bấm phê duyệt. Kỳ vọng APPROVED, thiết bị RESERVED và có hạn giữ chỗ. Từ chối hoặc quá hạn phải theo đúng trạng thái Backend.
20. **JavaFX → Yêu cầu của tôi:** chọn yêu cầu APPROVED, bấm **Xác nhận nhận thiết bị**, kiểm tra nội dung và nhập PIN mới để ký BORROW_HANDOVER. Kỳ vọng proof còn hạn; đây chưa phải bàn giao vật lý.
21. **Website:** mở bàn giao, chọn đúng proof/target rồi xác nhận sau khi giao thiết bị. Kỳ vọng borrow_record mới, thiết bịBORROWED, JavaFX **Thiết bị đang mượn** hiện ngày nhận/hạn trả/thời gian ước tính. Nếu proof hết hạn thì sinh viên ký challenge mới; không bỏ proof check.

## Trả và kết thúc

22. **JavaFX → Thiết bị đang mượn:** chọn đúng phiếu, bấm **Gửi yêu cầu trả**, nhập PIN ký RETURN_REQUEST. Kỳ vọng return_requestPENDING; thiết bị vẫn BORROWED, chưa có returnedAt.
23. **JavaFX → Trả thiết bị:** chọn yêu cầu, bấm **Xác nhận trả thực tế**, nhập PIN ký RETURN_CONFIRMATION. Kỳ vọng proof đúng purpose/target và còn TTL.
24. **Website → Yêu cầu trả:** kiểm tra thiết bị thực tế, chọn GOOD/DAMAGED/LOST theo tình trạng thật của ca test; chọn proof và xác nhận. Kỳ vọng returnedAt được ghi, AVAILABLE/MAINTENANCE/LOST theo chính sách. Không tự sửa trạng thái trong MySQL.
25. **Website và JavaFX → Lịch sử/Vi phạm:** kiểm tra cùng phiếu/thiết bị, ngày trả, số ngày quá hạn và phí do Backend tính. CaGOOD đúng hạn không có phí ngoài chính sách; DAMAGED/LOST/quá hạn phải có vi phạm đúng. Admin xác nhận thanh toán qua UI rồi sinh viên tải lại quyền mượn.
26. **JavaFX → Đổi PIN:** thử một PIN mới hợp lệ, xác nhận phải đăng nhập lại, profile/photo vẫn nguyên. Chỉ thực hiện khi người dùng giữ được PIN; không reset PIN khi quên.
27. Đăng xuất hoặc rút card test: JavaFX khóa, xóa ảnh/session và yêu cầu nhập PIN khi kết nối lại. Kiểm tra logout Backend khi mạng khả dụng. Dừng các terminal theo startup guide.

## Đối chiếu MySQL chỉ đọc

Trong MySQL Workbench chọn đúng connection MySQL8/8081, mở SQL tab:

```sql
SELECT VERSION(), DATABASE();
USE smartcard_equipment_management_test;
SELECT id, card_id, student_id, status FROM smart_cards ORDER BY created_at DESC LIMIT 10;
SELECT id, student_id, equipment_id, status FROM borrow_requests ORDER BY created_at DESC LIMIT 10;
SELECT id, student_id, equipment_id, borrowed_at, due_at, returned_at, status FROM borrow_records ORDER BY created_at DESC LIMIT 10;
SELECT id, borrow_id, status, requested_at, inspected_at FROM return_requests ORDER BY created_at DESC LIMIT 10;
```

Lọc đúng ID đã ghi từ UI nếu schema có nhiều dữ liệu; không suy từ bản ghi mới nhất thuộc người khác. Ghi nhận kết quả sau bước11/15/18/19/21/22/24. Không SELECT toàn bộ session/token, private data hoặc password_hash để chụp báo cáo. Không UPDATE/DELETE để giả lập thành công.

```mermaid
sequenceDiagram
  Admin->>Backend: Tạo pairing
  Backend-->>Admin: Mã một lần / TTL
  Admin->>Agent: Nhập mã kín tại terminal
  Agent->>Backend: Pair / nhận token riêng
  loop Đang hoạt động
    Agent->>Backend: Heartbeat reader metadata / claim
  end
```

```mermaid
sequenceDiagram
  Admin->>Backend: Tạo hồ sơ / ảnh / issuance
  Admin->>Backend: Job ISSUE đúng Agent và reader
  Agent->>Card: Issuer authentication / INIT / ghi profile ảnh / finalize
  Agent->>Backend: Public key / fingerprint / complete
  Backend-->>Admin: ISSUED_PENDING_VERIFICATION
  Agent->>Card: Release exclusive
```

```mermaid
flowchart LR
  Default[PIN mặc định] --> First[Applet bắt buộc đổi]
  First --> Rewrap[Rewrap cùng Master Key]
  Rewrap --> Reauth[Hủy session / nhập lại PIN mới]
  Reauth --> RSA[LOGIN challenge ký bởi Applet]
  RSA --> Active[Backend ACTIVE / đọc chip]
```

```mermaid
flowchart LR
  Request[BORROW_REQUEST] --> Approve[Admin APPROVED / RESERVED]
  Approve --> Handover[BORROW_HANDOVER proof]
  Handover --> Physical[Admin bàn giao / BORROWED]
  Physical --> Return[RETURN_REQUEST]
  Return --> Proof[RETURN_CONFIRMATION proof]
  Proof --> Inspect[Admin kiểm tra / returnedAt / trạng thái và phí]
```
