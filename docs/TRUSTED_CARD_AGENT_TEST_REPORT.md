# Báo cáo kiểm thử Trusted Card Agent

Ngày kiểm chứng: 30/12/2026. Các phép thử dùng MySQL 8.0.13 tại loopback:8081, schema `_test`; không reset MySQL/JAVACOS hoặc ghi vào thẻ đã phát hành.

## Kết quả regression

| Suite | Baseline gần nhất | Lượt nâng cấp này | Bằng chứng |
|---|---:|---:|---|
| Applet / Host | 75 | 75 PASS | `.tools/trusted-applet-regression.log` |
| Backend | 77 | 89 PASS | `.tools/trusted-backend-all.log` |
| Card Agent | 25 | 35 PASS | `.tools/trusted-agent-tests.log` |
| Student JavaFX | 65 | 65 PASS | `.tools/trusted-javafx-regression.log` |
| Admin Website | 34 | 37 PASS | `.tools/trusted-web-tests.log` |
| Browser / full-system E2E | 2 | 2 PASS | `.tools/trusted-full-system-e2e.log` |
| Tổng test | 278 | 303 PASS | Không cộng các lượt chạy lại trùng test |

Baseline là lượt Giai đoạn 5/sửa giao diện và pairing gần nhất, mới hơn baseline 228 trong prompt. Bản sửa JavaFX chống nhấp nháy vẫn qua đủ 65 test. Website TypeScript/production build PASS. Applet chạy goal `test`: goal `verify` offline thiếu plugin đóng gói gốc, không phải lỗi test.

Backend test goal `test` PASS đủ 89. Đóng gói JAR mặc định từng bị Windows chặn rename vì tiến trình cũ còn giữ JAR. Đã bổ sung profile Maven `launcher`, build PASS tại `backend/target/launcher/equipment-backend-0.2.0-SNAPSHOT.jar`; launcher sử dụng artifact này. Không dừng Backend cũ của người dùng để ép build. Card Agent JAR đã build PASS cùng thư viện DPAPI.

## Các lỗi được tái hiện và sửa

1. **401 ban đầu:** người dùng xác nhận nhập ID Agent 8 ký tự thay mã 43 ký tự. Kiểm thử local rejection, whitespace clipboard, mã sai/hết hạn và nhập lại đã PASS. Không kết luận mọi 401 đều có nguyên nhân này; Backend hiện có error code riêng cho invalid/expired/used/Admin session expired.
2. **Race đăng ký:** hai request cùng mã chỉ cho một request thành công nhưng request còn lại từng trả 409 `ObjectOptimisticLockingFailureException`. Test RED giữ kỳ vọng một 200 và một 401. Sửa bằng refresh hint và khóa hàng sau khi xác thực phiên Admin; test GREEN. Không thay đổi cơ chế khóa chung của các nghiệp vụ khác.
3. **Timestamp challenge:** clock nanosecond bị MySQL DATETIME(6) làm tròn khiến payload dựng lại khác payload đã ký, trả 401. Test RED dùng `NOW + 123456789ns`; sửa canonical hóa hạn challenge tới millisecond trước lưu/ký; test GREEN.

Test Flyway cũ được cập nhật từ 3 lên 5 migration vì bổ sung V4/V5, đồng thời kiểm tra cột phân quyền job thực sự tồn tại. Test contract ReaderView được đối chiếu với OpenAPI mới xuất từ Backend thật. Không xóa test hoặc nới kỳ vọng để che lỗi. Instrumentation chẩn đoán tạm đã gỡ khỏi source.

## Ma trận nghiệm thu bảo mật

| Nội dung | Kết quả / phạm vi |
|---|---|
| Đăng ký đầu tiên qua mã, sai/hết hạn/dùng lại/logout | PASS — Backend + HTTP integration |
| Consume một mã dưới hai request cạnh tranh | PASS — đúng một đăng ký thành công |
| Device proof, sai key, replay, challenge hết hạn, thiết bị lạ | PASS |
| Token hết hạn và xác thực lại | PASS — xem cập nhật thời hạn bên dưới |
| Credential 90 ngày hết hạn / revoke | PASS — ngăn xác thực và claim |
| Device token không thành token Admin | PASS |
| Admin logout: device còn identity, job hết quyền không gửi cho thẻ | PASS |
| Reader vắng / snapshot UNISSUED quá 60 giây | PASS — không cho tạo ISSUE |
| DPAPI CurrentUser thực trên Windows | PASS — round-trip, không plaintext key/password trên file |
| Credential mất, sửa blob, lock cấu hình trùng | PASS — fail closed |
| Agent JVM khởi động lại không pairing | PASS — `TrustedRuntimeTest`, profile/issuer tổng hợp |
| HTTP Backend mất kết nối/restart, backoff/reconnect | PASS — JVM Agent thật với HTTP test server |
| Revoke dừng retry vĩnh viễn và không lộ password/private key trong log | PASS — runtime test |
| Full Backend + Website + Agent AutoStart và restart tiến trình | PASS — Backend/Agent JVM thật, MySQL `_test`, DPAPI và issuer tổng hợp |
| Thẻ JAVACOS đang dùng / phát hành thật / đổi PIN trên đó | NOT_RUN trong lượt này |

`TrustedRuntimeTest` chạy process Java thật và keystore tổng hợp bằng keytool. Mật khẩu test sinh trong RAM, không nằm trong CLI; private key và mật khẩu lưu trong DPAPI. Test HTTP với Backend/MySQL thực kiểm tra đăng ký, reload vault, ký proof, renew, revoke. Không gửi PIN, private key hoặc mật khẩu Issuer tới Backend.

## Launcher và E2E

Kiểm thử mở rộng `scripts/TestTrustedAgentStartup.ps1` **PASS** với cổng 18083/13001, profile `.tools/trusted-startup-local`, tài khoản và issuer tổng hợp, có opt-in chỉ dành cho `_test`. Đã kiểm chứng:

- Backend/Website health check thành công; gọi lại giữ nguyên PID, không tạo bản trùng.
- Đăng ký thiết bị bằng mã dùng một lần và lưu DPAPI thật trên Windows.
- `-AutoStartAgent` chạy Agent ẩn, xác thực và gửi heartbeat tới Backend/MySQL thật.
- Gọi `-AutoStartAgent` lần nữa vẫn giữ đúng ba PID.
- Dừng các tiến trình test rồi khởi động lại Backend và Agent thành PID mới; credential cũ tiếp tục xác thực, không tạo mã hoặc ghép đôi lại.
- Dừng đúng tiến trình sở hữu và giải phóng cổng test. Không thay đổi MySQL service hay simulator.

Bằng chứng: `.tools/trusted-startup-check.log`. Bài nghiệm thu launcher được tính riêng, không cộng các bước con thành test mới trong tổng 303.

Browser E2E và JavaFX/shared-jCardSim E2E đã được chạy lại sau các bản sửa cuối và **PASS 2/2**, gồm hai ca mượn/trả thực qua Backend/MySQL. Không gọi hai Vite preview của cùng dự án đồng thời: Vite command lock sẽ từ chối. Các bài nghiệm thu launcher và E2E chạy tuần tự, không bỏ qua command lock.

## Giới hạn còn lại

- Chưa đăng ký Trusted Agent thật của người dùng hoặc lưu mật khẩu Issuer thật: cần người dùng nhập trong terminal và chủ động gõ YES nếu muốn ghi nhớ. Không dùng mật khẩu từ lịch sử hội thoại để tự cấu hình.
- JAVACOS E2E lần này NOT_RUN để giữ nguyên simulator/Applet/dữ liệu đã có; kiểm thử có ghi thẻ phải có profile test độc lập hoặc thẻ mới được xác nhận phù hợp.
- DPAPI bảo vệ dữ liệu khi lưu, không chống mã độc chạy dưới cùng tài khoản Windows; khóa vẫn có thể tồn tại trong RAM JVM. Không phải HSM/chứng thực phần cứng.
- Một challenge đang hiệu lực cho mỗi thiết bị và giới hạn 12 challenge/phút: không tuyên bố chống hoàn toàn DoS từ phía có thể gọi Backend.
- Snapshot readiness không phát hiện được mọi lần đổi thẻ giữa hai heartbeat; CardWorker kiểm tra lại trực tiếp trước ghi. Không có transaction phân tán MySQL–thẻ.
- Agent chạy ẩn không nhận PIN chủ thẻ; SYNC_PROFILE cần Agent tương tác. Không fallback PIN hoặc tự replay APDU sau lỗi.

Hướng dẫn cấu hình và vận hành: [TRUSTED_CARD_AGENT_USER_GUIDE](TRUSTED_CARD_AGENT_USER_GUIDE.md). Thiết kế/API/migration/sequence diagram: [TRUSTED_CARD_AGENT_DESIGN](TRUSTED_CARD_AGENT_DESIGN.md).

## Cập nhật thời hạn token lên 10 phút

Theo yêu cầu tiếp theo của người dùng, token Trusted Agent được tăng từ 300 lên 600 giây. Token cũ đã cấp giữ hạn cũ; token mới sau khi xác thực lại mới nhận hạn 10 phút. Heartbeat 2 giây, ngưỡng ngoại tuyến 15 giây, hạn job 5 phút, hạn challenge 30 giây và revocation giữ nguyên.

Test ranh giới được chạy RED trước khi sửa: hạn trả về là 03:05 thay vì 03:10. Sau sửa, 19 test thuộc `TrustedAgentTest`, `TrustedAgentHttpTest`, `CardAgentSecurityTest` PASS, gồm token dùng được ở giây 301/599, bị từ chối từ giây 600, xác thực lại, thu hồi và phân quyền. Bằng chứng: `.tools/agent-ten-minute-red.log`, `.tools/agent-ten-minute-tests.log`. Tổng 303 ở trên là lượt nghiệm thu trước cập nhật này, không phải 303 test được chạy lại cho thay đổi thời hạn.

Bước đóng gói lại vào `target/launcher` bị Windows chặn rename JAR vì Backend hiện tại còn giữ file; bằng chứng `.tools/agent-ten-minute-build.log`. Source đã sửa và test PASS nhưng process đang chạy chưa nhận thay đổi. Khi tác vụ thẻ đã kết thúc, dừng Backend/Website bằng launcher sở hữu, rồi chạy `StartAdminSystem.ps1 -Build` để đóng gói và khởi động bản mới.

Log Agent gần nhất báo `ISSUER_PASSWORD_NOT_SAVED`: tiến trình chạy nền thoát vì chưa có mật khẩu được ghi nhớ. Trường hợp này dùng `StartCardAgent.ps1 -Trusted` ở terminal và nhập mật khẩu; tăng thời hạn không thay thế bước cấu hình mật khẩu. Không tự lưu mật khẩu hoặc thay credential của người dùng.
