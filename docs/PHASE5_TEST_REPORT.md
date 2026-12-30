# Cập nhật native mới nhất

PASS: SCP02/C_MAC INSTALL9000, registry instance, SELECT9000, UNISSUED

Đã kiểm tra log native thực tế và đối chiếu hash evidence. Khi trạng thái là PASS: package đã có trước, không LOAD lại/DELETE/reset/INIT/PIN; issuer private-key authentication/phát hành/JavaFX E2E native chưa chạy. Native INSTALL là nhóm evidence riêng, không cộng vào tổng JUnit/Vitest bên dưới. Các đoạn CARD_NOT_PRESENT/UNKNOWN ở snapshot điều tra cũ không còn là kết quả cuối của INSTALL. Xem JAVACOS_INSTALL_DEBUG_REPORT.md để có đầy đủ APDU và giới hạn provenance.

# Báo cáo kiểm thử Giai đoạn 5

Ngày tổng hợp: 2026-12-30T11:05:29.4873630+07:00. HEAD: `a6a578f19e8cdf534f6d4370f5794026f56d846b`; working tree có thay đổi chưa commit.

Fingerprint source/test/script hiện tại: `BAB7CD1352621A377B0B71CCA7ACBDA7B5ADA49BA2D8C301B24BE57318D20962`. Hash này xác định snapshot lúc tổng hợp; không tự chứng minh test vừa chạy nếu người vận hành thay source rồi dùng lại XML cũ. Chỉ tạo báo cáo sau toàn bộ lệnh regression và E2E trong startup guide.

## Baseline và hiện trạng Giai đoạn 4

Đầu phiên đã chạy lại:75 Applet/Host,76 Backend,18 Agent,29 frontend,50 Student =248 PASS; browser/full-system được chạy lại ở bước E2E sau sửa. Báo cáo249 test Giai đoạn4 là snapshot trước test keepalive bổ sung, không lấy làm tổng hiện tại. JavaFX đã có toàn bộ navigation, first change, RSA login, profile/photo từ chip, bốn purpose, logout/removal. Demo native trước đó dừng ở borrow, không được coi hoàn tất.

## Kết quả cuối tự động

| Nhóm | Tổng | PASS | FAIL/ERROR | SKIP |
|---|---:|---:|---:|---:|
| Applet / Host | 75 | 75 | 0 | 0 |
| Backend / MySQL test | 77 | 77 | 0 | 0 |
| Card Agent | 25 | 25 | 0 | 0 |
| Frontend | 34 | 34 | 0 | 0 |
| JavaFX / card / HTTP / TestFX | 65 | 65 | 0 | 0 |
| Browser Phase3 | 1 | 1 | 0 | 0 |
| Admin + JavaFX shared Applet E2E | 1 | 1 | 0 | 0 |
| **Tổng không đếm trùng** | **278** | **278** | **0** | **0** |

Guard cấu hình/schema và stale artifact được kiểm tra riêng, không cộng vào số trên. CAP build/verify PASS, SHA256:
`AD44C857C7B89AFD612D01D4C3C4C8F02048BB49D9A441480E1E2A92DF9ED36D`.

## Bằng chứng và phạm vi

- `.tools/phase5-baseline-*`, `phase5-final-*`, `phase5-e2e.log`, `phase5-cap.log`, `phase5-evidence.json`; raw test output bị Git ignore. JUnit trong từng target/surefire-reports; frontend reports/unit.json; browser test-results/results.json; full-system reports/phase4-e2e.json.
- Browser Phase3 hoàn thành một luồng ký mượn/trả. Full-system hoàn thành phát hành Admin, kích hoạt JavaFX, đọc chip và bốn purpose đến xác nhận trả với một Applet jCardSim dùng chung. Screenshot actual nằm docs/screenshots/phase4-*.png; không chứa PIN/token.
- Runner đóng đúng process Java/node do nó tạo; các port test đã nhả. Không dừng MySQL hoặc runtime của người dùng.
- Thời lượng gần nhất của E2E được đọc từ JSON Playwright; đây là thời gian toàn ca JVM/browser/UI, không phải latency APDU hoặc hiệu năng chip.

## JAVACOS / GlobalPlatform / thẻ vật lý

- JAVACOS Virtual Contact Reader0 và Contactless Reader1 hiện diện nhưng present=false. GlobalPlatformPro --list trên Contact trả Card not present. Chưa có registry/ATR/card state/issuer runtime trong phiên này.
- Chưa xác định đầy đủ nguyên nhân Download6985; INSTALL C900 sai contract65byte đã được xác nhận, nhưng chưa chứng minh là nguyên nhân duy nhất của6985.
- Có keystore hiện có, public cert/raw point khớp65byte; không tạo issuer mới hoặc mở private key trong phiên này.
- Đã tạo project `.tools/jcide/EquipmentCard-Phase5/EquipmentCard.jcproj`, đủ7source và parameter; chưa tạo/xác minh storage runtime profile riêng. Không Run/reset/xóa/ghi đè card cũ.
- Registry/GP authentication/INSTALL/issuer native/pairing/issue/login/borrow-return native: **BLOCKED**. Physical card, power-cut, primitive compatibility/resource/latency: **NOT_RUN**. Không cộng vào PASS tự động.
- App-image package smoke mới sau sửa: **NOT_RUN**; report guard đã từ chối metadata/hash cũ. Build Maven/TypeScript và CAP không thay bằng chứng packaging mới.

## Kết luận nghiệm thu

Các regression và E2E phát triển đã có kết quả thực tế ở bảng trên. Giai đoạn5 chưa đạt nghiệm thu tích hợp đầy đủ khi các blocker JAVACOS còn mở. Xem PHASE5_BUG_REPORT.md, PHASE5_SECURITY_TEST_REPORT.md, FULL_SYSTEM_STARTUP_GUIDE.md, FULL_SYSTEM_E2E_GUIDE.md và PHASE6_CHECKLIST.md. Không tuyên bố production-ready.

## Quan sát hiệu năng

Xem [số đo JVM đơn lẻ và giới hạn](PHASE5_PERFORMANCE_OBSERVATIONS.md). Có thời gian issue/connect/VERIFY/changePIN/sign/read trên card synthetic jCardSim; chưa có metric JAVACOS hoặc thẻ vật lý. Không lấy số JVM làm hiệu năng chip. Screenshot browser mới: docs/screenshots/phase5-browser-dashboard.png và phase5-browser-history.png; ảnh Giai đoạn3 ban đầu được bảo toàn.

## Cập nhật điều tra INSTALL6985 sau log mới

Xem [bằng chứng hiện tại](JAVACOS_INSTALL_DEBUG_REPORT.md). Package đã xuất hiện theo log native người dùng cung cấp; instance vắng. Script cũ bỏ sót cached debug project đã được sửa và kiểm thử; CAP debug riêng có Debug.cap, không nạp đè package hiện tại. Công cụ provisioning mới có Plan/Inspect/Install,18 check encoder/allowlist offline PASS;1 check đồng bộ project/cache PASS, không cộng vào JUnit. Inspect vẫn dừng phase=READER CARD_NOT_PRESENT kể cả sau người dùng nhả APDU Tool; chưa gửi INSTALL native hoặc mở private keystore.

Vòng điều tra INSTALL chạy lại75 Applet/Host +77 Backend +20 Agent +56 Student =228 PASS.32 frontend và2 E2E trong bảng tổng là evidence PASS của vòng Giai đoạn5 trước đó, chưa chạy lại trong vòng điều tra INSTALL; không đếm chúng như test vừa chạy. Source ứng dụng không thay đổi trong vòng tooling này. Primitive/exception/install-entry trên JAVACOS còn UNKNOWN/NOT_RUN; chưa công bố FIX6985. Các đoạn snapshot baseline phía trên cần được đọc cùng cập nhật mới này.

## Sửa pairing HTTP401 do nhầm ID/mã

Người dùng xác nhận đã nhập ID Agent8 ký tự thay mã43. Backend từ chối đúng contract; không thay TTL/one-time/Admin-session binding. Website thêm copy mã đúng và kiểm tra expiry, Agent validate tại chỗ/trim/wipe/input mới sau401. Vòng sửa này chạy25 Agent và34 frontend/build PASS; các nhóm khác trong bảng là evidence các vòng đã ghi trước, không phải toàn bộ vừa chạy lại. Pairing phiên thật cần người dùng tạo mã mới và nhập kín tại terminal; chưa tuyên bố đã kết nối phiên thật. Xem CARD_AGENT_SETUP_GUIDE.md.

## Sửa JavaFX nhấp nháy khi polling

Vòng UI mới chạy65 Student tests và2 E2E PASS, không FAIL/SKIP; frontend typecheck PASS. Các nhóm khác trong bảng là evidence các vòng đã ghi trước, không phải toàn bộ vừa rerun. Đã tái hiện5 lỗi bằng test RED trước sửa: busy nền làm dim/disable toàn UI, setAll rows/combo dù dữ liệu không đổi, spinner managed gây dịch layout. Sửa read nền/cập nhật incremental, giữ selection/query revision, queue hữu hạn và generation/TTL/removal guards. Test mới xác nhận foreground không bị drop khi poll đang chờ,401 hiện tại vẫn logout và401 cũ không phá connection mới. E2E sử dụng preview13000/Backend18080/schema_test + cùng jCardSim, không chạm Website3000 hoặc simulator đang dùng. JAR mới đã build, cần đóng/mở lại JavaFX cũ. Log .tools/phase5-flicker-red.log, phase5-flicker-full.log, phase5-flicker-e2e.log.