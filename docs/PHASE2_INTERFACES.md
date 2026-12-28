# Interface cần nối với JavaFX và Spring Boot

| Nơi tích hợp | Interface/công việc |
|---|---|
| JavaFX–Card | `CardClient.Transport`, PC/SC `CardClient.pcsc(index)`, SELECT, status, verify/change/logout; xử lý đúng SW và nhập PIN qua input bảo mật |
| JavaFX–Profile | Ráp TLV từ READ_PROFILE theo total trong GET_PHOTO_INFO, decode UTF-8; ảnh binary từ READ_PHOTO_CHUNK |
| Admin provisioning | Sinh CardID ở Backend, PIN ngẫu nhiên riêng, issuer sign command hash, INSTALL public point, INIT/WRITE/COMMIT/FINALIZE |
| Backend enrollment | CardID + studentID + RSA modulus/exponent + issuer/audit và trạng thái thẻ; không dùng CardID như credential |
| Login Backend | Challenge32 ngẫu nhiên, one-time/TTL; kiểm chữ ký trên `45510101 + CardID + challenge` |
| Giao dịch Backend | Chuẩn hóa txID16/action/equipmentID16; challenge32; kiểm chữ ký domain2; consumed challenge và nghiệp vụ idempotent |
| React Admin | Quản lý hồ sơ/ảnh, phê duyệt yêu cầu, thiết bị, vi phạm/phí; không tự chứa khóa issuer private trong browser |
| Spring Boot issuer | Ký ECDSA bằng HSM/keystore do Admin service kiểm soát; xác thực và phân quyền Admin độc lập username/password |
| MySQL | Hồ sơ nguồn, trạng thái issued/locked/revoked, public key enrollment, yêu cầu mượn/trả và audit; không lưu PIN |
| Khóa/cấp lại | Cập nhật revocation registry, gọi LOCK có chữ ký khi thẻ hiện diện; tạo thẻ mới nếu quên PIN/blocked |

Mọi API HTTP cần TLS, authorization, audit và idempotency ở giai đoạn 2. Lịch sử giao dịch, danh sách thiết bị và phí bồi thường không lưu trên Applet giai đoạn 1. Chưa tạo stub UI/Backend/Database để tránh hiểu nhầm phạm vi đã hoàn thành.
