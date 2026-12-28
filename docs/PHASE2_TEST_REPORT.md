# Báo cáo bàn giao Giai đoạn 2

Ngày28/12/2026. Phạm vi phát triển Backend API trên MySQL thật và jCardSim, theo ủy quyền tiếp tục khi các mục nghiệm thu chip của Giai đoạn1 còn chờ. Không triển khai React/JavaFX.

## 1. Hiện trạng và thay đổi

Baseline trước triển khai: source Applet/Host Giai đoạn1, 65/65 test, CAP target3.0.4. Đã đọc APDU implementation, issuer INSTALL, profile/TLV và các tài liệu giai đoạn trước. Workspace hiện có Git; baseline sạch trước khi thêm backend.

Thêm backend độc lập, không viết lại Applet, không đổi AID/CLA/INS/binary contract, không sửa root POM hoặc `BuildCap.ps1`. Các file có sẵn sửa là README và `.gitignore`; danh sách chi tiết ở [PHASE2_FILE_MANIFEST.md](PHASE2_FILE_MANIFEST.md). Không có issuer key mới trong production authentication path.

## 2. Công nghệ thực tế

| Thành phần | Phiên bản |
|---|---|
| Backend Java | JDK21.0.9 |
| Spring Boot | 3.5.16 |
| Spring Security | 6.5.11 |
| Hibernate | 6.6.53.Final |
| Flyway | 11.7.2, flyway-mysql |
| MySQL Server kiểm thử | 8.0.13, port8081 |
| MySQL JDBC Connector/J | 9.7.0, đã chạy với server8.0.13 |
| springdoc-openapi | 2.10.3 |
| JUnit Jupiter backend | 5.12.2 |
| Mockito dependency từ Spring Boot Test | 5.17.0; verifier chính không mock |
| jCardSim | 3.0.5.11, chỉ test scope |

Các bản dependency được đối chiếu Maven Central và BOM đã resolve, không chỉ dự kiến trong kế hoạch. Root Giai đoạn1 vẫn dùng compiler/test version cũ; không đổi JDK8 hoặc SDK3.0.4.

## 3. Database và API

Flyway tạo16bảng nghiệp vụ/hạ tầng và bảng history: admin_users, students, smart_cards, card_daily_sequences, card_issuance_sessions, auth_challenges, auth_sessions, equipment_categories, equipment, borrow_requests, borrow_records, return_requests, violations, audit_logs, system_settings, auth_login_limits. V2 thêm snapshot issuance. Cả schema development và `_test` được migrate, Hibernate validate thành công.

MySQL8 thực tế dùng8081, không dùng MySQL9.5 cổng3306. Đã kiểm tra FK/UNIQUE/generated columns, counter concurrent/chuyển ngày và rollback. Không dùng H2 rồi suy luận hành vi MySQL. Workbench cấu hình chi tiết tại [DATABASE_SETUP_GUIDE.md](DATABASE_SETUP_GUIDE.md).

OpenAPI xuất61operations thực tế, gồm Auth, Student/photo, Issuance/lifecycle/sync, Equipment/category, Borrow/approval/handover, Return/exceptional return, Violation/settlement, Dashboard/audit/settings. Xem [REST_API_SPECIFICATION.md](REST_API_SPECIFICATION.md), [JSON OpenAPI](OPENAPI_PHASE2.json) và danh sách tự động trong báo cáo kết quả.

## 4. Kiểm thử và bằng chứng

Nguồn số liệu là JUnit XML; chi tiết từng ca, phân loại và hash artifact nằm ở [PHASE2_RESULTS_GENERATED.md](PHASE2_RESULTS_GENERATED.md). Không tạo test SKIP rỗng và không cộng mục chưa chạy vào PASS.

Kết quả bàn giao: **59/59 test backend PASS** (4unit,55integration trên MySQL8) và **65/65 regression Giai đoạn1 PASS**. Tổng124ca thành công,0FAIL/ERROR,0SKIP. Các ca jCardSim là tập con của integration MySQL, không cộng thêm lần nữa.

- Unit: binary encoding LOGIN/transaction UUID, loại public key sai, làm tròn ngày quá hạn tới phần nhỏ hơn1ms.
- Spring Boot/MySQL: Flyway/validate, FK/UNIQUE, Student/card lifecycle, session/role/expiry/revocation, snapshot/public key immutable, limits, fee/history, scheduler expiry.
- Concurrency MySQL:32sequence request đồng thời, hai approval cùng thiết bị, hai login proof, cùng transaction proof, concurrent Admin login bucket, rollback không consume.
- jCardSim integration: issuer INSTALL, cá nhân hóa bằng CardClient, đổi PIN thật, RSA signature thật cho login/request/handover/return, backend verify thật. Không chỉ mock một boolean verifier.
- Regression: toàn bộ65test Giai đoạn1 được chạy lại trước và sau triển khai.
- HTTP JAR: backend khởi động, Flyway migrate database development, Swagger200, OpenAPI200, anonymous protected request401; production JAR không chứa jCardSim/Applet/Host test classes.

Các lỗi đã được phát hiện và sửa trong chu kỳ: ánh xạ LONGBLOB/validate, sequence deadlock do INSERT IGNORE nâng cấp khóa, stale entity sau chờ lock, Swagger gộp DTO trùng tên, giới hạn ngày mượn tính từ actual handover, làm tròn phí fractional day, HTTP input/resource errors. Các test liên quan đã PASS sau sửa. Windows khóa JAR khi server đang chạy đã được xử lý bằng dừng đúng tiến trình kiểm chứng trước khi package, không bỏ qua test.

## 5. Chạy, tạo Admin và kiểm thử API

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestBackend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test.ps1 -Offline
py scripts/WritePhase2Report.py
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/StartBackend.ps1 -BootstrapAdmin
```

Cấu hình `.env` hoặc process env từ `.env.example`; không có secret thực tế trong Git. Admin chưa tự tạo trong schema development vì môi trường không có ADMIN_USERNAME/ADMIN_INITIAL_PASSWORD. Script bootstrap tại máy sẽ hỏi thông tin qua terminal khi người dùng chạy; password không có default và không in log. Tài khoản Admin của integration test chỉ nằm trong schema `_test`, password ngẫu nhiên trong test process, không đưa vào JAR/production.

Sau khi chạy, mở Swagger, login Admin đã bootstrap, Authorize bằng token. Luồng chữ ký chính có thể chạy qua `SmartCardEndToEndTest`; không gửi PIN tới backend. Tiến trình HTTP dùng kiểm chứng được quản lý riêng và dừng sau khi lấy bằng chứng, để không chiếm8080 khi người dùng bắt đầu cấu hình.

## 6. Giới hạn và mức nghiệm thu

Backend đạt kiểm thử phát triển trong phạm vi API/MySQL/jCardSim được ghi nhận. Các mục JAVACOS, thẻ vật lý, memory/KDF chip, mất nguồn và APDU secure messaging **chưa nghiệm thu**, không chuyển thành PASS trong báo cáo này. Hệ thống chưa được công bố production-ready.

Trust nguồn phát hành là Admin workstation/keystore, không có hardware attestation. Remote lifecycle là Backend state; chip cần kết nối và lệnh issuer riêng để đổi state vật lý. Profile sync cần holder unlock đúng Applet contract. Quên PIN/cấp lại dùng revoke + card/key mới, giữ student/history, không reset PIN giả.

Các bước vận hành tiếp: cấu hình Admin thật, runtime DB account quyền tối thiểu, TLS/backup/retention, nghiệm thu card đích; sau đó dùng [PHASE3_INTERFACES.md](PHASE3_INTERFACES.md) để triển khai UI và tích hợp reader. Không mở rộng sang UI trong đợt bàn giao này.
