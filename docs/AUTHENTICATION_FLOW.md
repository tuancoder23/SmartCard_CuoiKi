# Xác thực và session

## Admin

```mermaid
sequenceDiagram
    participant A as Admin client
    participant B as Backend
    participant D as MySQL
    A->>B: POST admin/auth/login username/password
    B->>D: Khóa bucket rate limit
    B->>B: BCrypt check, account ACTIVE
    B->>D: Lưu hash token + expiry; audit
    B-->>A: Opaque token256bit, ROLE_ADMIN, expiresAt
    A->>B: Authorization Bearer token
    B->>D: Hash lookup, expiry/revocation/status
```

Rate limit mặc định5 lần sai/5phút theo username chuẩn hóa được hash; lưu counter trong DB để nhiều instance nhất quán. Dùng atomic UPSERT để tránh nâng shared lock lên exclusive lock. Sai password trả401, hết lượt429. Không có login password cho sinh viên, không có tài khoản Spring Security fallback. Password Admin bootstrap12..72byte UTF8 được BCrypt cost12; chỉ khởi tạo khi bảng Admin trống.

## Sinh viên và lần đăng nhập đầu

```mermaid
sequenceDiagram
    participant H as Host/CardClient
    participant C as Applet
    participant B as Backend
    H->>C: VERIFY_PIN tạm
    C-->>H: mustChangePin1, không cho ký
    H->>C: CHANGE_PIN mới
    C-->>H: Thành công và xóa phiên
    H->>C: VERIFY_PIN mới
    H->>B: POST card/auth/challenge CardID
    B->>B: PENDING_VERIFICATION/ACTIVE, student ACTIVE, chưa expired
    B-->>H: challengeId, nonce32, APDU data, expiry
    H->>C: AUTHENTICATE_CARD nonce32
    C-->>H: RSA2048 SHA256withRSA signature256
    H->>B: POST card/auth/verify challengeId + signature
    B->>B: Khóa card/challenge, kiểm purpose/TTL/NEW
    B->>B: Verify signed bytes theo Applet
    B->>B: Consume challenge + activate pending card + tạo session cùng transaction
    B-->>H: Token ROLE_USER, principal lấy từ smart_cards.student_id
```

Signed bytes LOGIN đúng `45 51 01 01 || ASCII(CardID18) || nonce32`, không phải JSON, không ký hash base64. Signature là256byte PKCS#1v1.5 với SHA256, base64 chỉ là encoding HTTP. Public key đăng ký là canonical SubjectPublicKeyInfo DER RSA2048/e65537. CardID công khai không phải credential.

Backend không nhận PIN, mustChangePin, role hoặc student_id từ client để cấp quyền. Thẻ pending được phép lấy challenge nhưng chỉ chữ ký sau đổi PIN thực sự mới kích hoạt được Backend ACTIVE. Không thêm bypass vào Applet.

## Session

Token32byte CSPRNG được trả base64url không padding; DB chỉ lưu SHA256 hex64. Session TTL lấy system_settings, mặc định60phút. Mỗi protected request kiểm tra token/revocation/expiry và trạng thái account/card/student. Mutation kiểm tra lại trong transaction; không chỉ tin Actor đã qua filter vài mili giây trước đó. Actor giả mạo không khớp session lưu trong DB bị từ chối.

Remote LOCK/REVOKE/EXPIRE hoặc khóa Student thu hồi session và hủy challenge NEW/VERIFIED. Logout thu hồi session. Token không nằm trong cookie nên API không dựa vào browser session/CSRF cookie. Không mở CORS mọi origin.

Desktop sau này phải logout và khóa giao diện khi rút thẻ. Backend không nhìn thấy đầu đọc từ xa, không được tuyên bố phát hiện trực tiếp thao tác rút thẻ. Phiên đăng nhập không thay thế chữ ký giao dịch mới.
