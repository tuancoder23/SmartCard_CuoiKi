# Kiểm tra bảo mật Giai đoạn 5

Môi trường tự động: jCardSim/JVM, Backend/MySQL8 schema_test, React và JavaFX thật. Kết quả native/physical có mục riêng, không cộng vào PASS tự động.

| Nhóm | Bằng chứng | Kết quả |
|---|---|---|
| PIN6ASCII/default/first change/3 retry/reset-deselect | Bộ75 Applet/Host và56 Student: VERIFY counters, không truy cập trước đổi, reauth sau đổi, không retry VERIFY/CHANGE | PASS tự động |
| Key management | Applet/KDF/CryptoManager không sửa; regression đổi PIN giữ key/ciphertext/profile/photo | PASS hồi quy tự động |
| Issuer/INSTALL contract | Public cert EC + raw point65 byte khớp; nguồn install bắt buộc65 và issuer signature fixtures | PASS kiểm tra public contract; issuer native BLOCKED |
| Ownership/roles | Backend transaction/security/integration suite: USER/Admin, own records, session/card status | PASS tự động |
| Challenge/purpose/TTL/context/replay | Backend và Applet fixtures dùng chữ ký Applet thật; các trường hợp sai purpose/TTL/context bị từ chối | PASS tự động |
| No duplicate mutation retry | Client HTTP mutation chỉ gửi một lần khi5xx/mất response; constraints Backend giữ nguyên | PASS tự động |
| Late callback/session cleanup | Admin401 cũ không xóa session mới; login về sau close được revoke; card loss/generation giữ dữ liệu cũ khỏi UI | PASS tự động |
| Secret handling | Không thêm PIN vào DTOHTTP/MySQL/log; keystore chỉ prompt kín; public receipt không chứa PIN/nonce | PASS phạm vi source/regression; không phải chứng nhận mọi máy client |
| Schema isolation | .env không đè process; script và IntegrationSupport từ chối URL ngoài loopback8081/schema_test trước startup | PASS guard |
| JAVACOS wrong issuer/card removal/real reader contention | Không có profile test được xác minh; reader present=false | BLOCKED |
| APDU secure messaging/HTTPS deployment/OS trust | Giai đoạn5 giữ kiến trúc, không tuyên bố hoàn thiện phần này | NOT_RUN nghiệm thu triển khai |

PIN mặc định công khai123456 cho phép người giữ card trước kích hoạt nhập và đổi PIN. Đây là chính sách đồ án được lựa chọn, không tương đương PIN tạm ngẫu nhiên. Cần bàn giao trực tiếp, kiểm tra danh tính và đổi ngay lần đầu. Không bổ sung reset/bypass PIN.

Token RAM-only; nếu mạng không cho xác nhận logout thì client phải báo chưa xác nhận và Backend token có thể còn tới TTL. Sửa close xử lý token đến muộn trong vòng đời process còn chạy; cưỡng bức kill/crash vẫn cần dựa vào TTL. Không hứa revoke sau process bị kill.

Không chạy thử sai PIN/khóa/cấp lại trên card hiện có của người dùng, không export private/master/DEK, không can thiệp mật mã hoặc hạ thuật toán. Physical APDU transport và máy client bị kiểm soát vẫn cần nghiệm thu riêng.
