# Danh sách file Giai đoạn 4

Tạo: 2026-12-29 11:54:54 +07:00

## File sửa

| Đường dẫn |
|---|
| `README.md` |
| `docs/PHASE4_INTERFACES.md` |
| `host-tests/src/main/java/vn/edu/smartcard/host/CardClient.java` |

## File mới

| Đường dẫn |
|---|
| `admin-web/playwright.phase4.config.ts` |
| `admin-web/tests/phase4/full-system.spec.ts` |
| `backend/src/main/java/vn/edu/smartcard/backend/student/StudentReadModels.java` |
| `backend/src/test/java/vn/edu/smartcard/backend/StudentReadModelsTest.java` |
| `backend/src/test/java/vn/edu/smartcard/backend/StudentSystemFixture.java` |
| `docs/OPENAPI_PHASE4.json` |
| `docs/PHASE4_ARCHITECTURE.md` |
| `docs/PHASE4_FILE_MANIFEST.md` |
| `docs/PHASE4_SECURITY_DESIGN.md` |
| `docs/PHASE4_TEST_REPORT.md` |
| `docs/PHASE5_INTERFACES.md` |
| `docs/screenshots/phase4-admin-dashboard.png` |
| `docs/screenshots/phase4-admin-history.png` |
| `docs/screenshots/phase4-card-removed.png` |
| `docs/screenshots/phase4-dashboard.png` |
| `docs/screenshots/phase4-first-change.png` |
| `docs/screenshots/phase4-history.png` |
| `docs/screenshots/phase4-profile.png` |
| `docs/screenshots/phase4-violations.png` |
| `docs/STUDENT_APP_SETUP_GUIDE.md` |
| `docs/STUDENT_APP_USER_GUIDE.md` |
| `docs/STUDENT_AUTHENTICATION_FLOW.md` |
| `docs/STUDENT_CARD_CONNECTION.md` |
| `docs/STUDENT_TRANSACTION_FLOW.md` |
| `scripts/BuildStudentApp.ps1` |
| `scripts/ReportPhase4.ps1` |
| `scripts/StartStudentApp.ps1` |
| `scripts/StartStudentFixture.ps1` |
| `scripts/StartStudentUiFixture.ps1` |
| `scripts/TestFullSystem.ps1` |
| `scripts/TestStudentApp.ps1` |
| `student-desktop/pom.xml` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/api/BackendApi.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/app/StudentApplication.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/app/StudentLauncher.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/auth/Pin6.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/config/StudentConfig.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/controller/BorrowDialogController.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/controller/MainController.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/controller/TransactionDialogController.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/dto/ApiDtos.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/model/CardProfile.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/model/StudentFailure.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/service/StudentCoordinator.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/session/SessionManager.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/smartcard/CardConnectionManager.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/smartcard/CardProtocol.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/smartcard/CardReaders.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/smartcard/ProfileTlv.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/util/Workers.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/viewmodel/DisplayRow.java` |
| `student-desktop/src/main/java/vn/edu/smartcard/student/viewmodel/Labels.java` |
| `student-desktop/src/main/resources/css/student.css` |
| `student-desktop/src/main/resources/fxml/borrow-dialog.fxml` |
| `student-desktop/src/main/resources/fxml/main.fxml` |
| `student-desktop/src/main/resources/fxml/transaction-dialog.fxml` |
| `student-desktop/src/test/java/vn/edu/smartcard/student/BackendApiTest.java` |
| `student-desktop/src/test/java/vn/edu/smartcard/student/CardProtocolTest.java` |
| `student-desktop/src/test/java/vn/edu/smartcard/student/CoordinatorTest.java` |
| `student-desktop/src/test/java/vn/edu/smartcard/student/JavaFxViewTest.java` |
| `student-desktop/src/test/java/vn/edu/smartcard/student/OpenApiContractTest.java` |
| `student-desktop/src/test/java/vn/edu/smartcard/student/Pin6Test.java` |
| `student-desktop/src/test/java/vn/edu/smartcard/student/RemoteTestReaders.java` |
| `student-desktop/src/test/java/vn/edu/smartcard/student/StudentUiFixtureMain.java` |
| `student-desktop/src/test/java/vn/edu/smartcard/student/TestDevice.java` |
| `student-desktop/src/test/resources/avatar.png` |

## Phạm vi và dữ liệu sinh tự động

Module JavaFX tách biệt; Backend chỉ thêm read model và test. CardClient chỉ đổi visibility constructor vòng đời transport; không sửa Applet hoặc cơ chế mật mã. Không sửa Backend write workflow, schema, JDK8, BuildCap hoặc production Admin Website.

`target`, `.tools`, `node_modules`, frontend build/report và credential test không commit. Ảnh Phase4 là bằng chứng UI trên dữ liệu tổng hợp; ảnh Phase3 đã commit được giữ nguyên. Binary avatar.png chỉ là dữ liệu tổng hợp trong test resources.

Các tệp trong test source (fixture/remote transport/issuer test key/simulator) không có trong artifact production. [Báo cáo và bằng chứng](PHASE4_TEST_REPORT.md).