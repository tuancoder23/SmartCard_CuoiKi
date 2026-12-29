# Báo cáo Giai đoạn 3

Tổng hợp tự động lúc 2026-12-28T14:33:50.100Z từ JUnit XML, Vitest JSON và Playwright JSON. Không bao gồm nghiệm thu phần cứng.

## 1. Kiến trúc
React Admin → Backend/MySQL8; Agent Java21 outbound polling → PCSC/Applet. Core mật mã giữ nguyên; PIN policy là delta nhỏ. Xem PHASE3_ARCHITECTURE.md.

## 2. Công nghệ và phiên bản

| Thành phần | Phiên bản |
|---|---|
| react | 19.3.1 |
| react-dom | 19.3.1 |
| antd | 6.7.5 |
| react-router-dom | 7.18.8 |
| @tanstack/react-query | 5.109.0 |
| recharts | 3.11.3 |
| vite | 8.4.6 |
| typescript | 7.1.2 |
| vitest | 5.1.2 |
| @playwright/test | 1.66.1 |
| jsdom | 29.1.1 |

Java21.0.9, Node24.12.0, Maven theo môi trường hiện có; Spring Boot3.5.16/MySQL8.0.13. Agent Jackson2.21.4 cùng Backend. CAP vẫn SDK3.0.4/JDK8, build/verify PASS. Lockfile được giữ.

## 3. File mới
Xem PHASE3_FILE_MANIFEST.md: danh sách sinh từ Git, gồm source, script, docs và screenshot. Không liệt kê node_modules/target/credential/log bị ignore.

## 4. File chỉnh sửa
Manifest liệt kê riêng file tracked đã đổi. Không xóa test cũ; MySqlContextTest kỳ vọng3 migration vì V3 thêm hai bảng Agent. Fixture/HostTool đổi initial PIN theo chính sách mới. Thêm PCSC exclusive và mở reader theo tên để tránh race thứ tự reader.

## 5. Màn hình Admin
Tổng quan; Sinh viên/ảnh/chi tiết; Smart Card/wizard; Danh mục; Thiết bị; Yêu cầu mượn; Bàn giao; Trả; Vi phạm/bồi thường; Lịch sử; Audit; Cài đặt. Giao diện tiếng Việt, auth memory, pagination/filter/server state.

## 6. API tích hợp
OpenAPI hiện hành có **86 operations**; snapshot tại OPENAPI_PHASE3.json. Client DTO được kiểm tra với schema export thực tế. Không giả API hoặc mock production.

## 7. API bổ sung
Agent pairing/heartbeat/jobs/receipt history; các Admin view có join/search/filter/pagination; overview; metadata proof VERIFIED; đọc/sửa danh mục theo id. V1/V2 giữ nguyên; V3 thêm card_agents/card_agent_jobs. Chi tiết CARD_AGENT_API_SPECIFICATION.md.

## 8. Cơ chế Agent
Tái sử dụng CardClient/PhotoTool; một connection mỗi job, không tự reconnect ghi; PCSC exclusive. PIN default123456, không random initial. Metadata receipt trước profile/photo. Không raw APDU hoặc arbitrary signing route. Simulator chỉ test source.

## 9. Bảo mật Agent
Pairing một lần120s, Agent token<=30phút gắn Admin session, nonce job/deadline5phút, requestId idempotency, fingerprint/card context, revoke session. PKCS12 hiện có/password kín. Holder PIN chỉ nhập cục bộ. Không HTTP listener production nên Origin/CORS localhost là N/A; test fixture có Host/secret/loopback guard.

## 10. Quy trình phát hành
Hồ sơ/ảnh → Agent/reader → Backend session/ID/snapshot → authenticated INIT/default PIN/khóa riêng → ghi profile/photo/finalize → đăng ký SPKI/pending proof → sinh viên đổi PIN/reverify/challenge signature. Reconcile cùng phiên/fingerprint, không tự erase/resume chip ISSUING. CARD_ISSUANCE_UI_FLOW.md.

## 11. Screenshot thực tế
Ảnh từ browser E2E với schema test chứa dữ liệu kiểm thử tích lũy; các số là database thật của test, không số liệu production giả lập.

![Tổng quan](screenshots/phase3-dashboard.png)

![Lịch sử](screenshots/phase3-history.png)

## 12. Cách chạy hệ thống
StartAdminSystem.ps1 cho Backend/Website; StartCardAgent.ps1 trong terminal riêng để nhập kín PKCS12/PIN; StopAdminSystem.ps1 chỉ dừng process được ghi nhận. TestAdminSystem.ps1 đã xác nhận start/health/auth/stop và MySQL giữ nguyên. Database chính thực tế MySQL8.0.13, V3, 18 bảng nghiệp vụ + Flyway, **0 Admin**: cần chạy StartBackend.ps1 -BootstrapAdmin để tự chọn username/password kín trước lần đăng nhập chính thức. Không reset MySQL hoặc password. Hướng dẫn lệnh đầy đủ ADMIN_WEB_USER_GUIDE.md.

## 13. Thao tác Admin
Tạo sinh viên/ảnh, phát hành từ hồ sơ, kiểm tra pending/ACTIVE; quản lý thiết bị; duyệt giữ chỗ; chỉ handover/return khi có fresh proof; trả ngoại lệ có lý do; phí chính thức Backend; audit/settings. Không mật khẩu sinh viên, không reset PIN.

## 14–17. Kết quả kiểm thử

| Nhóm | Tổng | PASS | FAIL | SKIP |
|---|---:|---:|---:|---:|
| Applet / Host / jCardSim (65 cũ + 10 mới) | 75 | 75 | 0 | 0 |
| Backend / MySQL8 (59 cũ + 12 mới) | 71 | 71 | 0 | 0 |
| Card Agent / Applet jCardSim | 18 | 18 | 0 | 0 |
| Frontend unit + OpenAPI contract | 29 | 29 | 0 | 0 |
| Browser E2E / Backend thật / Applet thật | 1 | 1 | 0 | 0 |

Nguồn: target/surefire-reports; backend/target/surefire-reports; card-agent/target/surefire-reports; admin-web/reports/unit.json; admin-web/test-results/results.json. Browser E2E thực hiện đủ login, student/photo, Agent issuance, first PIN change/reverify, real RSA login/tx proof, ACTIVE, equipment, borrow/approval/handover/return damage/settlement/history/logout. Source actual Applet, không mock chữ ký chính.

## 18. Tổng kết quả
**194 PASS / 0 FAIL / 0 SKIP** trong các nhóm tự động ở trên. React typecheck và production build PASS; Agent/Backend JAR package PASS; CAP build/verify PASS. Không cộng hạng mục phần cứng NOT_RUN vào PASS hoặc số SKIP của JUnit.

## 19. Giới hạn còn lại
JAVACOS runtime và thẻ vật lý: **NOT_RUN**, cần reader/thẻ/issuer thực để kiểm tra độ trễ KDF, bộ nhớ, mất nguồn/atomic. PCSC compile/integration seam được kiểm tra bằng simulator nhưng exclusive trên driver thật chưa nghiệm thu. Chưa có JavaFX sinh viên (Giai đoạn4); dùng harness chỉ trong test. Production cần TLS/reverse proxy/tài khoản DB tối thiểu quyền và bảo vệ workstation. PIN default công khai có rủi ro kích hoạt trước chủ thẻ, không tương đương PIN tạm ngẫu nhiên. Chip ISSUING mất RAM chưa có safe auto-resume; thiếu Backend fingerprint cần kiểm tra biên nhận thủ công. Bundle Ant Design có cảnh báo chunk lớn khi build; build thành công nhưng cần đánh giá tải production theo mạng thực tế.

## 20. Interface Giai đoạn 4
PHASE4_INTERFACES.md mô tả default PIN/first change, LOGIN challenge, từng purpose/target transaction, authorize proof, card removal/logout và read APIs. Không mở rộng JavaFX trong đợt này.

## Artifact SHA256

| Artifact | SHA256 |
|---|---|
| target/cap/vn/edu/smartcard/javacard/smartcard.cap | 2aee4c84f48b71203033a8f119a7ff14c7f346f0dd13918fc11a442b895c3ac2 |
| backend/target/equipment-backend-0.2.0-SNAPSHOT.jar | f2fa5c8236ad0097989cf9277b2c68d6e3d3c24af50e5305fdec9df61e973b7d |
| card-agent/target/card-agent-0.3.0-SNAPSHOT.jar | c20e2e555d6b35ca7cf0ee91fbbd4ba332453895b673871597e1362a881162ed |
| admin-web/package-lock.json | 08ec3363864af233b97383484004869b8c098f214e52a9f7002a820a6c24a163 |
