# Xác thực giao dịch mượn/trả

> Cập nhật 30/12/2026: dialog PIN/challenge chỉ còn cho việc gửi yêu cầu mượn và gửi yêu cầu trả. Sinh viên theo dõi trạng thái sau khi gửi; Admin kiểm tra và bàn giao/nhận lại bằng tài khoản của mình. Xem [quy trình và kiểm thử mới](ADMIN_PHYSICAL_CONFIRMATION.md). Các mô tả ký lần hai bên dưới thuộc luồng cũ.

Client giữ một `Pending` bất biến gồm intent, challenge và nội dung để sinh viên xem. Không lấy PIN từ lần đăng nhập. Challenge hết hạn hoặc sai purpose bị từ chối trước khi ký. Mỗi lần xác nhận yêu cầu PIN mới và grant một lần của Applet.

```mermaid
sequenceDiagram
 participant U as Sinh viên / JavaFX
 participant B as Backend
 participant C as Applet
 participant A as Admin Website
 U->>B: POST user/transactions/challenge (purpose / target)
 B-->>U: challengeId / apduData65 / expiresAt
 U->>U: Hiển thị nội dung / chờ nhập PIN
 U->>C: VERIFY_PIN (fresh)
 U->>C: AUTHORIZE_TRANSACTION52 (nguyên apduData65)
 C-->>U: RSA signature
 U->>B: Gửi proof tới endpoint đúng purpose
 Note over B: Kiểm tra USER, owner, session, context, TTL, chữ ký và replay
 B-->>U: Kết quả chính thức / proof VERIFIED
 A->>B: Poll metadata bằng chứng đúng target
 Note over A,B: Handover và return confirmation còn cần xác nhận vật lý
```

| Purpose | Nội dung yêu cầu challenge | Nơi gửi proof | Kết quả |
|---|---|---|---|
| BORROW_REQUEST | equipmentId, reason, expectedBorrowAt, expectedReturnAt | POST `/user/borrow-requests` | Yêu cầu PENDING; chưa tạo phiếu mượn |
| BORROW_HANDOVER | borrowRequestId APPROVED | POST `/user/transactions/{challengeId}/authorize` | Proof VERIFIED; Admin xác nhận bàn giao rồi mới tạo phiếu |
| RETURN_REQUEST | borrowRecordId chưa trả | POST `/user/return-requests` | Yêu cầu trả PENDING; returnedAt vẫn null |
| RETURN_CONFIRMATION | borrowRecordId có yêu cầu trả PENDING | POST `/user/transactions/{challengeId}/authorize` | Proof VERIFIED; Admin kiểm tra/ghi nhận trả và phí |

Prefix HTTP là `/api/v1`. Proof chỉ có `{challengeId, signature}`. Client không gửi PIN, `pinVerified`, role hoặc studentId làm bằng chứng. Backend lấy nội dung từ challenge đã bind và không nhận các trường sửa nội dung cùng proof.

## Bốn luồng nghiệp vụ

```mermaid
sequenceDiagram
 participant S as JavaFX Student
 participant B as Backend
 participant A as Admin Website
 S->>B: BORROW_REQUEST + fresh PIN/Applet proof
 B-->>A: Yêu cầu PENDING
 A->>B: Approve (kiểm tra lại điều kiện / giữ chỗ)
 B-->>S: APPROVED / reservation expiry
 S->>B: BORROW_HANDOVER + fresh PIN/Applet proof
 A->>B: Handover(challengeId) sau kiểm tra vật lý
 B-->>S: BorrowRecord BORROWED
 S->>B: RETURN_REQUEST + fresh PIN/Applet proof
 B-->>S: ReturnRequest PENDING; vẫn đang mượn
 S->>B: RETURN_CONFIRMATION + fresh PIN/Applet proof
 A->>B: Confirm return(challengeId, condition, repairFee, note)
 B-->>S: returnedAt / history / violations / compensation
```

Hai transaction dùng cùng action byte (BORROW=1 hoặc RETURN=2) vẫn khác UUID/nonce/context/purpose tại Backend. JavaFX truyền nguyên 65 byte Backend cấp, không tự xây encoding khác. Hợp đồng hiện tại **không ký tình trạng kiểm tra hoặc phí của Admin** trong RETURN_CONFIRMATION; dialog nói rõ điều này, không tuyên bố sinh viên đã ký chấp nhận một khoản phí cụ thể.

Không tự cập nhật BORROWED/RETURNED tại UI để giả kết quả. Khi Admin chưa nhận thiết bị, hiển thị chờ xử lý. Fee, overdueDays, trạng thái thanh toán và tình trạng thiết bị đều lấy từ Backend. Double click bị busy guard từ chối; proof đã gửi không được tự tái sử dụng từ client. Chỉ tạo challenge mới khi người dùng chủ động thực hiện lại theo trạng thái Backend.

Request đã gửi nhưng mất phản hồi: `OUTCOME_UNKNOWN`, khóa phiên và hướng dẫn tra cứu sau đăng nhập lại. Không tự rollback hình thức hoặc gửi lại. Backend vẫn có cơ chế idempotency/replay riêng được giữ nguyên.
