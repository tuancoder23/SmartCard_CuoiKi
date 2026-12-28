# Kiến trúc Giai đoạn 2

Backend là modular monolith độc lập trong `backend/`, Java21, Spring Boot3.5.16, Spring Security, JPA/Hibernate, Flyway và MySQL8. DTO HTTP không trả Entity. Các package theo nghiệp vụ: auth, student, card, equipment, borrowing, returning, violation, dashboard, audit; common/config/security giữ hạ tầng dùng chung.

```mermaid
flowchart LR
    Admin[React Admin ở giai đoạn sau] --> HTTP[Spring MVC API v1]
    Desktop[JavaFX ở giai đoạn sau] --> HTTP
    Desktop --> Host[CardClient / Host Tool]
    Host --> Card[Applet qua APDU]
    HTTP --> Security[Opaque session / Spring Security]
    Security --> Modules[Student / Card / Borrow / Return / Violation]
    Modules --> JPA[JpaStore + pessimistic locks + versions]
    JPA --> MySQL[(MySQL8 / InnoDB)]
    Flyway[Flyway V1 và V2] --> MySQL
    Scheduler[Reservation / card / issuance expiry] --> Modules
    Card -. chữ ký binary qua Host .-> HTTP
```

Production không phụ thuộc jCardSim hoặc Java Card API. `build-helper` chỉ thêm source Applet/Host vào **test sources** để kiểm chứng ký thật. POM/script/CAP builder Giai đoạn1 được giữ nguyên. Không viết React hoặc JavaFX.

## Interface và transaction

- HTTP dùng DTO record và Bean Validation. `TokenFilter` lấy Actor từ hash opaque token trong DB; không nhận role/student identity từ JSON.
- `AuthService` kiểm tra session, Admin status, Card status/expiry và Student status mỗi request. Nghiệp vụ thay đổi dữ liệu kiểm tra lại trong transaction và khóa card/session/student.
- `TransactionAuthorizer` quản lý registry bất biến, xác minh chữ ký bằng public key đã đăng ký và ràng buộc đúng session/purpose/target. Signature verification không được mock trong bài tích hợp chính.
- Các bước consume challenge, đổi trạng thái thiết bị, tạo phiếu và audit thành công cùng transaction JPA. Nếu nghiệp vụ thất bại, challenge chưa bị consume. Audit từ chối xác thực dùng transaction riêng sau rollback, không chứa payload nhạy cảm.
- `JpaStore` dùng EntityManager, typed query với bind parameters, pessimistic write lock và refresh sau khi lấy khóa; Entity còn có optimistic `row_version`. Điều này tránh quyết định từ đối tượng đã đọc trước khi chờ khóa.

## Đồng thời và ngày nghiệp vụ

Card ID cấp qua atomic UPSERT trên `card_daily_sequences`, kết nối/transaction riêng REQUIRES_NEW. Số đã cấp vẫn được giữ khi transaction phát hành ngoài bị rollback. Ngày dùng `Asia/Ho_Chi_Minh`, không dùng ngày UTC để reset counter. Không dùng SELECT MAX+1.

Thiết bị vật lý được khóa trước khi chuyển AVAILABLE→RESERVED/BORROWED; student được khóa khi kiểm tra tổng số đang mượn/đã giữ chỗ. DB có UNIQUE cho live card/student, open borrow/equipment, request→record và authorization→request. Deadlock/optimistic conflict ngoài các đường đã xử lý trả409 để client retry có kiểm soát; không bỏ khóa hoặc tạo bản ghi trùng.

Scheduler mặc định chạy mỗi60giây, xử lý tối đa100 bản ghi/lần: reservation hết hạn, card hết hạn và issuance TTL. Request vẫn kiểm tra TTL trực tiếp nên không phụ thuộc scheduler đúng một giây. Phí quá hạn được chốt khi nhận trả thực tế, không cộng dồn một khoản phạt mới mỗi lần scheduler chạy.

## Cấu hình và môi trường

MySQL8.0.13 thực tế trên máy chạy cổng8081; cổng3306 là MySQL9.5 và không dùng cho bài kiểm thử MySQL8. Hai schema: `smartcard_equipment_management` và `smartcard_equipment_management_test`. UTC dùng cho Instant/JDBC; giờ Việt Nam dùng sinh mã thẻ. Workbench8.0CE là client quản trị.

Backend bind127.0.0.1 mặc định. Swagger bật trong profiledev, tắt mặc định ngoài dev. Admin bootstrap chỉ từ môi trường hoặc script prompt an toàn. Không có đăng ký User/password, JWT, issuer signing tùy ý hoặc private key của thẻ trong backend.
