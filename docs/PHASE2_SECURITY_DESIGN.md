# Thiết kế bảo mật Giai đoạn 2

## Identity và trust

Chỉ có ROLE_ADMIN và ROLE_USER. Admin password BCrypt, bootstrap từ môi trường/prompt; không có default account/password, không có public registration. Student không có account password. Backend chỉ giữ card public key/fingerprint và metadata; không giữ PIN, CardSecret, MK/KEK/DEK/MAC hoặc card RSA private key.

Issuer private key vẫn ở keystore cục bộ của công cụ phát hành Giai đoạn1. Backend không tạo issuer key thay thế, không ký APDU tùy ý. Provision lần đầu dựa vào máy phát hành Admin tin cậy và card INSTALL controls. Public key đăng ký gắn issuance/operator/card/student, immutable sau complete. Không có hardware attestation và không công bố khả năng này.

## Session và quyền truy cập

Opaque token32byte CSPRNG, DB lưu SHA256 hash; TTL/revocation tập trung. Spring Security chặn URL role; mutation còn kiểm role tại service và đối chiếu Actor với session thật. User chỉ truy cập student_id lấy từ session. Sau remote card/student lock hoặc revoke, session bị thu hồi; protected request kiểm lại state, expiry và revocation.

TokenFilter không log header/token. JSON không nhận role/PIN/identity flag lạ. Cookie session/form login/basic fallback không được bật; UserDetailsService fallback được loại bỏ. Bind localhost, Swagger chỉ dev hoặc explicit configuration, không CORS wildcard. Môi trường triển khai cần TLS và cấu hình reverse proxy tin cậy.

## Replay và atomicity

Nonce32, purpose cụ thể, session/card/student/target/context hash và expiry lưu trong registry backend. Signature theo đúng binary Applet, không xác minh JSON do client tự dựng. Login consume một lần; direct business retry chỉ có một hiệu ứng và trả receipt cũ. Handover/return cần proof mới từ User, rồi Admin physical commit trong cùng transaction consume.

Pessimistic locks/refresh và optimistic row_version bảo vệ trạng thái mới nhất; DB UNIQUE ngăn nhiều live card, nhiều phiếu đang giữ cùng thiết bị hoặc hai record cho một request. Sequence dùng atomic UPSERT + REQUIRES_NEW; không tái dùng CardID đã allocate khi nghiệp vụ ngoài rollback. Các lỗi concurrency chưa thành công trả409 để client đọc lại/retry có kiểm soát.

## Audit và dữ liệu

Audit chỉ actor IDs/action/entity IDs/result/requestId/time. Admin login bị từ chối ghi FAILURE; các sự kiện signature/replay/owner/session/TTL rejection được ghi failure event sau rollback ở transaction riêng. Không ghi PIN, password, token, raw signed body, hồ sơ đầy đủ hoặc ảnh. Return ngoại lệ có flag/reason và action riêng, không mang tên đã xác thực PIN.

MySQL dùng credentials từ môi trường, hỗ trợ tách runtime DML và Flyway DDL, không auto-DROP/clean. Ảnh gốc và issuance snapshot cần quyền truy cập/backup/retention phù hợp. Schema không tự mã hóa ổ đĩa hoặc backup; cần bật cơ chế của hạ tầng. Snapshot không chứa PIN hoặc secret key.

## Giới hạn rõ ràng

- Development đã kiểm thử trên MySQL8.0.13/jCardSim; chưa nghiệm thu runtime chip/JAVACOS, power-cut, KDF MCU hay secure messaging của Giai đoạn1.
- HTTPS bảo vệ HTTP, không mã hóa APDU giữa Host và card. Workstation/đầu đọc phát hành phải tin cậy cho dữ liệu và PIN đang truyền.
- Backend không quan sát được rút thẻ ở máy từ xa. JavaFX cần logout/lock UI khi reader mất card; session cũ còn hợp lệ tới logout/expiry nếu không có sự kiện revocation.
- Trust Admin workstation không thay được manufacturer attestation. Compromise máy phát hành/issuer keystore là rủi ro cần quản trị riêng.
- Rate limit đăng nhập theo username giúp chống thử password online, chưa thay thế WAF/network rate limits hoặc kiểm định vận hành đa máy.
- Không tích hợp thanh toán online hoặc tự động khóa chip từ xa. DB LOCKED không phải bằng chứng chip đã nhận LOCK_CARD.
- User gõ PIN mới được thực thi bởi Applet; backend không nhận/ghi PIN. Không thêm APDU debug hoặc đường bỏ qua mustChangePin để chạy integration.
- MySQL transaction không rollback dữ liệu đã ghi lên chip; issuance session/reconciliation phải được vận hành đúng.

Các giới hạn này không được đánh dấu PASS chỉ vì test JVM/API thành công. Chưa công bố hệ thống production-ready.
