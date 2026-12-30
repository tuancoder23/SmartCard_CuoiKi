# Kiểm thử Giai đoạn 4 trên database chính

Ngày: 2026-12-29. Trạng thái hiện tại: lượt đầu bị ngắt; đã sửa timeout PC/SC, đang chờ quyết định cấp lại đúng thẻ DEMO trước khi tiếp tục. Chưa tuyên bố PASS toàn bộ luồng.

## Phạm vi được người dùng cho phép

Dùng schema chính `smartcard_equipment_management` trên MySQL8.0.13, cổng8081, Backend8080 và Website3000. Người dùng đã cho phép tự tạo dữ liệu mô phỏng hợp lý. Bản ghi mới được gắn nhãn DEMO-GD4; không mô tả đây là hồ sơ người thật hoặc bàn giao/kiểm tra thiết bị vật lý thật. Không sửa tài khoản Admin hay bản ghi nghiệp vụ cũ.

## Môi trường và cách thực hiện

- Applet CAP thật của dự án trên JAVACOS `jcvm_Default.exe`, reader `JAVACOS Virtual Contact Reader 0` qua PC/SC; không dùng jCardSim hoặc RemoteTestReaders trong lượt này.
- GlobalPlatform xác nhận package `F0455155495001` LOADED và Applet `F045515549500101` SELECTABLE; GET_STATUS trước phát hành trả state0.
- Agent dùng CardReaders.Pcsc, AgentLoop và CardWorker hiện có; issuer PKCS12 do người dùng tạo. Mật khẩu được nhập kín/giữ RAM, không đưa vào báo cáo hoặc command line.
- JavaFX dùng đúng FXML/controller/service và production Pcsc adapter. Driver điều khiển control nằm test source, chỉ loopback/capability, không tạo chữ ký hoặc bỏ qua OwnerPIN.
- Admin đăng nhập thủ công vào Chromium; driver không thu thập mật khẩu. Hồ sơ/thiết bị/tác vụ duyệt thực hiện qua Website; các truy vấn kiểm tra cuối dùng API có session hợp lệ hoặc SQL SELECT.

## Dữ liệu đã tạo ở lượt đầu

| Đối tượng | Giá trị |
|---|---|
| Sinh viên DEMO | DEMO47222449 |
| Họ tên mô phỏng | Nguyễn Minh An DEMO |
| Thẻ được phát hành | SC-20261229-000001 |
| Thiết bị DEMO | DEMO-GD4 Máy chiếu 47222449 |
| Equipment UUID | 048c2952-badb-4c85-a3cb-ea882a3f7d76 |

Trước lượt chạy:1 sinh viên,1 thiết bị. Sau lượt đầu:2 sinh viên,2 thiết bị. Các bản ghi DEMO được giữ lại, chưa xóa. Thẻ DEMO ACTIVE; truy vấn xác nhận chưa có borrow_request hoặc borrow_record cho sinh viên này sau lỗi.

## Kết quả lượt đầu

| Bước | Kết quả |
|---|---|
| Kiểm tra schema/reader và cài Applet với issuer public point65 | PASS |
| Admin đăng nhập | PASS |
| Tạo hồ sơ và ảnh qua Website | PASS |
| Agent phát hành trên JAVACOS/PCSC | PASS |
| PIN mặc định, bắt buộc đổi, nhập lại PIN mới | PASS |
| Backend xác minh chữ ký RSA từ Applet, thẻ ACTIVE | PASS |
| JavaFX đọc hồ sơ tiếng Việt và ảnh từ chip | PASS |
| Tạo thiết bị qua Website | PASS |
| Xác thực gửi yêu cầu mượn | FAIL — kết nối PC/SC bị reset khi chờ |
| Admin duyệt/bàn giao, yêu cầu trả/xác thực trả/tiếp nhận | NOT_RUN |

## Lỗi và sửa chữa

CardClient giữ exclusive transaction trong suốt phiên. Windows reset giao dịch/thẻ sau5 giây không có hoạt động trên card; tại lần xác thực nghiệp vụ tiếp theo, JavaFX nhận mất thẻ và xóa phiên. Đây là lỗi phát hiện được khi chuyển từ jCardSim sang Windows/JAVACOS.

Đã thêm GET_STATUS keep-alive sau khoảng2 giây idle lên owner worker, tối đa một tác vụ chờ. Không thay Applet/mật mã/PIN policy và không retry VERIFY/CHANGE. Test tái hiện trước sửa FAIL; toàn bộ50 desktop tests sau sửa PASS, không FAIL/SKIP. Kiểm tra riêng trên reader JAVACOS sau6,5 giây idle PASS, còn3 lượt PIN và không xác thực PIN.

PIN DEMO chỉ giữ RAM của driver. Khi lượt chạy lỗi và worker kết thúc, PIN không được lưu lại. Không dò, khôi phục hoặc reset PIN; để tiếp tục phải thu hồi/cấp lại thẻ DEMO theo quy trình được người dùng đồng ý. Hồ sơ và lịch sử vẫn được giữ.

## Bằng chứng

Log và dữ liệu tạm đã ignore Git: `.tools/main-demo/run.log`, `progress.json`, `desktop-idle-fixed.log`, `native-idle-check.log`, `screenshots/`; Playwright tại `admin-web/reports/main-demo-e2e.json`. Credential/capability không được đưa vào tài liệu. Báo cáo sẽ cập nhật kết quả cuối khi lượt tiếp theo thực sự chạy xong.
