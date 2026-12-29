# Phát hành và bàn giao thẻ

## Sáu bước trên Website

1. Quản lý sinh viên → nhập đầy đủ hồ sơ và tải ảnh JPEG/PNG gốc (8 MiB, 16 triệu pixel tối đa). Chỉ sinh viên ACTIVE và không có thẻ/phiên còn hiệu lực mới phát hành được.
2. Header → Card Agent → tạo mã pairing, nhập mã tại terminal Agent. Chọn Agent đã kết nối và reader có thẻ. Chỉ dùng thẻ có Applet AID `F045515549500101`, issuer point đúng đã provision lúc INSTALL.
3. Chọn Phát hành thẻ từ dòng sinh viên → chọn Agent/reader → Tạo phiên phát hành. Backend cấp CardID `SC-YYYYMMDD-NNNNNN` và snapshot hồ sơ/ảnh/version. Không cho nhập CardID hoặc Public Key thủ công.
4. Cá nhân hóa → xác nhận. Agent dùng PIN mặc định `123456`; SELECT/UNISSUED, issuer authentication, INIT khóa riêng, ghi TLV và ảnh đã nén <=4096 bằng chunk192, FINALIZE. Website chỉ hiển thị tiến trình dựa trên progress thật, không tự suy đoán thành công.
5. Agent đọc CardID/status/RSA SPKI và Backend complete cùng phiên. Backend hiển thị ISSUED_PENDING_VERIFICATION. Không đọc hồ sơ/ảnh bằng PIN mặc định để “test nhanh”; không tự đổi PIN trong wizard.
6. Bàn giao trực tiếp cho đúng sinh viên. Hướng dẫn nhập `123456`, đổi sang sáu chữ số khác PIN hiện tại/mặc định, sau đó nhập lại PIN mới. Backend chỉ ACTIVE sau xác minh Challenge–Response RSA của thẻ.

```mermaid
sequenceDiagram
  participant W as Admin Website
  participant B as Backend
  participant C as Card Agent
  participant S as Applet
  W->>B: Start issuance(studentId)
  B-->>W: Session + generated CardID + snapshot
  W->>B: ISSUE job(reader, session, requestId)
  C->>B: Claim scoped job
  C->>S: SELECT, status=UNISSUED
  C->>S: Issuer ECDSA authentication + INIT(default123456)
  S->>S: Random CardSecret / salt / MK / RSA
  C->>B: INITIALIZED + public fingerprint
  C->>S: Profile/photo begin → chunks → commit
  C->>S: FINALIZE
  C->>B: Complete job + exact card/status/publicKey
  B-->>W: Pending first verification
  Note over W,S: Sinh viên phải đổi PIN và xác thực lại ngoài Admin Website
```

## Xử lý lỗi có chủ đích

| Tình huống | Hành động |
|---|---|
| Agent ngoại tuyến / không reader / chưa có thẻ | Kết nối đúng thiết bị, pairing lại khi hết hạn; không ghi chip |
| SELECT sai AID | Dừng; kiểm tra INSTALL/CAP/issuer point, không thử APDU khác |
| Chip đã phát hành | Từ chối INIT; không xóa hoặc ghi đè |
| Thẻ bị rút / APDU ghi lỗi | Không tự reconnect trong job; kiểm tra trạng thái chip và cùng phiên |
| Chip ISSUING sau mất RAM | Không hỗ trợ tự resume an toàn; cách ly thẻ, kiểm tra trực tiếp, ghi nhận phiên thất bại khi đã xác nhận |
| Finalize xong nhưng mất ACK | Mở lại mã phiên, chọn cùng thẻ/reader, đối soát CardID + fingerprint đã được Backend ghi nhận |
| Chưa có fingerprint Backend | Không tự chấp nhận thẻ khác; đối chiếu biên nhận public metadata ở máy phát hành và xử lý thủ công |
| Nhấn nhiều lần | requestId/cùng Agent/cùng phiên ngăn trùng; không tự cấp CardID khác |
| Thay thẻ giữa các lần kết nối | CardID và fingerprint phải khớp; mismatch dừng |
| Phiên hết TTL | Không tự nối sang phiên mới; giữ chip để kiểm tra, không suy ra MySQL rollback đã xóa dữ liệu chip |

Mã phiên cần được lưu khi đóng wizard. Quản lý Smart Card → Mở lại phiên phát hành nhận mã này để đối soát. Sau khi phiên đã hoàn tất, không khởi tạo lại thẻ. Nếu thất bại thật sự, cán bộ ghi nhận thất bại có kiểm tra và cách ly thẻ dở trước khi phát hành thẻ mới.

## Cấp lại và đồng bộ

Cấp lại: thu hồi danh tính cũ trên Backend (không thể đảo ngược), giữ studentId/lịch sử, phát hành thẻ mới với CardID/khóa riêng và mặc định `123456`. Không reset PIN cũ và không sửa tự động thẻ đã phát hành trước đây.

Đồng bộ: sửa hồ sơ/ảnh gốc ở Backend sẽ tăng profileVersion. Website hiển thị chip synced version và cần đồng bộ. Chọn thao tác chip → SYNC_PROFILE → đúng thẻ/fingerprint → sinh viên nhập PIN kín tại terminal Agent. Applet phải hoàn thành first-change và holder unlock trước khi ghi. Ghi xong logout; Backend chỉ ACK version hiện hành. Không nhập PIN vào Website, không có recovery key.
