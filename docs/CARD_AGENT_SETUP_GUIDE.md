# Cài và chạy Card Agent

## Điều kiện

Windows, Java21, Maven và PC/SC reader/driver. SDK Java Card3.0.4/JDK8 chỉ cần cho build CAP, không bị thay thế bởi Agent. Applet phải được INSTALL đúng issuer public point từ PKCS12 hiện có; issuer point là 65 byte P-256 và không có APDU thay khóa issuer sau INSTALL. Dùng hướng dẫn Giai đoạn1 để provision, không tạo issuer mới tùy tiện.

Từ PowerShell:

```powershell
Set-Location E:\SmartCard_CuoiKi
java -version
mvn.cmd -version
powershell -ExecutionPolicy Bypass -File .\scripts\TestCardAgent.ps1
```

Sau lần tải dependency đầu có thể dùng `-Offline`. Build tạo card-agent/target/card-agent-0.3.0-SNAPSHOT.jar và target/lib runtime dependencies. JAR production không chứa jCardSim/Applet/fixture test.

Chạy với issuer PKCS12 đã được cấp (thay hai placeholder, không đưa mật khẩu vào lệnh):

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\StartCardAgent.ps1 `
  -IssuerKeystore 'C:\duong-dan-rieng\issuer.p12' `
  -IssuerAlias 'alias-hien-co'
```

Agent hỏi kín mật khẩu PKCS12. Trên Website → Card Agent → Tạo mã ghép đôi, nhập mã vào prompt kín. Mã hết hạn sau hai phút và chỉ dùng một lần. Token Agent ở RAM, tối đa 30 phút và phụ thuộc phiên Admin. Không sao chép token Admin vào Agent. Đăng xuất Website thu hồi quyền Agent ở thao tác tiếp theo. Ctrl+C dừng Agent.

Reader inventory lấy trực tiếp từ TerminalFactory/PCSC, không giả lập reader trong production. Chọn đúng tên reader và đặt thẻ có Applet. Agent chỉ có polling ra Backend, không bind 0.0.0.0 hoặc localhost8765. Nếu Backend ở máy khác, dùng HTTPS; HTTP chỉ được chấp nhận cho 127.0.0.1/localhost.

Trong đồng bộ hồ sơ, sinh viên nhập PIN tại terminal riêng, không qua Website/Backend. Không ghi màn hình terminal khi nhập PIN và không bật APDU logging trong công cụ khác. Lỗi PIN được hiển thị bằng mã tổng quát; đọc số lần thử trực tiếp qua INSPECT nếu cần. Không lặp tự động PIN sai.

## Mất kết nối

Agent không tự retry mutation bị mất ACK. Kiểm tra job trên Website và giữ nguyên thẻ. Biên nhận công khai nằm tại `.tools/agent-receipts/<jobId>.receipt`, gồm CardID/fingerprint/SPKI; không có PIN/token/private key. Không gửi tùy tiện biên nhận sinh viên ra bên ngoài dù đây không phải khóa bí mật. Ghi dở ISSUING cần xử lý trực tiếp; không dùng smoke hoặc INIT để “reset”.

## Kiểm thử phát triển

`TestCardAgent.ps1` dùng Applet thật/jCardSim trong test scope. BrowserFixture là executable test riêng trong backend/src/test, không phải chế độ giả lập ngầm của Agent production. Chạy browser fixture theo ADMIN_WEB_USER_GUIDE.md, tuyệt đối không dùng dữ liệu thẻ thật trong fixture.

Chưa nghiệm thu JAVACOS runtime hoặc thẻ vật lý trong báo cáo Giai đoạn3. Build/verify CAP và test jCardSim không chứng minh bộ nhớ, độ trễ KDF hoặc mất nguồn trên chip thật.
## Sửa lỗi ghép đôi HTTP401 do nhập ID Agent

ID ngắn8 ký tự trong bảng chỉ định danh Agent, **không phải mã ghép đôi**. Mã ghép đôi có43 ký tự, ở ô có biểu tượng con mắt và chỉ dùng một lần trong2 phút. Không dùng PIN123456, password keystore hoặc Admin token làm mã pairing.

Bản sửa có nút **Sao chép mã ghép đôi** và cảnh báo mã hết hạn. Agent kiểm tra định dạng tại máy, xóa input tạm, cho nhập lại mã mới sau401; không tự gửi lại mã cũ hoặc job ghi. TTL120 giây và ràng buộc Admin session giữ nguyên.

Thao tác trên máy hiện tại:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartCardAgent.ps1 -IssuerKeystore .\.tools\local-issuer\issuer.p12 -IssuerAlias issuer -BackendUrl http://127.0.0.1:8080
```

1. Nhập kín mật khẩu keystore; đợi dòng hỏi mã43 ký tự.
2. Giữ Website Admin đăng nhập → Card Agent → **Tạo mã ghép đôi một lần** → **Sao chép mã ghép đôi**.
3. Dán vào terminal, Enter. Không copy ID Agent trong bảng. Giữ terminal chạy; sau heartbeat bảng sẽ hiển thị đang kết nối nếu pairing thành công.
4. Nếu401 với mã đúng, tạo mã mới trong phiên Admin còn hiệu lực; nếu Admin hết phiên, đăng nhập lại rồi tạo mã mới. Không kéo dàiTTL/bỏ xác thực. Không gửi mã/password trong chat hoặc log.

Đã kiểm thử Agent25 test và frontend34 test. Ghép đôi phiên người dùng đang mở cần nhập mã mới riêng tại terminal; không tuyên bố đã pair phiên thật chỉ từ kết quả test.
