# Hợp đồng chuyển tiếp Giai đoạn 5

Giai đoạn 4 cung cấp Student JavaFX + read models cho USER. Các quy trình Applet, issuer, Agent và Admin Website giữ nguyên.

## Hợp đồng cần giữ

- APDU/AID/SW/TLV/binary signing: [APDU_SPECIFICATION](APDU_SPECIFICATION.md), [PHASE4_INTERFACES](PHASE4_INTERFACES.md). Không đổi encoding riêng phía UI.
- HTTP hiện hành: [OPENAPI_PHASE4.json](OPENAPI_PHASE4.json), 94 operations. Token opaque RAM-only; role/ownership server-side.
- Client seam `CardReaders` → `CardClient`; production PC/SC, test adapter chỉ trong test sources. Mọi APDU, begin/endExclusive và close cùng owner thread.
- `StudentCoordinator` public futures, `SessionManager` generation/snapshot; controller chỉ cập nhật FX controls. Không thêm PIN vào DTO HTTP hoặc cache.
- PIN sáu ASCII, default123456, first-change do Applet cưỡng chế, ba lần sai, đổi PIN chỉ rewrap và yêu cầu đăng nhập lại. Không reset PIN.
- Admin physical handover/return vẫn cần proof VERIFIED theo session/target/TTL. Student không tự xác nhận vật lý hoặc phí.

## Nghiệm thu tiếp theo

1. Triển khai Applet đúng issuer trên thẻ thật; ghi nhận loại chip/runtime/reader/driver/firmware và kết quả CAP hiện có.
2. Chạy lại kết nối/đổi PIN/login/profile/photo/bốn purpose/removal trên PC/SC thực tế; kiểm tra thread ownership của driver và cạnh tranh reader.
3. Đo dung lượng, thời gian KDF/rewrap/ảnh/chữ ký, timeout thực tế và power-cut atomicity. Không suy từ jCardSim.
4. Hoàn thiện APDU secure messaging theo thiết kế được phê duyệt, HTTPS/PKI, vòng đời issuer keystore, phân quyền OS và xử lý máy client mất kiểm soát.
5. Kiểm tra đóng gói/cập nhật/gỡ cài đặt trên máy Windows khác; code signing/bộ cài có yêu cầu riêng. App-image hiện tại chưa ký và không phải MSI.
6. Kiểm thử khả dụng, DPI/độ phân giải, hỗ trợ bàn phím, lỗi mạng và vận hành đồng thời nhiều reader/người dùng.
7. Xem xét chính sách cấp PIN/kiểm tra danh tính lúc bàn giao nếu mở rộng khỏi đồ án; hiện defaultPIN công khai vẫn là quyết định có rủi ro đã ghi nhận.

Full-system fixture là bằng chứng phát triển một thẻ logic dùng chung, không được triển khai như dịch vụ production hoặc thay thế nghiệm thu phần cứng. Không mang capability/credential/issuer test key từ `.tools` sang môi trường dùng thật.
