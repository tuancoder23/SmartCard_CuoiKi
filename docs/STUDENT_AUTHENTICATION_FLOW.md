# Xác thực sinh viên

Tất cả đường dẫn dưới đây có prefix `/api/v1`. Card label dạng `SC-yyyyMMdd-nnnnnn` khác UUID `card.id` trong database. Không dùng ATR, reader index hoặc giá trị do client chọn làm danh tính tài khoản.

```mermaid
sequenceDiagram
 participant U as Sinh viên
 participant FX as JavaFX
 participant C as Applet
 participant B as Backend
 U->>FX: Chọn reader / Kết nối
 FX->>C: SELECT / GET_STATUS / GET_CARD_ID / public key
 FX->>B: POST card/auth/challenge(cardId) — preflight
 B-->>FX: card được phép đăng nhập
 U->>FX: PIN 123456
 FX->>C: VERIFY_PIN (một lần)
 C-->>FX: mustChangePin=true
 FX-->>U: Bắt buộc đổi PIN; chưa có token hoặc PII
 U->>FX: PIN mới / xác nhận
 FX->>C: CHANGE_PIN
 Note over C: Rewrap Master Key nguyên cơ chế cũ; clear auth
 FX-->>U: Quay về nhập PIN mới
 U->>FX: Tự nhập lại PIN mới
 FX->>C: VERIFY_PIN (một lần)
 FX->>B: POST card/auth/challenge(cardId) — challenge mới
 B-->>FX: challengeId / apduData32 / TTL
 FX->>C: AUTHENTICATE_CARD 51(apduData32)
 C-->>FX: RSA-2048 signature
 FX->>B: POST card/auth/verify(challengeId,signature)
 Note over B: Verify domain / CardID / nonce / TTL / replay
 B-->>FX: ROLE_USER / opaque token / identity / expiry
 FX->>B: GET auth/me + user/workspace
 Note over FX: Đối chiếu USER / studentId / card label / fingerprint
 FX->>C: READ metadata / profile / photo
 FX-->>U: Trang chủ / hồ sơ chip
```

Preflight tận dụng API challenge đã có, không coi đây là xác thực và không kích hoạt thẻ. Challenge này không được ký; sau VERIFY dùng challenge LOGIN mới. Backend chỉ chuyển pending card ACTIVE khi xác minh chữ ký hợp lệ.

PIN không có trong HTTP body gửi Backend. Token chỉ nằm trong RAM và Authorization header. Không ghi Preferences/Registry/file/cache. `Snapshot.toString`, `Login`, `Ticket`, `Proof`, `Personal` đã che dữ liệu nhạy cảm.

Đổi PIN trong quá trình sử dụng: kiểm tra định dạng và xác nhận → VERIFY PIN cũ → CHANGE → Applet clear auth → xóa dữ liệu/phiên cũ, revoke token → bắt buộc tự nhập PIN mới. Nếu PIN cũ sai, UI khóa và hiển thị số lần còn lại do Applet trả. Không tự thử lại VERIFY hoặc CHANGE khi timeout.

Phản hồi LOGIN tới sau logout/rút thẻ: generation không khớp nên bị bỏ; token vừa nhận được gửi thu hồi riêng. Thất bại thu hồi không được ghi đè thông báo của phiên mới.
