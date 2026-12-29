# Thiết kế bảo mật Giai đoạn 3

## Danh tính và phiên

Website chỉ chấp nhận ROLE_ADMIN sau khi `/auth/me` xác nhận principalType ADMIN. Token opaque nằm trong memory; không localStorage/sessionStorage/URL/log. Refresh trang yêu cầu đăng nhập lại. 401 xóa session, hết expiresAt tự hủy trong RAM; focus kiểm tra phiên; logout gọi Backend revoke rồi xóa cache. Backend vẫn là nguồn phân quyền thực tế. Không có đăng ký công khai hoặc mật khẩu sinh viên.

Fetch timeout15 giây, credentials omit, no-store, không follow redirect và không tự retry mutation. UI không hiển thị server message/stack trace tùy ý; chỉ thông báo tiếng Việt theo code/status đã biết. 409 yêu cầu tải lại trạng thái, không lặp thao tác vật lý. Ant Design/React escape text; ảnh lấy qua Bearer rồi Blob URL, không token trong URL ảnh; URL được revoke khi unmount.

## Agent

Chọn outbound polling nên không có endpoint Local HTTP cho website bất kỳ tấn công. Không CORS wildcard hoặc đưa issuer crypto vào JavaScript. Backend `/agent/**` đi qua service xác thực token Agent riêng trên mọi thao tác; permitAll ở SecurityConfig chỉ để không diễn giải Agent token như session Admin. Pairing là ngoại lệ duy nhất dùng mã 256bit ngẫu nhiên, TTL120s và redeem một lần.

Agent session gắn đúng Admin session, TTL<=30 phút và <=Admin expiry. Database chỉ giữ hash của pairing/token/nonce. Job có target/reader/CardID/fingerprint/requestId/nonce/deadline5phút. Claim một lần, không chạy song song trên cùng Agent/cùng issuance; khóa issuance trong transaction để chặn hai Agent cùng phiên. Complete idempotent chỉ khi cùng nonce và kết quả công khai giống hệt; nonce sai, Agent khác hoặc đổi kết quả bị từ chối.

Quyền Admin được xác minh lại trước heartbeat/claim/progress/complete. Tuy nhiên thu hồi phiên không thể đảo ngược APDU đã được thực hiện trước đó, cũng không ngắt tức thời chip giữa một job đang chạy. Không tuyên bố MySQL có transaction phân tán với thẻ. Job ngắn hạn, không reconnect giữa lần ghi, cần reconcile khi mất kết nối.

Issuer Private Key từ PKCS12 đã tồn tại; password prompt kín, không CLI/env/browser/DB. PKCS12 bảo vệ lúc lưu, không phải HSM; khóa private có thể nằm trong RAM tiến trình Agent. Không có export/sign arbitrary/APDU arbitrary/reset PIN/đổi issuer trái phép. Việc INSTALL issuer point giữ nguyên contract Giai đoạn1. Agent là workstation tin cậy được cán bộ cho phép pairing, không phải chứng thực phần cứng mới.

Biên nhận chỉ public metadata để đối soát. Profile/ảnh snapshot có thể xuất hiện trong RAM Agent lúc ghi và phải được bảo vệ bởi quyền tài khoản Windows/TLS. Không ghi PIN/profile/photo trong audit/job result. Chuỗi pairing/Agent token ở RAM Java có giới hạn xóa tức thời của JVM; không tuyên bố secure erasure của String. PIN chủ thẻ dùng byte/char array và wipe sau thao tác.

## Chính sách PIN và khóa

Xem [PIN_POLICY_UPDATE](PIN_POLICY_UPDATE.md). Default `123456` chỉ cho thẻ mới/cấp lại, không tự cập nhật thẻ cũ. Applet chặn chức năng trước đổi PIN, không chỉ UI. PIN mới sáu ASCII digits, khác hiện tại/mặc định. OwnerPIN ba lần sai giữ qua reset/deselect. Đổi PIN rewrap MK nguyên giá trị, salt/KEK mới, selector atomic, logout/reverify; không reencrypt hồ sơ/ảnh và không đổi RSA.

Card Secret per-card, PBKDF2/HKDF/RFC3394/AES-CBC-HMAC/ECDSA/RSA/Challenge–Response không bị giản lược. Rủi ro công khai default PIN trước bàn giao được chấp nhận cho đồ án, không ngang mức PIN ngẫu nhiên riêng. PIN không nằm trong Database/localStorage/log/audit. Admin không xem hoặc reset PIN. Cấp lại thu hồi danh tính cũ, cấp CardID và khóa mới, giữ lịch sử.

## Giao dịch nghiệp vụ

```mermaid
flowchart LR
  R[Yêu cầu mượn có chữ ký] --> A[Admin phê duyệt / kiểm tra điều kiện]
  A --> V[RESERVED / có TTL]
  V --> P[Student fresh VERIFY + BORROW_HANDOVER proof]
  P --> H[Admin handover / Backend kiểm tra lại]
  H --> B[BORROWED + borrow_record]
  B --> Q[Student RETURN_REQUEST proof]
  Q --> T[Chưa ghi returnedAt]
  T --> C[RETURN_CONFIRMATION fresh proof]
  C --> F[Admin kiểm tra và tiếp nhận]
  F --> D[Backend thời điểm thực nhận + phí + trạng thái]
```

UI không ký thay sinh viên, không dùng issuer key giả RSA student proof, không tin `pinVerified=true`. Danh sách proof chỉ hiển thị metadata; business commit kiểm tra TTL/purpose/owner/context/session/signature lại. ReturnedAt và phí chính thức do Backend. Trả ngoại lệ chỉ khi danh tính/thẻ không khả dụng, lý do >=10 ký tự, không gắn proof giả và có audit. Vi phạm không chặn tiếp nhận trả.

## Vận hành và giới hạn

Development: HTTP loopback, Vite proxy cùng origin. Production cần HTTPS và reverse proxy cùng origin, chính sách CSP phù hợp bundle/ảnh Blob, TLS JDBC và tài khoản DB tối thiểu quyền. Không tự sửa MySQL root/password, không DROP/reset database. Script dừng chỉ PID/start time/command line đúng workspace, không đụng process khác/MySQL.

APDU chưa có secure messaging: không hứa chống nghe lén tại PC/SC hoặc máy trạm đã bị xâm nhập. Phần cứng/JAVACOS, mất nguồn atomic, bộ nhớ và thời gian KDF phải nghiệm thu riêng. Test-only BrowserFixture không nằm trong runtime JAR; chỉ cho schema `_test`, test secret/Host/loopback, không Origin. Tuyệt đối không mở fixture trong production hoặc đưa thẻ thật vào test harness.
