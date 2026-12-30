# Thiết kế bảo mật Giai đoạn 4

## Ranh giới tin cậy

Applet giữ OwnerPIN, retry counter, Card Secret, salt, Master Key/KEK/DEK/MAC Key và RSA private key theo [KEY_MANAGEMENT](KEY_MANAGEMENT.md). JavaFX không thay đổi KDF, HKDF, PBKDF2, wrapping RFC3394, AES-CBC/HMAC hoặc Issuer Authentication. Đổi PIN chỉ rewrap Master Key trong Applet; không mã hóa lại hồ sơ/ảnh và không thay RSA key pair. PIN không được dùng trực tiếp làm AES key.

Backend quyết định ROLE_USER, studentId, cardId, TTL, ownership, eligibility, workflow và phí. JavaFX không tự chọn role/chủ thể. Sau LOGIN, client kiểm tra `/auth/me`, workspace card label, fingerprint SHA256(SPKI) và studentId trước khi cài phiên. HTTPS bắt buộc ngoài loopback; không trust-all TLS, không theo redirect mang token tới host khác.

## PIN và bộ nhớ

PIN đúng 6 ASCII, không chuyển integer. PasswordField được clear ngay khi lấy dữ liệu; char/byte array được wipe cả success/failure/rejected busy. Không giữ PIN đăng nhập để ký giao dịch. OwnerPIN là nguồn duy nhất của số lần thử; UI không tự đếm. Không có reset PIN, phát hành, issuer key hoặc đường dẫn Admin trong giao diện sinh viên.

Token, hồ sơ và ảnh ở RAM. Không có file cache, localStorage, Preferences hoặc Registry. Các DTO nhạy cảm có `toString` đã che nội dung; không log body/APDU data. Wipe mảng ảnh và bỏ tham chiếu khi reset, xóa ImageView/nhãn/bảng/dialog. JVM/JavaFX có thể tạo bản sao String hoặc pixel nội bộ; không tuyên bố xóa vật lý tuyệt đối mọi bản sao RAM. Máy chạy Student App vẫn thuộc ranh giới cần bảo vệ ở Giai đoạn 5.

## Chính sách PIN mặc định công khai

Mọi thẻ mới/cấp lại dùng `123456` theo chính sách đồ án. Người có thẻ trước sinh viên có thể biết PIN và thực hiện kích hoạt trước; first-change không chứng minh người đang cầm thẻ là đúng chủ nhân. Phải bàn giao thẻ có kiểm soát và kích hoạt sớm. Chính sách này **không tương đương mức bảo mật của PIN tạm ngẫu nhiên**. Mỗi thẻ vẫn có salt, Card Secret, Master Key và bộ khóa riêng; không dùng chung khóa vì PIN mặc định giống nhau.

## Phiên và lỗi bất định

Generation loại bỏ callback cũ, kể cả token LOGIN tới muộn. Rút thẻ hoặc logout khóa cục bộ ngay và gửi revoke bằng token cũ trên worker riêng. Chưa có xác nhận Backend thì thông báo chưa thu hồi từ xa; token có thể còn sống tới TTL hoặc bị server thu hồi. Poll workspace kiểm tra phiên còn hiệu lực, kể cả Admin khóa/thu hồi thẻ hoặc sinh viên. Monitor PC/SC theo removal, không chỉ ATR.

APDU cùng kết nối chạy trên một owner thread; close/exclusive release cũng trên thread đó. HTTP và APDU không chạy trên FX thread. Hàng đợi hữu hạn và busy guard hạn chế tác vụ chồng. Không tự retry VERIFY/CHANGE/proof commit. Cancel không được coi là đã hủy I/O native.

## Read model mới

Tất cả `/user/workspace` và `/user/views/*` gọi `auth.live`, chỉ USER, bind studentId từ Actor và bind tham số truy vấn. Các query `studentId` giả bị bỏ qua. Metadata proof chỉ cho đúng session, card, student, target và TTL; không thay thế kiểm tra khi commit vật lý. Đã có test MySQL về giả filter, role Admin/anonymous, ownership, phí và proof của phiên khác.

## Fixture chỉ dùng trong test

`StudentSystemFixture`, `RemoteTestReaders`, `StudentUiFixtureMain`, simulator và issuer test key nằm ở test source. Hai bridge chỉ bind loopback, kiểm tra Host chính xác, từ chối Origin, bắt buộc capability ngẫu nhiên, giới hạn kích thước body và thread pool. Transport có lease độc quyền và allowlist APDU sinh viên; không có operation kích hoạt/ký/mượn/trả thay UI. Bridge JavaFX chỉ thao tác control thật trên FX thread. PIN test đi trong APDU của **transport test loopback**, không gửi tới API Backend; không đưa transport này vào sản phẩm.

File capability/credential test nằm `.tools` đã ignore. Production JAR không có Applet/Simulator/TestFX/fixture/issuer material/CLI quản trị. Test fixture không phải PC/SC thật và không thay bằng chứng phần cứng.

## Chưa nghiệm thu

JAVACOS runtime, thẻ vật lý, reader/exclusive thực tế, dung lượng chip, KDF latency, power-cut atomicity và APDU secure messaging chưa được kiểm chứng trong Giai đoạn 4. APDU production hiện tại vẫn cần đánh giá bảo vệ đường truyền theo thiết kế cũ. Không tuyên bố production-ready.
