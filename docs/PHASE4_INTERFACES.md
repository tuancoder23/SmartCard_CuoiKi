# Interface cho Giai đoạn 4 — ứng dụng sinh viên JavaFX

Giai đoạn3 không triển khai JavaFX, không tạo tài khoản/password sinh viên. Các contract Giai đoạn1–2 được giữ để JavaFX tích hợp trực tiếp.

## PC/SC và PIN

Tái sử dụng CardClient với transport PCSC. AID `F045515549500101`, CLA80. SELECT → GET_CARD_ID11, GET_STATUS10. Thẻ mới có mustChangePin1 và mặc định `123456`. Nhập kín sáu chữ số ASCII trong char/byte array, không parse integer. VERIFY20 mặc định chỉ cho CHANGE21; PIN mới khác hiện tại và mặc định. CHANGE thành công hủy phiên, phải VERIFY mới lại. SW63Cx phản ánh số lần còn lại, 6983 bị khóa; không auto retry PIN hoặc bypass bằng SELECT/reset. Không log APDU data/PIN.

## Đăng nhập

POST `/card/auth/challenge` `{cardId}` → challengeId, apduData32, signedPayload, expiresAt. VERIFY_PIN mới → AUTHENTICATE_CARD51(apduData32) → POST `/card/auth/verify` `{challengeId,signature:base64}`. Backend xác minh RSA2048 và domain/CardID/nonce rồi tạo opaque USER session. Chỉ bước này chuyển pending card ACTIVE. Token giữ trong memory, rút thẻ/logout thì revoke session, clear PIN/keys và kết thúc local authorization.

## Bằng chứng từng giao dịch

POST `/user/transactions/challenge` với purpose và đúng target:

| Purpose | Trường bắt buộc | Gửi proof tới |
|---|---|---|
| BORROW_REQUEST | equipmentId, reason, expectedReturnAt; expectedBorrowAt tùy chọn | POST `/user/borrow-requests` |
| BORROW_HANDOVER | borrowRequestId đã APPROVED | POST `/user/transactions/{challengeId}/authorize` |
| RETURN_REQUEST | borrowRecordId chưa trả | POST `/user/return-requests` |
| RETURN_CONFIRMATION | borrowRecordId có return request PENDING | POST `/user/transactions/{challengeId}/authorize` |

Mỗi lần VERIFY_PIN lại → AUTHORIZE_TRANSACTION52 với apduData65 nguyên byte Backend trả → proof `{challengeId,signature}`. Không tự tạo/serialize lại payload UUID, action hoặc nonce trên client. Grant giao dịch dùng một lần. Chữ ký đăng nhập không được tái dùng làm transaction proof. TTL/purpose/context/session/owner được Backend kiểm tra.

Admin Website polling metadata proof VERIFIED theo target và chỉ xác nhận vật lý sau khi proof hợp lệ. Không gửi PIN cho Admin/Backend. Client JavaFX thông báo đã chuẩn bị proof, chưa kết luận đã bàn giao/trả cho tới khi Backend có borrow_record/returnedAt.

## Dữ liệu và thiết bị

GET `/user/profile`, `/user/profile/photo`, `/user/equipment`, `/user/equipment-categories`, `/user/borrow-eligibility`, `/user/borrow-requests`, `/user/borrow-records`, `/user/history`, `/user/return-requests`, `/user/violations`. Quyền sở hữu phía Backend, không nhận studentId từ client để đổi chủ thể.

Đọc hồ sơ/ảnh từ thẻ chỉ sau PIN cá nhân đã xác thực và first-change hoàn tất. Phân biệt dữ liệu MySQL và chip, syncedProfileVersion/profileSyncRequired. Sửa hồ sơ Admin không đồng nghĩa chip đã đổi. Đồng bộ qua Agent phải holder unlock, không recovery key. Thẻ mất/khóa: Admin thu hồi/cấp mới hoặc trả ngoại lệ có lý do; không reset PIN.

## Bổ sung khi triển khai JavaFX

`StudentReadModels` bổ sung đúng 8 operations để tránh JavaFX tự join hoặc tải giới hạn 100 dòng từ API cũ. API cũ vẫn giữ nguyên.

| GET `/api/v1/user/...` | Response |
|---|---|
| `workspace` | `{profile,card,dashboard}`; số liệu/eligibility và serverTime theo USER session |
| `views/categories` | Page Category `{id,name,description,status}` ACTIVE |
| `views/equipment` | Page `{equipment,categoryName}`; filter search/status/categoryId |
| `views/requests` | Page `{request,equipment,categoryName,requestedAt,handoverProof}` |
| `views/borrows`, `views/history` | Page `{borrow,equipment,categoryName,returned,returnProof,violations}` |
| `views/returns` | Page `{returned,borrow,equipment,categoryName,confirmationProof}` |
| `views/violations` | Page `{violation,equipment,categoryName,createdAt}` |

Page: `{items,page,size,total}`, page bắt đầu 0, size tối đa 100; hỗ trợ search/status phù hợp từng resource. `studentId` luôn từ Actor, không lấy từ filter. Proof metadata chỉ có `{id,purpose,targetId,expiresAt}`; không trả signature. `returned` là object yêu cầu trả, không phải `returnedAt` của phiếu mượn.

OpenAPI hiện hành: [OPENAPI_PHASE4.json](OPENAPI_PHASE4.json), xuất từ Backend đang chạy, 94 operations. OPENAPI_PHASE3.json giữ làm snapshot lịch sử. Binary APDU: APDU_SPECIFICATION.md. Fixture JavaFX mới điều khiển FXML thật và một Simulator dùng chung với Agent; tất cả chỉ ở test sources, không đóng gói vào production.
