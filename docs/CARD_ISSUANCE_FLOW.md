# Phát hành và vòng đời thẻ

```mermaid
sequenceDiagram
    participant A as Admin đã đăng nhập
    participant B as Backend
    participant H as Host phát hành tin cậy
    participant C as Applet
    A->>B: Tạo Student + upload ảnh gốc
    A->>B: POST cards/issuances studentId
    B->>B: Khóa Student, cấp sequence riêng, tạo ISSUING + snapshot
    B-->>H: issuanceId, CardID, TLV snapshot, photo URL
    H->>H: Dùng issuer keystore hiện có; sinh PIN tạm riêng
    H->>C: INSTALL public point65 nếu là instance mới
    H->>C: INIT CardID/PIN, WRITE/COMMIT profile và ảnh, FINALIZE
    C->>C: Sinh MK/CardSecret/RSA identity riêng
    H->>C: GET_PUBLIC_KEY
    H->>B: Complete session bằng Admin token của người mở phiên + SPKI public key
    B->>B: Kiểm TTL/operator/state, key/fingerprint UNIQUE
    B-->>H: ISSUED_PENDING_VERIFICATION
    Note over C,B: Chip ACTIVE khác Backend ACTIVE
    H->>C: Sinh viên đổi PIN rồi verify lại
    H->>B: Login challenge-response bằng chữ ký thật
    B->>B: ACTIVE sau proof of possession
```

## Trust boundary

Issuer public P-256 key chỉ được nạp trong INSTALL; Applet hiện tại không có APDU thay issuer sau provision. Backend giữ mô hình keystore cục bộ của Giai đoạn1; **không tạo issuer key mới cho thẻ đang dùng**, không có API ký APDU quản trị tùy ý, không giữ issuer private key trong MySQL.

Nguồn public key được tin cậy là **máy phát hành Admin và phiên đã xác thực**, có binding card/student/operator/issuanceId. Complete chỉ cho đúng Admin mở phiên, key RSA2048 hợp lệ và chưa có fingerprint ở thẻ khác. Sau complete không thay key; retry cùng key trả metadata cũ. Cơ chế này không phải hardware/manufacturer attestation: Admin/workstation bị chiếm quyền vẫn là rủi ro của trust boundary đã công bố.

Phiên giữ snapshot TLV, ảnh gốc và profileVersion, tránh lấy dữ liệu hiện tại đã đổi giữa lúc ghi chip. URL snapshot chỉ cho Admin; Host resize/nén riêng còn tối đa4096byte khi ghi thẻ. Backend không sinh, truyền hoặc lưu PIN tạm; Host dùng `CardClient.temporaryPin()` và bàn giao ngoài log.

## Thất bại và reconciliation

Session có ISSUING/COMPLETED/FAILED/EXPIRED. Lỗi hoặc hết TTL chuyển card ISSUE_FAILED, giải phóng slot sinh viên nhưng không tái sử dụng CardID. Ghi chip và MySQL không nằm trong một distributed transaction. Nếu đã ghi chip mà complete thất bại, Host giữ issuanceId/CardID/public fingerprint, kiểm tra trạng thái phiên và retry complete cùng key khi phiên còn mở; không INIT lại thẻ ACTIVE. Phiên terminal hoặc key không khớp phải cách ly thẻ thử/đưa vào quy trình xử lý Admin, không tự ghi đè key.

## Backend lifecycle

```mermaid
stateDiagram-v2
    [*] --> ISSUING
    ISSUING --> ISSUED_PENDING_VERIFICATION: trusted completion
    ISSUING --> ISSUE_FAILED: failure hoặc TTL
    ISSUED_PENDING_VERIFICATION --> ACTIVE: real card login proof
    ISSUED_PENDING_VERIFICATION --> LOCKED: admin lock
    ACTIVE --> LOCKED: admin lock
    LOCKED --> ACTIVE: unlock nếu đã từng chứng minh sở hữu
    LOCKED --> ISSUED_PENDING_VERIFICATION: unlock trước proof đầu
    ACTIVE --> EXPIRED: expiry
    LOCKED --> EXPIRED: expiry
    ISSUED_PENDING_VERIFICATION --> EXPIRED: expiry
    ACTIVE --> REVOKED
    LOCKED --> REVOKED
    ISSUED_PENDING_VERIFICATION --> REVOKED
    EXPIRED --> REVOKED
    REVOKED --> [*]
```

REVOKED terminal, không unlock. Remote lock/revoke chỉ có hiệu lực Backend ngay; không tuyên bố đã LOCK_CARD trên chip khi chip chưa kết nối. PIN blocked là trạng thái riêng trên chip. Quên PIN: revoke thẻ cũ, tạo session/CardID/keys mới, giữ student_id và lịch sử. Đồng bộ profile cần thẻ hiện diện + holder unlock + chữ ký issuer theo Giai đoạn1; endpoint profile-sync chỉ nhận acknowledgment của Host Admin tin cậy, không tự cập nhật chip từ MySQL.
