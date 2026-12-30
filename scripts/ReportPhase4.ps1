param()
$ErrorActionPreference='Stop'
$projectRoot=Split-Path -Parent $PSScriptRoot
function Read-JUnitGroup([string]$Name,[string]$RelativePath){
 $files=@(Get-ChildItem -LiteralPath (Join-Path $projectRoot $RelativePath) -Filter 'TEST-*.xml' -File)
 if($files.Count -eq 0){throw "No actual JUnit result for $Name"}
 $group=[ordered]@{Name=$Name;Tests=0;Passed=0;Failed=0;Skipped=0}
 foreach($file in $files){[xml]$result=Get-Content -LiteralPath $file.FullName -Raw;$suite=$result.testsuite;$group.Tests+=[int]$suite.tests;$group.Failed+=[int]$suite.failures+[int]$suite.errors;$group.Skipped+=[int]$suite.skipped}
 $group.Passed=$group.Tests-$group.Failed-$group.Skipped
 [pscustomobject]$group
}
function Read-BrowserGroup([string]$Name,[string]$RelativePath){
 $result=Get-Content -LiteralPath (Join-Path $projectRoot $RelativePath) -Raw | ConvertFrom-Json
 if($null -eq $result.stats){throw "No actual browser stats for $Name"}
 [pscustomobject]@{Name=$Name;Tests=([int]$result.stats.expected+[int]$result.stats.unexpected+[int]$result.stats.skipped);Passed=[int]$result.stats.expected;Failed=[int]$result.stats.unexpected;Skipped=[int]$result.stats.skipped}
}
$frontend=Get-Content -LiteralPath (Join-Path $projectRoot 'admin-web/reports/unit.json') -Raw | ConvertFrom-Json
$groups=@(
 (Read-JUnitGroup 'Applet / Host' 'target/surefire-reports'),
 (Read-JUnitGroup 'Backend / MySQL (71 cu + test moi)' 'backend/target/surefire-reports'),
 (Read-JUnitGroup 'Card Agent' 'card-agent/target/surefire-reports'),
 [pscustomobject]@{Name='Frontend / OpenAPI';Tests=[int]$frontend.numTotalTests;Passed=[int]$frontend.numPassedTests;Failed=[int]$frontend.numFailedTests;Skipped=[int]$frontend.numPendingTests},
 (Read-BrowserGroup 'Browser E2E Giai doan 3' 'admin-web/test-results/results.json'),
 (Read-JUnitGroup 'Student Desktop / HTTP / Applet / TestFX / contract' 'student-desktop/target/surefire-reports'),
 (Read-BrowserGroup 'Full System JavaFX E2E' 'admin-web/reports/phase4-e2e.json')
)
$table=@('| Nhóm | Tổng | PASS | FAIL/ERROR | SKIP |','|---|---:|---:|---:|---:|')
foreach($group in $groups){$table+="| $($group.Name) | $($group.Tests) | $($group.Passed) | $($group.Failed) | $($group.Skipped) |"}
$total=($groups | Measure-Object Tests -Sum).Sum;$passed=($groups | Measure-Object Passed -Sum).Sum;$failed=($groups | Measure-Object Failed -Sum).Sum;$skipped=($groups | Measure-Object Skipped -Sum).Sum
$table+="| **Tổng không đếm trùng** | **$total** | **$passed** | **$failed** | **$skipped** |"
$build=Get-Content -LiteralPath (Join-Path $projectRoot '.tools/student-build.json') -Raw | ConvertFrom-Json
$smoke=Get-Content -LiteralPath (Join-Path $projectRoot '.tools/phase4-package-smoke.json') -Raw | ConvertFrom-Json
if($smoke.result -ne 'PASS' -or $smoke.artifact -ne $build.appImage -or $smoke.jarSha256 -ne $build.jarSha256){throw 'Current app-image has no matching successful window startup evidence'}
foreach($artifact in @(@{path=$build.jar;hash=$build.jarSha256},@{path=$build.appImage;hash=$build.exeSha256})){
 if(-not(Test-Path -LiteralPath $artifact.path -PathType Leaf) -or (Get-FileHash -LiteralPath $artifact.path -Algorithm SHA256).Hash -ne $artifact.hash){throw 'Artifact changed since packaging. Rebuild and rerun package smoke before reporting.'}
}
$hashLines=@("- JAR: ``$($build.jar)``","- SHA256 JAR: ``$($build.jarSha256)``","- App-image EXE: ``$($build.appImage)``","- SHA256 EXE: ``$($build.exeSha256)``",'- Chuyển cả thư mục SmartCardStudent (app/lib/runtime), không chỉ EXE. SHA EXE chỉ định danh launcher; JAR SHA định danh mã ứng dụng.')
$template=@'
# Báo cáo Giai đoạn 4 — Student JavaFX

Cập nhật: {{DATE}}. Báo cáo tổng hợp tệp kết quả đã chạy thực tế, không đếm lại những lần RED/GREEN hoặc nhiều lần chạy cùng test. Lệnh tái tạo: `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/ReportPhase4.ps1` sau khi chạy đầy đủ các nhóm trong hướng dẫn setup.

## 1. Hiện trạng trước triển khai

Baseline được chạy trước thay đổi: 75 Applet/Host, 71 Backend, 18 Agent, 29 frontend, 1 browser = 194 PASS, không FAIL/SKIP. Đã có Applet Java Card 3.0.4, Backend MySQL8, Admin React và outbound Agent. Chưa có Student Desktop. JDK8/BuildCap/Applet/KDF/key management giữ nguyên.

## 2. Kiến trúc

FXML/CSS → MainController → StudentCoordinator → BackendApi hoặc CardConnectionManager/CardProtocol/CardClient. HTTP chạy worker nghiệp vụ, APDU/exclusive/close trên một owner thread; SessionManager RAM-only và generation loại bỏ callback cũ. Queue hữu hạn, không block FX thread. [Sơ đồ và giải thích](PHASE4_ARCHITECTURE.md).

## 3. Công nghệ và phiên bản đã chạy

Windows, Oracle JDK21.0.9, Maven3.9.11, JavaFX21.0.13, JavaFX Maven Plugin0.0.8, Jackson2.21.4, JUnit5.12.2, TestFX4.0.18, jCardSim3.0.5.11 test-only. Backend Spring Boot3.5.16/MySQL8.0.13 trên loopback8081; Node24.12.0 chỉ dùng Admin Website/Playwright, không chạy Student Application.

## 4. File mới

Module `student-desktop` (app/config/controller/viewmodel/service/smartcard/auth/api/session/model/dto/util, FXML, CSS và test); StudentReadModels + integration tests; fixture chung thẻ; Playwright config/spec riêng; script chạy/test/build/report; tài liệu và ảnh thật. Danh sách từng file trong [PHASE4_FILE_MANIFEST](PHASE4_FILE_MANIFEST.md).

## 5. File sửa và lý do

`CardClient`: mở public constructor Transport+AutoCloseable để adapter đóng lease đúng vòng đời; không đổi APDU. `README`: thêm JavaFX nhưng giữ hướng dẫn cũ. `PHASE4_INTERFACES`: ghi read model mới và snapshot OpenAPI. Không sửa Applet, Backend write workflow, Admin Website production, migration/schema, PIN policy hoặc mật mã. Ảnh Giai đoạn 3 giữ nguyên bản đã commit.

## 6. Màn hình JavaFX

Kết nối/đăng nhập; bắt buộc đổi PIN lần đầu; trang chủ; hồ sơ chip; danh sách thiết bị; yêu cầu của tôi; thiết bị đang mượn; trả thiết bị; lịch sử; vi phạm/bồi thường; đổi PIN thường; dialog lý do/ngày mượn và xác thực giao dịch; đăng xuất. Nội dung tiếng Việt, palette xanh/trắng đồng nhất Admin.

## 7. API tích hợp

LOGIN challenge/verify; auth/me/logout; workspace; views categories/equipment/requests/borrows/returns/history/violations; borrow eligibility; transaction challenge; borrow/return request proof; authorize handover/return proof; cancel own request. Prefix `/api/v1`. OpenAPI xuất trực tiếp từ Backend: [OPENAPI_PHASE4.json](OPENAPI_PHASE4.json), 94 operations (86 cũ + 8 đọc mới); contract test JavaFX đối chiếu 20 DTO và các route.

## 8. Kết nối Smart Card

Reader theo tên, kiểm tra present, SELECT AID, đọc status/CardID/public key fingerprint, Backend preflight. Production dùng PC/SC exclusive qua CardClient. Monitor waitForChange/removal và generation. Chưa có bằng chứng reader vật lý; full-system đã chạy bằng một Applet trên một Simulator chung, không tạo hai thẻ độc lập.

## 9. Xác thực PIN

Đúng 6 ASCII, byte/char array giữ số0 đầu; OwnerPIN quản lý3 lần sai. PasswordField/temporary buffers được clear. Số lần còn lại lấy SW/status thật. Không PIN HTTP Backend, không lưu PIN/token/PII vào disk. Không auto retry VERIFY/CHANGE; wrong PIN giao dịch hoặc đổi PIN cũ khóa phiên cục bộ, giữ đúng số lần còn lại trong thông báo.

## 10. Đổi PIN lần đầu

PIN123456 → mustChangePin → chỉ được CHANGE → Applet rewrap theo thiết kế cũ → clear auth → tự nhập PIN mới → RSA LOGIN. Full-system đã kiểm tra trước đổi PIN không có ảnh/phiên, sau đổi field PIN trống và chưa tự đăng nhập. Test mất phản hồi CHANGE xác nhận không retry và không kết luận đã thành công/thất bại. Root DefaultPinPolicyTest/PersistenceTest xác nhận giữ nguyên Master Key, ciphertext, RSA; hai thẻ defaultPIN có khóa/salt/Card Secret riêng.

## 11. Hồ sơ và ảnh

Đọc metadata44/profile33/photo43 theo chunk192 từ chip sau auth. Strict ordered TLV, UTF-8 REPORT, giới hạn độ dài/ảnh; UI decode ảnh thật, dữ liệu cá nhân từ chip. Backend profile chỉ đối chiếu sync warning, không thay nguồn. Có test tiếng Việt, ảnh đúng sau đổi PIN và mất kết nối khi đọc ảnh không cài PII dở.

## 12. Xác thực giao dịch

Bốn purpose đều fresh PIN → Applet52 nguyên apduData65 → đúng proof endpoint. Không dùng chữ ký giả hoặc giữ PIN đăng nhập. Handover/return proof không tự tạo phiếu hoặc returnedAt; Admin kiểm tra vật lý. Return confirmation không tuyên bố ký điều khoản phí/tình trạng chưa có trong contract. Double click bị từ chối, sai purpose/hết hạn không ký; commit mất phản hồi báo unknown, không retry.

## 13. Rút thẻ và phiên

Khóa UI ngay, clear profile/image/metrics/table/PIN/dialog, token RAM và pending challenge; giải phóng trên owner worker, revoke token best effort. Callback cũ không khôi phục phiên; token LOGIN đến muộn được thu hồi. Nếu Backend mất mạng, thông báo chưa xác nhận thu hồi từ xa. Kể cả cùng thẻ cắm lại vẫn phải xác thực. Backend revoke/role/ownership được kiểm tra trong test riêng và polling.

## 14. Screenshot thật

Tất cả ảnh dưới đây lấy từ cửa sổ JavaFX hoặc browser trong full-system test, dữ liệu sinh viên tổng hợp dành riêng cho test.

![JavaFX Dashboard](screenshots/phase4-dashboard.png)

![JavaFX Hồ sơ chip](screenshots/phase4-profile.png)

![JavaFX Đổi PIN lần đầu](screenshots/phase4-first-change.png)

Các ảnh khác: `phase4-history.png`, `phase4-violations.png`, `phase4-card-removed.png`, `phase4-admin-dashboard.png`, `phase4-admin-history.png`.

## 15. Hướng dẫn chạy

`StartStudentApp.ps1 -Build`; `TestStudentApp.ps1`; `BuildStudentApp.ps1 -Package`. Địa chỉ Backend mặc định8080; `-BackendUrl` hoặc SMARTCARD_API_URL. Bản build offline đã kiểm tra; app-image tự mang runtime có java.smartcardio. [Các câu lệnh đầy đủ](STUDENT_APP_SETUP_GUIDE.md).

## 16. Hướng dẫn sinh viên

Kết nối → PIN mặc định → đổi → tự nhập lại → xem thiết bị → yêu cầu mượn/duyệt → xác thực nhận/chờ Admin → yêu cầu trả → xác thực trả/chờ kiểm tra → xem lịch sử/vi phạm → logout. [Hướng dẫn thao tác và xử lý lỗi](STUDENT_APP_USER_GUIDE.md).

## 17. JavaFX và test mới

49 desktop tests: CardProtocol23, Coordinator14, BackendApi6, JavaFxView3, Pin6 (1), OpenApiContract2. TestFX thực sự load main FXML và hai dialog, kiểm tra navigation/PIN masking, FX vẫn xử lý callback khi card I/O chậm, UI clear khi logout. Không gọi service harness là UI E2E.

Backend bổ sung5 tests: workspace role/owner; chống giả student filter; tìm kiếm/category/paging/clamp; proof đúng session/target; physical return/history/overdue/compensation và không lộ dữ liệu sinh viên khác. Chưa thêm migration. Bài test quá hạn dùng clock test, không phải chờ25 giờ ngoài đời.

## 18. Integration / E2E

Full-system1 PASS: Admin browser thật + Backend thật + MySQL_test thật + AgentLoop/CardWorker thật + JavaFX FXML thật + Applet thật trên cùng Simulator. Thực hiện tạo sinh viên/ảnh, issuance, defaultPIN/first-change/reauth, kích hoạt bằng RSA thật, đọc chip, tạo thiết bị, BORROW_REQUEST, Admin approve, BORROW_HANDOVER, Admin handover, RETURN_REQUEST, RETURN_CONFIRMATION, Admin damaged return/fee, xem history/violations, removal và UI wipe. Bridge không có các shortcut nghiệp vụ sinh viên; chỉ click/input/select control JavaFX. Thử thiếu capability trả403.

Test transport có loopback+Host+noOrigin+random capability+lease+APDU allowlist, nằm test source. Đây không phải nghiệm thu PC/SC phần cứng. Browser Giai đoạn3 dùng harness cũ và được báo riêng1 test, không cộng thành JavaFX UI test.

## 19. Hồi quy baseline194

75 Applet/Host +71 Backend cũ +18 Agent +29 frontend +1 browser được chạy lại và PASS. Test cũ không xóa, không đổi nghiệp vụ để đạt PASS. Backend hiển thị76 vì có thêm5 test mới. Snapshot OpenAPI Phase3 giữ nguyên cho frontend contract lịch sử.

## 20. Kết quả không đếm trùng

{{TABLE}}

Nguồn JUnit: `target/surefire-reports`, `backend/target/surefire-reports`, `card-agent/target/surefire-reports`, `student-desktop/target/surefire-reports`. Frontend: `admin-web/reports/unit.json`; browser cũ: `admin-web/test-results/results.json`; JavaFX full-system: `admin-web/reports/phase4-e2e.json`. Log `.tools/phase4-*.log` chỉ hỗ trợ điều tra, không cộng lần chạy vào tổng.

## 21. Artifact / SHA256

{{HASHES}}

Đã khởi chạy app-image cuối trên Windows và quan sát cửa sổ **Smart Card · Sinh viên**, sau đó đóng bình thường; bằng chứng `.tools/phase4-package-smoke.json` gắn đúng path/JAR hash. Production JAR và runtime lib được kiểm tra không chứa fixture, Simulator, TestFX, Applet hoặc host CLI quản trị. Đường dẫn timestamp là artifact của lần chạy này; máy khác dùng `.tools/student-build.json` sau build mới.

## 22. Blocker / giới hạn

Không còn lỗi test trong các nhóm đã chạy. Các warning JavaFX unnamed-module (classpath), JVM class sharing và Vite chunk-size được giữ nguyên/ghi nhận; không coi là FAIL hoặc tạo SKIP. Native Windows launcher từng thiếu java.smartcardio trong runtime và đã sửa, khởi chạy bản cuối PASS.

**NOT_RUN/chưa nghiệm thu:** JAVACOS runtime, thẻ/reader vật lý, bộ nhớ chip, KDF latency thực tế, power-cut atomicity, APDU secure messaging; khả năng hoạt động trên máy Windows khác, MSI/code signing. Không cộng các hạng mục chưa chạy thành JUnit SKIP và không tuyên bố production-ready. PIN mặc định công khai trước kích hoạt có rủi ro, không tương đương PIN tạm ngẫu nhiên; chi tiết [thiết kế bảo mật](PHASE4_SECURITY_DESIGN.md).

## 23. Giai đoạn5

[PHASE5_INTERFACES](PHASE5_INTERFACES.md): nghiệm thu PC/SC/JAVACOS/thẻ thật; đo hiệu năng và bộ nhớ; power-cut; secure messaging/HTTPS/PKI/issuer operations; đóng gói/cập nhật/code signing và kiểm thử vận hành. Không đưa test fixture hoặc credential `.tools` vào môi trường dùng thật.
'@
$report=$template.Replace('{{DATE}}',(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz')).Replace('{{TABLE}}',($table -join "`n")).Replace('{{HASHES}}',($hashLines -join "`n"))
[IO.File]::WriteAllText((Join-Path $projectRoot 'docs/PHASE4_TEST_REPORT.md'),$report,[Text.UTF8Encoding]::new($false))
Push-Location $projectRoot
try{
 $modified=@(& git -c core.safecrlf=false diff --name-only)
 $newFiles=@(& git ls-files --others --exclude-standard)+@('docs/PHASE4_FILE_MANIFEST.md','docs/PHASE4_TEST_REPORT.md') | Sort-Object -Unique
 $manifest=@('# Danh sách file Giai đoạn 4','',('Tạo: '+(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz')), '', '## File sửa', '', '| Đường dẫn |','|---|')
 foreach($path in $modified){$manifest+='| `'+$path+'` |'}
 $manifest+=@('','## File mới','','| Đường dẫn |','|---|')
 foreach($path in $newFiles){$manifest+='| `'+$path+'` |'}
 $manifest+=@('','## Phạm vi và dữ liệu sinh tự động','','Module JavaFX tách biệt; Backend chỉ thêm read model và test. CardClient chỉ đổi visibility constructor vòng đời transport; không sửa Applet hoặc cơ chế mật mã. Không sửa Backend write workflow, schema, JDK8, BuildCap hoặc production Admin Website.','','`target`, `.tools`, `node_modules`, frontend build/report và credential test không commit. Ảnh Phase4 là bằng chứng UI trên dữ liệu tổng hợp; ảnh Phase3 đã commit được giữ nguyên. Binary avatar.png chỉ là dữ liệu tổng hợp trong test resources.','','Các tệp trong test source (fixture/remote transport/issuer test key/simulator) không có trong artifact production. [Báo cáo và bằng chứng](PHASE4_TEST_REPORT.md).')
 [IO.File]::WriteAllText((Join-Path $projectRoot 'docs/PHASE4_FILE_MANIFEST.md'),($manifest -join "`n"),[Text.UTF8Encoding]::new($false))
}finally{Pop-Location}
Write-Output "Phase4 actual tests: $passed PASS, $failed FAIL/ERROR, $skipped SKIP ($total total)"
if($failed -gt 0 -or $skipped -gt 0){throw 'Report includes failing or skipped tests; inspect actual results'}
