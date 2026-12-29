# Chính sách PIN áp dụng từ Giai đoạn 3

Tài liệu này thay thế mọi hướng dẫn sinh PIN tạm ngẫu nhiên trong các tài liệu Giai đoạn 1–2. Những báo cáo kiểm thử cũ là bằng chứng lịch sử tại thời điểm lập báo cáo.

## Phát hành và kích hoạt

Mọi thẻ mới hoặc cấp lại sử dụng đúng sáu byte ASCII `123456`, `mustChangePin=true`. Trường PIN6 trong INIT_CARD vẫn giữ nguyên để tương thích binary APDU; Applet từ chối mọi PIN khởi tạo khác với SW `6A80`. Admin và Card Agent không được chọn PIN khác. Helper ngẫu nhiên trong Host Tool chỉ còn phục vụ kiểm thử PIN cá nhân và tương thích mã nguồn.

Sau VERIFY_PIN mặc định, Applet chỉ mở khóa cần thiết cho CHANGE_PIN. READ_PROFILE, READ_PHOTO, metadata ảnh, AUTHENTICATE_CARD và AUTHORIZE_TRANSACTION đều bị chặn bởi `needUser()`. PIN mới phải đúng sáu byte ASCII 0–9, khác PIN hiện tại và khác `123456`. Ví dụ `000012` được giữ nguyên sáu byte. OwnerPIN quản lý tối đa ba lần sai liên tiếp; reset/deselect không phục hồi bộ đếm đã khóa.

CHANGE_PIN thành công hủy phiên và khóa RAM. Chủ thẻ phải VERIFY lại bằng PIN mới. Website không tự đổi PIN hộ sinh viên; Backend chỉ chuyển thẻ từ ISSUED_PENDING_VERIFICATION sang ACTIVE sau khi kiểm tra chữ ký RSA thực tế của challenge đăng nhập.

## Cơ chế khóa được giữ nguyên

Đã đối chiếu trực tiếp `KeyDerivation.java`, `CryptoManager.java` và `KEY_MANAGEMENT.md`:

1. Card Secret riêng từng thẻ: HMACKey persistent, ngẫu nhiên 256 bit.
2. Prehash = HMAC-SHA256(CardSecret, `455150494E01 || PIN6`).
3. KEK256 = PBKDF2-HMAC-SHA256(prehash32, salt16, 1024 vòng, dkLen32).
4. Master Key ngẫu nhiên 256 bit được bọc thành 40 byte theo RFC 3394.
5. HKDF-SHA256 từ Master Key dẫn xuất DEK AES128 và MAC Key HMAC256 độc lập.
6. Dữ liệu dùng AES-CBC + HMAC-SHA256 Encrypt-then-MAC; RSA2048 độc lập Master Key, issuer ECDSA P-256 và Challenge–Response được giữ nguyên.

Khi đổi PIN: OwnerPIN xác thực cũ → unwrap MK bằng KEK cũ → salt mới → KEK mới → wrap MK sang slot không hoạt động → kiểm tra staging → cập nhật OwnerPIN không hoạt động → transaction chỉ đổi selector và mustChangePin → xóa khóa tạm/phiên. Không đổi Master Key, DEK, MAC Key, cặp RSA; không mã hóa lại hồ sơ/ảnh. Không có sửa đổi thuật toán tại KeyDerivation/CryptoManager/KeyWrapping.

Các thẻ có cùng PIN mặc định vẫn có salt, Card Secret, MK, wrapped MK và RSA riêng. Không có APDU sản phẩm xuất khóa để chứng minh điều này: kiểm thử bộ nhớ chỉ thực hiện trong jCardSim ở test source.

## Rủi ro được chấp nhận trong phạm vi đồ án

PIN `123456` là công khai. Người giữ thẻ trước khi sinh viên kích hoạt có thể xác thực bằng PIN này và đổi PIN trước chủ thẻ. `mustChangePin` không xác minh danh tính người đang giữ thẻ. Chính sách này **không tương đương mức bảo mật của PIN tạm ngẫu nhiên riêng từng thẻ**.

Quy trình vận hành: hạn chế tiếp cận thẻ chưa bàn giao, xác minh sinh viên khi bàn giao trực tiếp, yêu cầu đổi PIN ngay. Mất thẻ hoặc nghi bị kích hoạt trước: thu hồi danh tính thẻ trên Backend rồi cấp thẻ mới theo quy trình; không reset PIN hoặc bypass. Không tự cập nhật firmware, PIN hay dữ liệu của các thẻ đã phát hành trước đây.

## Thay đổi kiểm thử

Không xóa 65 test Applet hoặc 59 test Backend. Fixture Backend và CardTool smoke chuyển PIN khởi tạo ngẫu nhiên sang mặc định theo chính sách mới; PIN cá nhân kiểm thử vẫn phải khác mặc định. DefaultPinPolicyTest bổ sung các trường hợp bị thiếu. Test MySqlContextTest đổi số migration kỳ vọng từ 2 sang 3 vì thêm hai bảng Agent ở V3; không sửa migration đã áp dụng và không giảm assertion kiểm tra MySQL8.

Kết quả thực chạy và giới hạn nghiệm thu được ghi tại PHASE3_TEST_REPORT.md. Kiểm thử reset trong jCardSim không thay thế thử mất nguồn trên thẻ vật lý.
