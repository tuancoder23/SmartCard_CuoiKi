# Kết nối thẻ, đọc chip và rút thẻ

## PC/SC

```mermaid
sequenceDiagram
 participant FX as FX thread
 participant W as student-card-owner
 participant R as PC/SC reader
 participant M as Monitor
 FX->>W: Liệt kê reader / chọn tên
 W->>R: Kiểm tra present / connect / beginExclusive
 W->>R: SELECT AID / GET_STATUS10 / GET_CARD_ID11 / GET_PUBLIC_KEY50
 W-->>FX: Identity(cardId, SHA256(SPKI), status)
 M->>R: waitForChange / CARD_REMOVAL
 M-->>FX: Thẻ mất: tăng generation / khóa UI / clear PII
 M->>W: Xếp tác vụ giải phóng
 W->>R: LOGOUT23 / endExclusive / disconnect
 Note over W,R: Cùng thread acquire / APDU / release
```

`TerminalFactory` được khởi tạo lười trên worker/monitor, không gọi driver khi dựng giao diện. Chọn reader bằng tên, không bằng thứ tự. CardClient hiện có thực hiện PC/SC exclusive. Public constructor nhận `Transport` và `AutoCloseable` chỉ bổ sung khả năng quản lý vòng đời adapter test; không thay binary APDU.

Các APDU trong một kết nối chạy tuần tự. Monitor chỉ đọc hiện diện/trạng thái removal, không xen VERIFY hoặc thao tác cá nhân vào worker. Cắm lại cùng thẻ vẫn tạo generation mới và yêu cầu xác thực lại.

### Giao dịch PC/SC độc quyền trên Windows

Windows có thể reset thẻ nếu giao dịch độc quyền không có hoạt động quá 5 giây; xem [SCardBeginTransaction của Microsoft](https://learn.microsoft.com/en-us/windows/win32/api/winscard/nf-winscard-scardbegintransaction). Khi chờ người dùng trên giao diện, chỉ kiểm tra hiện diện reader không giữ sống card transaction.

CardConnectionManager xếp GET_STATUS lên chính owner worker sau khoảng 2 giây không có APDU. Tối đa một tác vụ keep-alive chờ; không xen vào giữa VERIFY và SIGN vì chúng cùng một operation tuần tự. Không giữ PIN cho keep-alive, không tự gửi lại VERIFY/CHANGE/transaction proof. Lỗi keep-alive vẫn vô hiệu hóa phiên và giải phóng thẻ. Đã kiểm tra bằng mô phỏng timeout và đọc trạng thái trên JAVACOS thật sau 6,5 giây chờ; nghiệm thu thẻ vật lý vẫn riêng.

## Đọc hồ sơ và ảnh

Sau LOGIN hợp lệ, GET metadata `44` trả 8 byte theo thứ tự u16: **photoSize, chunkSize=192, photoVersion, profileSize**. Photo version không phải Backend profileVersion; không so trực tiếp hai số này.

CardClient đọc profile `33`, photo `43` theo offset/chunk hiện có. Giới hạn photo 4096 byte; client giới hạn profile 768 byte. TLV phải đủ tag 1–8 đúng thứ tự, length u16 big-endian, không trùng tag/thiếu tag/trailing bytes; UTF-8 lỗi bị từ chối. Giới hạn byte từng field lần lượt 20,80,10,1,24,48,64,16. Ngày sinh và giới tính được kiểm tra trước khi hiển thị. JavaFX kiểm tra ảnh decode hợp lệ. Không giải mã khóa hoặc ciphertext trong JavaFX: Applet quyết định quyền đọc và trả plaintext được phép.

UI lấy họ tên, mã sinh viên, lớp, ngày sinh, khoa, email, điện thoại và ảnh từ chip. Backend profile chỉ đối chiếu; `profileSyncRequired` hoặc nội dung khác nhau dẫn tới cảnh báo. Student App không ghi hồ sơ lên chip.

## Rút thẻ và lỗi giữa chừng

```mermaid
sequenceDiagram
 participant R as Reader monitor
 participant S as SessionManager
 participant FX as JavaFX
 participant W as Card worker
 participant B as Backend
 R->>S: Invalidate generation
 S->>FX: Khóa màn hình, xóa nhãn/ảnh/bảng/dialog/PIN field
 S->>W: LOGOUT / giải phóng connection
 S->>B: POST auth/logout bằng token cũ (best effort)
 alt Backend xác nhận
  B-->>S: Token đã thu hồi
 else Mất mạng / hết timeout
  S-->>FX: Khóa cục bộ; chưa xác nhận thu hồi từ xa
 end
 Note over FX,W: Tác vụ native có thể vẫn hoàn tất; callback cũ không được cài lại phiên
```

Cancel/đóng dialog không thể hủy một APDU đã gửi. Nếu request nghiệp vụ đã rời client mà mất phản hồi, phải tra cứu trạng thái Backend sau đăng nhập lại. Không tự retry VERIFY/CHANGE; PIN change mất phản hồi được báo kết quả chưa xác định, không thử lần lượt PIN cũ/mới.

## Chẩn đoán reader

Không có reader → kiểm tra USB/driver/Windows Smart Card rồi tải lại. Reader bận → đóng đúng chương trình đang giữ thẻ. Sai AID/chip chưa phát hành/ghi dở → Admin kiểm tra issuance; Student App không khởi tạo lại. PIN blocked → cấp lại theo quy trình hiện có; SELECT, reset, deselect không mở khóa OwnerPIN. Backend không biết thẻ/thu hồi/hết hạn/sinh viên khóa → không cho mở phiên nghiệp vụ.
