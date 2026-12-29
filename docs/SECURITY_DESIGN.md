# Thiết kế bảo mật và giới hạn

## Bổ sung chính sách PIN Giai đoạn 3

Mọi thẻ mới/cấp lại dùng `123456`, đúng sáu byte ASCII; INIT không cho Admin chọn PIN khác. OwnerPIN giữ ba lần sai, mustChangePin được thực thi trong Applet trên mọi lệnh đọc cá nhân/ảnh/ký đăng nhập/giao dịch. PIN mới khác hiện tại và khác mặc định; CHANGE_PIN xóa xác thực/khóa RAM, yêu cầu VERIFY lại. Không có reset/bypass PIN. Thẻ cũ không bị tự đổi PIN hoặc ghi lại dữ liệu.

Public default PIN là rủi ro trước kích hoạt: người cầm thẻ có thể đổi PIN trước sinh viên. Đây là lựa chọn cho đồ án, **không được xem tương đương PIN tạm ngẫu nhiên**. Cần bàn giao trực tiếp, xác minh người nhận và đổi PIN ngay. Cơ chế KDF/wrapping, Card Secret/salt/MK riêng, issuer authentication và Challenge–Response giữ nguyên. Xem [PIN_POLICY_UPDATE](PIN_POLICY_UPDATE.md) và [thiết kế Giai đoạn 3](PHASE3_SECURITY_DESIGN.md).

## Cơ chế đã triển khai

| Mục tiêu | Cơ chế |
|---|---|
| Giới hạn thử PIN | OwnerPIN 3 lần, không reset counter bằng logout/reset/deselect |
| Bắt buộc đổi PIN | Cờ persistent kiểm tra trong Applet; PIN tạm không đọc/ký |
| Không xuất khóa | Không có INS đọc MK/KEK/CardSecret/private key; chỉ RSA public key |
| Tách khóa | CardSecret, KEK, MK, DEK, MAC, RSA identity và issuer key khác vai trò |
| Dữ liệu lưu persistent | Ciphertext + IV + MAC; không ghi plaintext vào persistent staging |
| Toàn vẹn trước giải mã | MAC theo CardID/type/version/total/index/len, kiểm tra đủ tag trước decrypt |
| Upload không hoàn chỉnh | Hai slot; staging transient; commit metadata nhỏ có transaction |
| Đổi PIN nhất quán | Stage OwnerPIN/salt/wrap ở cùng inactive slot, transaction chuyển selector |
| Quản trị | ECDSA P-256 proof cho nonce và chính xác command/payload; one-shot grant |
| Định danh thẻ | RSA-2048 sinh trên thẻ; ký challenge có domain và CardID |
| Giao dịch | Ký txID/action/equipmentID/challenge, yêu cầu PIN mới, tiêu thụ quyền một lần |
| Dọn phiên | Logout, lỗi, deselect, select đều xóa RAM/khóa; transient reset/deselect làm lớp bảo vệ thêm |

Các phép so sánh integrity dùng vòng lặp đủ độ dài trong Java source. Không tuyên bố constant-time trên mọi JCRE hoặc chống side-channel phần cứng chỉ từ source.

## Ranh giới tin cậy

Giai đoạn 1 bảo vệ **dữ liệu lưu trữ** và xác thực lệnh quản trị. Chữ ký quản trị không mã hóa đường APDU. PIN, hồ sơ và ảnh truyền trên APDU có thể là plaintext; đầu đọc và workstation phát hành phải đáng tin cậy. Không ghi log raw APDU chứa PIN hoặc hồ sơ. TLS của Backend sau này không tự mã hóa đoạn Host–Card. Khi triển khai thực cần secure messaging đã kiểm chứng nếu yêu cầu chống nghe lén đường thẻ.

Không tích hợp GlobalPlatform API vào Applet nên không suy luận rằng quyền SCP ở Card Manager tự bảo vệ APDU nghiệp vụ. Có thể dùng SCP để tải/cài CAP; Applet vẫn tự xác thực ECDSA cho mọi lệnh quản trị nghiệp vụ.

Khóa public issuer chỉ được nạp qua INSTALL do môi trường provisioning có kiểm soát. Không có cơ chế tự chọn issuer sau cài, isAdmin flag, default PIN hay master AES key hardcode. Chưa có chứng thực nhà sản xuất cho RSA public key; enrollment phải gắn CardID–public key qua quy trình Admin tin cậy.

## Trường hợp phải fail closed

- Không hỗ trợ HMAC-SHA256, AES-256 wrap, AES-128-CBC, RSA2048, ECDSA-P256 hoặc thiếu RAM/persistent: không phát hành, không thay thuật toán.
- OwnerPIN đúng nhưng unwrap thất bại: không đánh dấu User, xóa mọi khóa RAM, trả 6982.
- MAC sai ở bất kỳ chunk của bản đã commit: không trả chunk dữ liệu, xóa phiên.
- Admin proof sai hoặc payload không khớp: 6982, grant không tái sử dụng.
- Thẻ LOCKED hoặc PIN blocked: từ chối User. UNLOCK chỉ thay lifecycle, không cứu PIN blocked.

Ở ACTIVE, Admin muốn sửa dữ liệu cần holder VERIFY_PIN để mở MK. Không có recovery wrap cho Admin; đây là quyết định có chủ ý để không tạo đường bỏ qua PIN. Trường hợp quên PIN sẽ cấp thẻ mới từ hồ sơ MySQL ở giai đoạn sau. Không triển khai tái cá nhân hóa thẻ nên không có tuyên bố secure erasure trên EEPROM/flash.

## Giới hạn cần xác minh

1. Atomicity khi mất nguồn ở giữa `commitTransaction` và transaction buffer thực tế: chưa có thiết bị cắt nguồn; chỉ có thử staging/reset ở JVM.
2. Xóa transient key thực tế, side-channel, chống fault injection vật lý, độ bền ghi EEPROM: cần kiểm định thiết bị.
3. RAM/persistent tối đa, thời gian RSA keygen/PBKDF2 và APDU timeout: cần đo JAVACOS/thẻ.
4. Pin có 6 chữ số, iteration count1024 phát triển; phụ thuộc CardSecret không xuất và thử PIN online có giới hạn, không phải mật khẩu entropy cao.
5. TTL, consumed challenge, revocation registry và chống hai yêu cầu Backend song song thuộc giai đoạn 2; không tuyên bố đã có trong Applet.
6. Phiên bản bản ghi chặn ở32767; cần thay thẻ/quy trình migration khi hết, không wrap counter.
7. jCardSim 3.0.5.11 mặc định có RNG xác định. POM bật secure RNG; test harness không được chạy thiếu cấu hình này. Không dùng simulator phát hành dữ liệu thật.
8. Ảnh là binary opaque; nén/kiểm tra định dạng nằm phía Host, Applet bảo vệ byte và toàn vẹn.

`PersistenceTest` chỉ ở test classpath; reflection dùng để mô phỏng lỗi bộ nhớ và quan sát invariant. Không đưa harness, reflection, fault injection, secret getter hoặc bypass PIN vào CAP.
