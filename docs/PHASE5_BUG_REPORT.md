# Báo cáo lỗi Giai đoạn 5

**Sửa JavaFX nhấp nháy khi polling:** đã tái hiện bằng5 regression RED: polling bật busy toàn UI, thay danh sách bảng/combo không đổi và spinner thay managed làm nhảy layout. Đã tách read nền khỏi busy thao tác, giữ worker queue hữu hạn/generation/thu hồi phiên, cập nhật từng dòng theo ID, bỏ qua kết quả query cũ và giữ selection/filter. Spinner giữ chỗ cố định; không tắt monitor/keepalive.65 Student tests PASS và2 E2E browser/shared-Applet JavaFX PASS trên port13000/schema_test. JAR mới đã build; cần đóng JavaFX cũ và mở lại để nạp code mới. Không ghi hay reset thẻ vật lý/simulator người dùng.

**Cập nhật pairing HTTP401:** người dùng xác nhận đã nhập ID Agent8 ký tự ở bảng, thay vì mã pairing43 ký tự. Backend từ chối đúng contract. Đã thêm nút sao chép mã đúng, nhãn phân biệtID/mã, khóa copy khi hết hạn; Agent validate tại chỗ, trim clipboard, wipe input và yêu cầu nhập mã mới sau401 thay vì thoát stack trace. Không đổi Backend/TTL120s/one-time/Admin-session binding, không tự retry lỗi503/job ghi. Agent25 và frontend34 test PASS; pairing phiên thật chờ người dùng nhập mã mới kín tại terminal. Xem CARD_AGENT_SETUP_GUIDE.md.

**Cập nhật mới nhất — INSTALL đã FIX trên JAVACOS:** [APDU và evidence native](JAVACOS_INSTALL_DEBUG_REPORT.md). Đã xác thực SCP02/C-MAC, INSTALL9000, registry có instance, SELECT9000 và status000000009000 qua PC/SC thực tế. Không sửa Applet/reset/DELETE/LOAD lại/INIT/PIN. Lệnh Manager C900 không có issuer data cần thiết; dùng installer có parameter trong cùng phiên authenticated. Issuer private-key verification/phát hành/JavaFX native E2E còn NOT_RUN ở lượt sửa này. Các mục BLOCKED bên dưới là snapshot ban đầu nếu chưa ghi rõ cập nhật.

Ngày: 2026-12-30. Mốc so sánh source: HEAD `a6a578f19e8cdf534f6d4370f5794026f56d846b` và toàn bộ working tree Giai đoạn4 đã có trước phiên này. Giữ nguyên thay đổi cũ, không commit/reset repository.

| ID | Lỗi / nguyên nhân có bằng chứng | Xử lý và evidence | Trạng thái |
|---|---|---|---|
| B01 | Download CAP trả6985 ở INSTALL for load; hiện reader báo không có card nên không đọc được registry/auth/runtime | Không suy là package trùng, không DELETE/reset. Cần profile test hiện diện và registry/GP authentication | BLOCKED |
| B02 | INSTALL log có C900 trong khi Applet bắt buộc raw issuer public point65 byte | Xác nhận source/fixture và public cert; chuẩn bị project có parameter, hướng dẫn CLI `--params` không double-wrap | Contract xác định; native INSTALL BLOCKED |
| B03 | SELECT thành công sau INSTALL thất bại không chứng minh CAP mới | Cần registry, status, issuer và artifact provenance; không INIT card đang ACTIVE | BLOCKED |
| B04 | Nhiều Connect/Disconnect chưa đủ kết luận mất phiên | Discovery Agent chỉ đọc terminal metadata. Không đổi select/deselect hoặc giảm bảo mật Applet | Chưa chứng minh lỗi chung từ log |
| B05 | Không có Agent đang chạy và reader present=false tại thời điểm khảo sát; UI trước đó chỉ để selector trống | Thêm cảnh báo Agent/reader/card/API và xóa lựa chọn stale sau heartbeat; giữ điều kiện an toàn | UI FIXED; Agent native pairing BLOCKED |
| B06 | 401 response request cũ vô hiệu hóa phiên Admin mới | Chỉ xóa session khi token request vẫn là token hiện hành; regression RED→GREEN | FIXED |
| B07 | Đóng JavaFX shutdown revoke executor trước khi login đang chờ trả token | Cho business cleanup tạo revocation xong mới shutdown executor nhận revoke; test close khi HTTP verify đến muộn | FIXED |
| B08 | Mutation HTTP5xx bị báo BACKEND_ERROR như kết quả chắc chắn | Phân loại OUTCOME_UNKNOWN, khóa phiên và yêu cầu đối soát; không tự retry | FIXED |
| B09 | monitor interval lớn hơn deadline Windows làm keepalive tới muộn | Giới hạn wait reader tối đa1s độc lập cấu hình; status chạy owner thread, không VERIFY | FIXED trên mô phỏng deadline; native cấu hình này chưa chạy |
| B10 | Agent giữ exclusive khi chờ PIN hoặc progress HTTP chậm | SYNC preflight đóng trước prompt, kiểm tra lại identity trước ghi; HTTP helper một lần, owner gửi status mỗi1s khi đợi | FIXED trên regression; native chưa chạy |
| B11 | Proof target hợp lệ bị100 proof target khác mới hơn che khuất | SQL lọc purpose/TTL/target trước LIMIT; regression tạo101 metadata proof khác trên MySQL test | FIXED |
| B12 | Bộ lọc JavaFX còn hoạt động lúc tải; lựa chọn không được gửi lại; mục đang mượn lại cho chọn RETURNED/LOST | Khóa controls khi busy, giữ cờ reload, chỉ cung cấp BORROWED cho mục đang mượn; lịch sử giữ đủ trạng thái | FIXED |
| B13 | Request mất reason khi có proof; thiếu submittedAt/thời gian còn lại/yêu cầu trả | Giữ đồng thời reason, thời điểm gửi, proof/rejection và trạng thái return; thời gian tương đối ghi là ước tính | FIXED |
| B14 | ReportPhase4 so hai metadata cũ nhưng không hash artifact thực tế | Đối chiếu SHA256 JAR/EXE trên disk trước ghi report; đã từ chối artifact thay đổi | FIXED guard; package smoke mới NOT_RUN |
| B15 | LoadProjectEnv ghi đè biến process bằng .env, làm mất lựa chọn schema test ở script gọi lồng nhau | .env chỉ điền biến chưa có; guard URL test trước Spring/Flyway, test cấu hình RED→GREEN không truy cập DB | FIXED |

## Bằng chứng RED và GREEN

Log cục bộ `.tools/phase5-red-web.log`, `phase5-green-web.log`, `phase5-red-student.log`, `phase5-green-student.log`, `phase5-red-agent.log`, `phase5-red-agent-http.log`, `phase5-final-agent.log`, `phase5-red-proof.log`, `phase5-green-proof.log`, `phase5-red-filter.log`, `phase5-green-filter.log`, `phase5-red-display.log`, `phase5-final-student.log`, `phase5-red-config.log`, `phase5-schema-guard.log`. Không commit log/raw capability; báo cáo chỉ ghi tín hiệu và số tổng hợp.

Loop ban đầu của runner E2E mới chạy Vite sai root, không thấy login heading. Đã sửa root sang `admin-web` trước chạy lại; không quy lỗi runner này cho sản phẩm. Probe guard lần đầu bị chính `.env` thay DB_TEST_URL trở về URLtest, nên không chứng minh guard; đã sửa loader và chạy lại, xác nhận từ chối URLdevelopment trước Maven. Lần đó vẫn chạy schema test, không truy cập development bằng URL bị ghi đè.

Mutation5xx không chứng minh có duplicate record: migration có unique constraint ngăn nhiều request live cùng sinh viên/thiết bị. Lỗi là client không biết kết quả nhưng hiển thị như chắc chắn thất bại và cho tiếp tục. Bản sửa không thay transaction/idempotency Backend.

PIN card demo đã đổi ở phiên trước không phải123456 nữa. Không biết PIN hiện tại không được giải quyết bằng reset/bypass/ghi lại card; mọi ca Giai đoạn5 giữ nguyên card đó. Native test tiếp theo cần card/profile riêng.

## Giới hạn còn mở

JAVACOS registry/install/issuer/pairing/issuance/borrow-return chưa được nghiệm thu lại. Chưa đo runtime primitive/memory/power-cut. Script main-demo cũ phụ thuộc file ignored `.tools` không dùng làm kiểm thử bàn giao; dùng `TestPhase5.ps1` cho E2E được quản lý trong repository. Không coi dữ liệu partial demo trước đó là E2E PASS.
