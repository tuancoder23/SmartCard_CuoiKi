# Thiết kế database

Database `smartcard_equipment_management`, MySQL8.x/InnoDB, utf8mb4/utf8mb4_0900_ai_ci. Flyway V1 tạo schema, V2 thêm snapshot issuance; Hibernate chỉ `ddl-auto=validate`. Không DROP hoặc cascade xóa lịch sử. Dùng tài khoản ứng dụng DML và tài khoản migrator DDL riêng khi triển khai.

| Bảng | Mục đích / ràng buộc chính |
|---|---|
| admin_users | Tài khoản duy nhất dành cho Admin, username UNIQUE, password BCrypt |
| students | Student code UNIQUE, ảnh gốc LONGBLOB, profile_version, soft status |
| smart_cards | CardID và fingerprint UNIQUE, FK student, public RSA SPKI DER, lifecycle riêng backend |
| card_daily_sequences | PK ngày Việt Nam, atomic counter, không reuse số đã cấp |
| card_issuance_sessions | FK card/student/Admin, TTL, state, version và snapshot TLV/ảnh bất biến |
| auth_challenges | Nonce32, purpose, session/card FK, canonical context/hash, TTL, state, signature và result receipt |
| auth_sessions | Hash SHA256 token256bit; principal type/id, card FK, expiry và revocation |
| equipment_categories | Tên danh mục UNIQUE, status |
| equipment | Một bản ghi = một thiết bị vật lý; equipment_code/serial UNIQUE, FK category |
| borrow_requests | FK student/card/equipment/challenge/Admin, approval và reservation TTL |
| borrow_records | UNIQUE request_id; FK handover proof, student/equipment/Admin; thời điểm nhận/trả thực tế |
| return_requests | FK borrow/request proof/confirmation proof/Admin, inspection, exception flag và identity reason |
| violations | UNIQUE borrow_id+type, BigDecimal fee/rate snapshot, paid_at, FK Admin |
| audit_logs | Actor/action/entity/result/requestId/time; không lưu PIN/token/password/hồ sơ/ảnh |
| system_settings | Chính sách phát triển và giá trị cấu hình có thể đổi qua API Admin |
| auth_login_limits | Bảng bổ sung để rate limit đăng nhập nhất quán giữa nhiều instance backend |

Domain row sử dụng UUID VARCHAR36, row_version BIGINT, created_at/updated_at DATETIME(6). Các timestamp nghiệp vụ lấy `Clock` injectable; DOB/sequence_date dùng DATE. Lưu UTC, API xuất Instant ISO8601. Tiền dùng DECIMAL(14,2), không dùng floating point.

## Generated UNIQUE columns

- `smart_cards.live_student_id`: student_id khi ISSUING/PENDING_VERIFICATION/ACTIVE/LOCKED, ngược lại NULL. UNIQUE bảo vệ tối đa một thẻ còn giữ chỗ cho mỗi sinh viên. LOCKED cũng giữ slot; cần revoke trước khi cấp lại.
- `borrow_requests.live_student_equipment`: một yêu cầu PENDING/APPROVED cho cùng sinh viên–thiết bị.
- `borrow_records.live_equipment_id`: equipment_id khi returned_at còn NULL. UNIQUE ngăn hai phiếu đang mượn cùng thiết bị.
- `return_requests.live_borrow_id`: một return PENDING cho mỗi phiếu mượn.

NULL trong UNIQUE cho phép nhiều dòng lịch sử terminal. Các generated column là cơ chế MySQL, không giả lập bằng H2. Test chạy thật trên MySQL8.0.13. Không dựa vào CHECK constraint vì phiên bản MySQL này chưa thực thi CHECK như các bản mới hơn; enum/range/state được kiểm tra trong service, còn FK/UNIQUE/NOT NULL được DB bảo vệ.

## Điều chỉnh so với đề xuất

Thêm row_version/timestamps dùng chung; fingerprint public key là SHA256 của canonical SPKI DER; auth challenge có signature/result_id để proof bàn giao và idempotent retry. Issuance giữ snapshot TLV và ảnh gốc, không tham chiếu mơ hồ đến hồ sơ đã thay đổi. Bảng login limits lưu counter/window, không lưu password hoặc username plaintext.

`auth_sessions.principal_id` và audit actor là tham chiếu đa hình Admin/Student nên không có một FK sai đến riêng một bảng; service kiểm tra đúng bảng theo principal_type. Không có bảng tài khoản password sinh viên. FK không dùng ON DELETE CASCADE. Ảnh gốc giới hạn8MiB ở HTTP, không giới hạn4KiB như chip; Host nén bản đưa lên thẻ.

Migration là nguồn schema duy nhất: `backend/src/main/resources/db/migration/`. Script `database/verify_database.sql` kiểm tra migration và invariant không có duplicate/open records. Không sửa checksum migration đã chạy; thay đổi sau này phải thêm V3, V4…
