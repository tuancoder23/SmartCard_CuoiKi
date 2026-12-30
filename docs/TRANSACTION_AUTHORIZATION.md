# Xác thực riêng cho từng giao dịch

> Cập nhật 30/12/2026: cơ chế ký yêu cầu tiếp tục áp dụng cho BORROW_REQUEST và RETURN_REQUEST. Hai purpose BORROW_HANDOVER/RETURN_CONFIRMATION không còn được cấp mới; Admin xác nhận bằng tài khoản, ghi chú và kiểm tra thực tế. Xem [API và quy trình mới](ADMIN_PHYSICAL_CONFIRMATION.md); phần proof Admin bên dưới được giữ để tham chiếu lịch sử.

## Registry và signed payload

Backend lưu context bất biến gồm transactionId, purpose, studentId, card rowId, sessionId, equipment UUID, target UUID, reason và thời gian dự kiến. SHA256 của canonical JSON lưu cùng nonce32 và TTL. JSON là dữ liệu registry nội bộ; **không gửi JSON xuống Applet để ký**.

APDU AUTHORIZE_TRANSACTION nhận đúng65byte: `transactionUUID16 || action1 || equipmentUUID16 || nonce32`. UUID là16byte network/big-endian. action1 cho BORROW_REQUEST/BORROW_HANDOVER, action2 cho RETURN_REQUEST/RETURN_CONFIRMATION. Applet ký `45 51 01 02 || CardID18 || APDU65` bằng SHA256withRSA. Registry ràng buộc phần chưa nằm trực tiếp trong APDU: session, student, purpose cụ thể, request/record, reason, expected times và expiry.

HTTP trả challengeId, purpose, nonce, apduData, signedPayload, expiresAt, transactionId, equipmentId. Các byte array base64; Host phải decode trước khi gửi APDU. Client không được tự dựng lại payload từ JSON. Backend không tin signedPayload do client gửi trở lại, chỉ dựng từ registry của chính mình.

```mermaid
sequenceDiagram
    participant U as User Host
    participant C as Applet
    participant B as Backend
    participant D as MySQL
    U->>B: transactions/challenge với ý định giao dịch
    B->>D: Lưu immutable context/hash/nonce/TTL/session
    B-->>U: apduData65 + challengeId
    U->>C: VERIFY_PIN mới
    U->>C: AUTHORIZE_TRANSACTION apduData65
    C-->>U: Signature256, tiêu thụ quyền một lần
    U->>B: challengeId + signature
    B->>D: Khóa card/session/student/challenge
    B->>B: Verify purpose, owner/session, TTL, context/hash, signature
    B->>D: Nghiệp vụ + consume + receipt + audit trong một transaction
    B-->>U: Kết quả / receipt
```

Login AUTHENTICATE_CARD hủy quyền giao dịch cũ. Sau login và sau mỗi chữ ký giao dịch, User phải VERIFY_PIN lại. Backend không thể tự chứng minh phím PIN đã được gõ; bằng chứng là chữ ký của Applet thật có state machine này. Không có API `pinVerified=true`.

## Hai cách commit

1. BORROW_REQUEST và RETURN_REQUEST: POST nghiệp vụ chỉ nhận `{challengeId,signature}`; backend lấy toàn bộ nội dung từ registry. Field thiết bị/thời hạn lạ bị từ chối400, không ghi đè context. Cùng session/proof đã consume retry trả cùng receipt, không tạo hiệu ứng thứ hai.
2. BORROW_HANDOVER và RETURN_CONFIRMATION: User gửi `/user/transactions/{id}/authorize` để chuyển NEW→VERIFIED sau chữ ký thật; chưa thay đổi thiết bị. Admin handover/confirm phải chỉ rõ challengeId, kiểm lại User session/Card/Student/TTL, consume VERIFIED cùng transaction bàn giao/trả. Chuẩn bị proof không tạo phiếu và không tự trả thiết bị.

```mermaid
stateDiagram-v2
    [*] --> NEW
    NEW --> VERIFIED: User authorize handover hoặc confirmation
    NEW --> CONSUMED: User request business commit
    VERIFIED --> CONSUMED: Admin physical business commit
    NEW --> CANCELLED: card lock/revoke
    VERIFIED --> CANCELLED: card lock/revoke
    CONSUMED --> [*]
```

TTL được kiểm ở request dù scheduler chưa cập nhật trạng thái. Login challenge không có transaction context, không dùng cho endpoint giao dịch. Proof không dùng giữa hai sinh viên, hai session hoặc hai purpose. Chữ ký trên dữ liệu APDU đã sửa không khớp registry nên bị từ chối. Hai request đồng thời được serialized/guarded bằng lock, version và UNIQUE.

Nghiệp vụ fail thì transaction rollback cả consume. Handover retry cùng request/proof đã thành công trả record cũ; confirmation trả409 nếu đã hoàn tất, không tạo phí/record lặp. Client phải xử lý409 bằng đọc lại trạng thái, không tự cấp mới một hành động vật lý. Backend remote revocation làm proof chuẩn bị chưa commit mất hiệu lực.
