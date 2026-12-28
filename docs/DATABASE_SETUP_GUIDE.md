# Thiết lập MySQL và Workbench

## Môi trường đã xác minh

Máy hiện tại có MySQL8.0.13 cổng **8081** và MySQL9.5 cổng3306. Giai đoạn2 đã tạo hai schema riêng trên MySQL8: `smartcard_equipment_management` và `smartcard_equipment_management_test`. Không reset root, không DROP, không sửa database khác. Credential đang có trong môi trường được dùng để kiểm chứng; không chép giá trị vào tài liệu/Git.

## Workbench8.0CE

Tạo MySQL Connection với Hostname127.0.0.1, Port8081, Username là tài khoản được cấp. Nhập password tại dialog/Windows credential vault của Workbench. Test Connection; kiểm tra `SELECT VERSION(),@@port` phải đúng8.x/8081. Mở file `database/create_database.sql` nếu cài trên máy mới. Sau lần chạy Backend, Refresh Schemas để xem bảng và `flyway_schema_history`.

Trong Administration → Users and Privileges, tạo `smartcard_app` và `smartcard_migrator`, nhập mật khẩu mạnh tại máy, hạn chế hostlocalhost hoặc đúng máy ứng dụng. Chạy `database/grants.sql`: app chỉ SELECT/INSERT/UPDATE/DELETE; migrator thêm CREATE/ALTER/INDEX/REFERENCES trong schema dự án. Không cấp quyền toàn server/DROP. Tài khoản test chỉ cần quyền trên schema `_test` của riêng nó.

## Biến môi trường

Copy `.env.example` thành `.env` rồi nhập thông tin cục bộ; `.env` đã được gitignore. Không gửi file này qua chat hoặc commit. `scripts/LoadProjectEnv.ps1` chỉ parse key=value, không thực thi nội dung; bỏ dòng comment/giá trị trống và không in secret.

- DB_HOST, DB_PORT=8081, DB_NAME, DB_USERNAME, DB_PASSWORD.
- DB_MIGRATION_USERNAME/PASSWORD nếu tách tài khoản Flyway; thiếu thì dùng datasource account ở development.
- ADMIN_USERNAME và ADMIN_INITIAL_PASSWORD: chỉ dùng bootstrap khi chưa có Admin. Password12..72 byte UTF8, không có giá trị mặc định.
- SERVER_ADDRESS mặc định127.0.0.1, SERVER_PORT8080; SPRING_PROFILES_ACTIVE=dev bật Swagger.
- DB_TEST_URL trỏ **schema riêng có hậu tố `_test`**, không trỏ schema đang dùng thực tế.

Spring Boot không tự đọc `.env`; script của dự án nạp nó trước khi gọi Maven/Java. Nếu chạy Java trực tiếp, export biến môi trường trong terminal. Production có thể dùng `SPRING_DATASOURCE_URL` để cấu hình TLS JDBC và kết nối thực tế; không tắt TLS trên kết nối ra ngoài máy.

## Build, chạy và bootstrap Admin

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestBackend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/StartBackend.ps1 -BootstrapAdmin
```

`-BootstrapAdmin` hỏi username/password qua terminal nếu chưa có trong môi trường; password input được che. Không truyền password trong command line. BCrypt hash được lưu trong admin_users. Khi đã có Admin, startup không ghi đè password. Gỡ ADMIN_INITIAL_PASSWORD khỏi môi trường/file secret sau bootstrap. Không có tài khoản Spring Security mặc định và không có endpoint đăng ký công khai.

JAR chạy độc lập: `backend/target/equipment-backend-0.2.0-SNAPSHOT.jar`. Swagger: `http://127.0.0.1:8080/swagger-ui/index.html`; OpenAPI: `/v3/api-docs`. Dừng foreground bằng Ctrl+C. `StartBackend.ps1 -Build` chỉ build nhanh bỏ test; dùng TestBackend để nghiệm thu đầy đủ.

Nếu thiếu credential MySQL, script dừng rõ ràng. Nếu thiếu Admin bootstrap, Backend có thể khởi động để migrate/read Swagger nhưng không tự tạo password. Việc này khác với đăng nhập thành công bằng một tài khoản đã được cấp.

## Dữ liệu mẫu, kiểm tra và backup

`database/dev_sample.sql` chỉ là danh mục/thiết bị giả cho development, chạy thủ công tùy chọn. Không tạo Student thật, key, PIN hoặc password. `database/verify_database.sql` kiểm tra schema/invariant mà không SELECT dữ liệu xác thực.

Backup cần mã hóa, quyền đọc hạn chế, retention policy và thử phục hồi trên schema khác. Không đưa dump chứa BLOB hồ sơ/ảnh, session hash hoặc thông tin sinh viên lên Git. Môi trường thật cần TLS HTTP/JDBC, tài khoản quyền tối thiểu và kiểm thử lại trên bản MySQL đích được đơn vị triển khai quản lý. HTTPS không tạo secure messaging cho đường APDU.
