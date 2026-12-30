# Danh mục file Giai đoạn 5

## Bổ sung sửa JavaFX nhấp nháy

- `student-desktop/.../service/StudentCoordinator.java`: polling/đọc bảng nền dùng cùng queue nhưng không bật busy UI; foreground vẫn tuần tự/chặn double-submit; response cũ không vô hiệu hóa generation mới.
- `student-desktop/.../controller/MainController.java`: incremental rows, giữ selection, skip combo không đổi, query/category revisions, refresh nền không khóa toàn màn hình.
- `student-desktop/src/main/resources/fxml/main.fxml`: spinner ẩn vẫn giữ vị trí layout.
- `student-desktop/.../CoordinatorTest.java`, `JavaFxViewTest.java`:9 regression mới, tổng65 Student test.
- `scripts/TestPhase5.ps1`, `TestFullSystem.ps1` và hai Playwright configs: cổng test loopback riêng, tùy chọn preview để kiểm thử cùng lúc Website dev đang mở; không bỏ command lock Vite.
- Các screenshot phase3/phase4 được E2E lần này chụp lại; log `.tools/phase5-flicker-*`. Không sửa Backend/Applet/Card Agent hoặc dữ liệu development trong vòng sửa UI này.

## Bổ sung sửa pairing401

- Mới: `card-agent/src/main/java/vn/edu/smartcard/agent/PairingFlow.java`, `card-agent/src/test/java/vn/edu/smartcard/agent/PairingFlowTest.java`.
- Sửa: `AgentMain.java` dùng prompt43 ký tự có retry theo input mới; `admin-web/src/features/AgentPanel.tsx` thêm copy/expiry/help; `admin-web/tests/agent-selection.test.tsx` thêm hai ca copy; `scripts/StartCardAgent.ps1` hướng dẫn đúng mã và kiểm tra URL trước hiển thị; CARD_AGENT_SETUP_GUIDE/bug report/test report cập nhật.
- Không sửa Backend pairing service, không thay TTL/quyền/token, không nhập mã thật hoặc đụng dữ liệu card/backend development.

## Bổ sung vòng điều tra INSTALL6985

- Mới: `tools/javacos/InstallJavacosApplet.java`, `InstallJavacosAppletTest.java`; `scripts/InstallJavacosApplet.ps1`, `TestJavacosInstaller.ps1`, `TestJcideIssuer.ps1`; `docs/JAVACOS_INSTALL_DEBUG_REPORT.md`.
- Sửa: `scripts/SetJcideIssuer.ps1` để tìm cả cache và DryRun; `scripts/BuildCap.ps1` để build debug có metadata ra artifact riêng; `scripts/ReportPhase5.ps1` để ghi nguồn evidence và fingerprint tooling mới. README/JAVACOS guide/bug report/test report cập nhật trạng thái.
- Artifact local: `target/cap-debug`, `target/card-classes-debug`, `.tools/javacos-installer`, `.tools/phase5-install-*`. Không sửa private keystore, SDK config/driver hoặc Applet source; CAP release trên disk được rebuild/verify nhưng không LOAD lại package native. Bản vá project thật chỉ DryRun vì JCIDE/runtime đang mở.

Cập nhật native: đã gửi INSTALL có public issuer point trong cùng SCP02/C-MAC và xác minh registry/SELECT/UNISSUED thành công. Dùng mode InstallPublic, chưa mở private keystore. Không LOAD lại package hoặc reset; CAP release trên disk đã rebuild/verify (hash mới trong debug report) nhưng không tải lại vào runtime. `.tools/phase5-native-install-evidence.json` và các log native ghi rõ nguồn chứng cứ. Vòng này chỉ sửa tooling; không sửa Applet/PIN/crypto hoặc ghi hồ sơ sinh viên.

Phân loại theo snapshot đầu phiên, không theo riêng Git HEAD: toàn bộ `student-desktop`, nhiều tài liệu/scripts Giai đoạn4 đã có sẵn nhưng chưa commit. Những phần đó không phải được viết mới toàn bộ trong Giai đoạn5.

## Sửa source/test hiện có

| File | Mục đích |
|---|---|
| `admin-web/src/api/client.ts` | 401 chỉ vô hiệu hóa đúng phiên request |
| `admin-web/src/features/AgentPanel.tsx` | Chẩn đoán Agent/reader/card, loại lựa chọn stale |
| `admin-web/tests/client.test.ts` | Regression response cũ sau session mới |
| `backend/src/main/java/vn/edu/smartcard/backend/dashboard/AdminReadModels.java` | Proof lọc target trước LIMIT |
| `backend/src/test/java/vn/edu/smartcard/backend/IntegrationSupport.java` | Guard schema trước startup/Flyway |
| `backend/src/test/java/vn/edu/smartcard/backend/Phase3ReadModelsTest.java` | Proof giữa101 metadata khác |
| `card-agent/src/main/java/vn/edu/smartcard/agent/CardWorker.java` | Lease quanh prompt, kiểm tra lại identity, keepalive lúc HTTP |
| `card-agent/src/test/java/vn/edu/smartcard/agent/CardWorkerTest.java` | Hai regression lifecycle |
| `student-desktop/src/main/java/vn/edu/smartcard/student/api/BackendApi.java` | Mutation5xx unknown |
| `student-desktop/src/main/java/vn/edu/smartcard/student/service/StudentCoordinator.java` | Cleanup login token trước shutdown revoke |
| `student-desktop/src/main/java/vn/edu/smartcard/student/smartcard/CardConnectionManager.java` | Bound wait trước keepalive |
| `student-desktop/src/main/java/vn/edu/smartcard/student/controller/MainController.java` | Khóa filter busy/giữ reload, sửa lựa chọn borrows |
| `student-desktop/src/main/java/vn/edu/smartcard/student/viewmodel/DisplayRow.java` | Reason/submitted time/proof/return/time estimate |
| `student-desktop/src/test/java/vn/edu/smartcard/student/BackendApiTest.java` | Unknown5xx không retry |
| `student-desktop/src/test/java/vn/edu/smartcard/student/CoordinatorTest.java` | Login muộn sau close |
| `student-desktop/src/test/java/vn/edu/smartcard/student/CardProtocolTest.java` | Slow monitor deadline |
| `student-desktop/src/test/java/vn/edu/smartcard/student/JavaFxViewTest.java` | Controls disabled lúc busy |
| `scripts/LoadProjectEnv.ps1` | Explicit process env ưu tiên hơn dotenv |
| `scripts/TestBackend.ps1` | Guard testURL trước Maven |
| `scripts/PrepareJcideProject.ps1` | OutputDirectory riêng trong workspace |
| `scripts/ReportPhase4.ps1` | Xác minh artifact hash thực tế |
| `README.md` | Hướng dẫn Giai đoạn5 và sửa chỉ dẫn PIN cũ mâu thuẫn |
| `.gitignore` | Không đưa Vite cache sinh ra khi kiểm thử vào commit |

## File mới

- `admin-web/tests/agent-selection.test.tsx`: hai ca Agent empty/offline.
- `student-desktop/src/test/java/vn/edu/smartcard/student/DisplayRowTest.java`: giữ thông tin yêu cầu/phiếu trả.
- `host-tests/src/main/java/vn/edu/smartcard/host/CardDiagnostics.java`: reader metadata, SELECT/status chỉ khi yêu cầu, không PIN/INIT/management mutation.
- `scripts/CheckEnvironment.ps1`: dependency/port/Backend health/CAP metadata.
- `scripts/CheckCardReader.ps1`: liệt kê reader, optional inspect/registry; không tự install.
- `scripts/StartIntegrationBackend.ps1`: Backend18080/schema_test, không reset/tạo Admin.
- `scripts/TestConfiguration.ps1`: regression dotenv precedence, không DB.
- `scripts/TestPhase5.ps1`: tự quản lý process Browser/JavaFX/sharedjCardSim E2E, chỉ schema_test.
- `scripts/ReportPhase5.ps1`: tổng hợp XML/JSON thực tế, source fingerprint và native blocker.
- `docs/PHASE5_ARCHITECTURE.md`.
- `docs/PHASE5_INTEGRATION_PLAN.md`.
- `docs/PHASE5_BUG_REPORT.md`.
- `docs/JAVACOS_INSTALLATION_GUIDE.md`.
- `docs/ISSUER_KEYSTORE_GUIDE.md`.
- `docs/FULL_SYSTEM_STARTUP_GUIDE.md`.
- `docs/FULL_SYSTEM_E2E_GUIDE.md`.
- `docs/PHASE5_SECURITY_TEST_REPORT.md`.
- `docs/PHASE5_TEST_CASES.md`.
- `docs/PHASE5_TEST_REPORT.md`.
- `docs/PHASE5_FILE_MANIFEST.md`.
- `docs/PHASE5_PERFORMANCE_OBSERVATIONS.md`.
- `docs/PHASE6_CHECKLIST.md`.
- `docs/CODE_REVIEW_REPORT.md`: hai trục skill review và trạng thái sau sửa.
- `docs/screenshots/phase5-browser-dashboard.png`, `phase5-browser-history.png`: browser E2E mới. Hai screenshot Giai đoạn3 ban đầu đã được bảo toàn.

## Artifact cập nhật và local-only

Tám `docs/screenshots/phase4-*.png` được E2E JavaFX chụp lại thực tế. CAP/JAR/classes/JUnit/Vitest/Playwright report và `.tools/phase5-*` bị Git ignore; không commit credential/capability/private key/raw trace. `.tools/jcide/EquipmentCard-Phase5` là project nguồn copy có public installation parameter; không phải một card runtime/profile đã được tạo.

Không sửa Applet, KDF, CryptoManager, KeyWrapping, OwnerPIN, AID/APDU, migration/schema hoặc Backend write workflow. Không chạy reset/delete/INIT trên simulator/card hiện tại. Không tự tạo/revoke/reset tài khoản Admin development.
