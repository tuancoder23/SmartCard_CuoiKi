# REST API v1

Base path `/api/v1`. Hợp đồng máy đọc đầy đủ được xuất từ backend đang chạy: [OPENAPI_PHASE2.json](OPENAPI_PHASE2.json). Swagger interactive: `/swagger-ui/index.html` khi profiledev được bật. Schema dùng fully qualified names để các record Input/View ở những module khác nhau không bị gộp nhầm.

## Quy ước

JSON UTF8, Instant ISO8601 UTC, UUID chuỗi36ký tự cho khóa nội bộ. CardID đọc từ chip là `SC-YYYYMMDD-NNNNNN`, khác UUID row card. Signature/public key/APDU bytes dùng base64 chuẩn, token session dùng base64url không padding. Không có field PIN trong API.

Protected API cần `Authorization: Bearer <token>`. Admin/User được lấy từ session, không từ JSON. Request chứa field không được khai báo bị từ chối400. Body lỗi `{code,requestId,timestamp}`; lỗi authentication filter tối giản `{code}`; không trả stack trace. Các status chính:400 input,401 authentication/session/signature,403 role/owner,404 resource,409 workflow/constraint/concurrency,429 rate limit.

Danh sách phân trang dùng `page` bắt đầu0, `size` mặc định20/tối đa100. Response `{items,page,size,total}`. Server clamp page/size, không trả Entity/password hash/token hash/BLOB trong danh sách. GET ảnh là bytes đúng content type, có kiểm soát quyền.

## Authentication

| Method | Path | Body / kết quả |
|---|---|---|
| POST | /admin/auth/login | username/password → token, role, principalId, cardId, expiresAt |
| POST | /card/auth/challenge | cardId dạng nhãn chip → challengeId/nonce/apduData/signedPayload/expiresAt |
| POST | /card/auth/verify | challengeId/signature → USER session; có thể activate pending card |
| POST | /auth/logout | Bearer → revoke session |
| GET | /auth/me | Actor hiện tại, không chứa token |

## Admin

| Module | API |
|---|---|
| Student | GET/POST `/admin/students`; GET/PUT `/admin/students/{id}`; POST `/admin/students/{id}/status`; GET/POST multipart `/admin/students/{id}/photo` |
| Card | GET `/admin/cards?studentId=…`; POST `/admin/cards/issuances`; GET `/admin/cards/issuances/{id}` và `/photo`; POST `/issuances/{id}/complete`, `/fail` |
| Card lifecycle | POST `/admin/cards/{id}/lock`, `/unlock`, `/revoke`, `/profile-sync` |
| Equipment | GET/POST `/admin/equipment`; GET/PUT `/admin/equipment/{id}`; POST `/admin/equipment/{id}/status`; GET/POST `/admin/equipment-categories` |
| Borrow | GET `/admin/borrow-requests` và `/{id}`; POST `/{id}/approve`, `/{id}/reject`, `/{id}/handover`; GET `/admin/borrow-records` |
| Return | GET `/admin/return-requests`; POST `/admin/return-requests/{id}/confirm`; POST `/admin/borrow-records/{id}/exceptional-return` |
| Violation | GET `/admin/violations`; POST `/admin/violations/{id}/settle` |
| Operations | GET `/admin/dashboard`, `/admin/audit-logs`, `/admin/settings`; PUT `/admin/settings/{key}` |

Create/update Student cần studentCode, fullName, dateOfBirth, gender0/1/2, className, faculty, email, phoneNumber. Ảnh upload multipart part tên `file`, JPEG/PNG, tối đa8MiB và16triệu pixels. Upload tăng profileVersion. DB lưu bản gốc; Host tạo ảnh nén4KiB cho thẻ.

Create equipment cần equipmentCode/categoryId/name/serialNumber/replacementValue/physicalCondition, description tùy chọn. Category phải ACTIVE. Trạng thái khả dụng không được chỉnh trực tiếp khi đang trong workflow. Tạo category dùng `{name,description}`.

Start issuance `{studentId}`. Complete `{publicKey}` là SPKI DER base64; chỉ Admin mở session, key chưa đăng ký ở thẻ khác. Fail/lock/revoke/reject dùng `{reason}`. Profile sync acknowledgment `{version}` chỉ dành cho trusted Host Admin sau ghi chip đúng quyền; không phải lệnh bypass PIN.

Handover `{challengeId}` trỏ proof BORROW_HANDOVER đã VERIFIED. Confirm return `{challengeId,condition,repairFee?,note?}`; condition GOOD/DAMAGED/LOST, DAMAGED cần repairFee không âm. Exceptional return cùng DTO nhưng **không có challengeId**, bắt buộc exceptionReason giải thích xác minh danh tính; server ghi nhận không có PIN proof.

## User

| API | Nội dung |
|---|---|
| GET /user/profile và /photo | Hồ sơ/ảnh chính mình |
| GET /user/equipment, /{id}, /user/equipment-categories | Thiết bị/danh mục; không hiện RETIRED ở user view |
| GET /user/borrow-eligibility?equipmentId=… | Eligible/reasons/currentlyBorrowed/reserved/maximum |
| POST /user/transactions/challenge | Tạo registry cho một ý định giao dịch |
| POST /user/transactions/{id}/authorize | challengeId/signature; chuẩn bị proof handover/return confirmation |
| POST /user/borrow-requests | challengeId/signature BORROW_REQUEST |
| GET /user/borrow-requests và /{id} | Chỉ request của mình |
| POST /user/borrow-requests/{id}/cancel | Hủy request còn pending/approved |
| GET /user/borrow-records, /user/history | Lịch sử của mình |
| POST /user/return-requests | challengeId/signature RETURN_REQUEST |
| GET /user/return-requests, /user/violations | Chỉ dữ liệu của mình |

Tạo transaction challenge:

```json
{
  "purpose": "BORROW_REQUEST",
  "equipmentId": "UUID thiết bị từ API",
  "reason": "Thực hành môn học",
  "expectedBorrowAt": "2026-12-28T03:00:00Z",
  "expectedReturnAt": "2026-12-29T03:00:00Z"
}
```

BORROW_HANDOVER dùng borrowRequestId; RETURN_REQUEST/RETURN_CONFIRMATION dùng borrowRecordId. Backend lấy equipment/target/time từ dữ liệu đã kiểm chứng, không nhận role/student identity. Khi gửi endpoint nghiệp vụ chỉ dùng challengeId/signature; không gửi lại nội dung có thể bị thay đổi. Xem [Transaction authorization](TRANSACTION_AUTHORIZATION.md).

## Swagger và CLI

Đăng nhập Admin bằng username/password đã bootstrap, copy token vào nút Authorize; ba endpoint public login/challenge/verify không yêu cầu Bearer. Những endpoint còn lại tự gửi Bearer theo security scheme. Không dùng PIN sinh viên làm password Admin.

Luồng Smart Card thật dùng `CardClient` hoặc bài tích hợp:

```powershell
mvn -f backend/pom.xml "-Dmaven.repo.local=E:/SmartCard_CuoiKi/.tools/m2" "-Dtest=SmartCardEndToEndTest" test
```

Bài test chạy API qua MockMvc nhưng service/JPA/Flyway/MySQL là thật, và chữ ký được tạo từ Applet jCardSim thật; không mock verifier. Protected route HTTP thật và Swagger cũng đã được kiểm tra khi chạy JAR độc lập. Toàn bộ operation/schema nằm trong JSON OpenAPI; danh sách operation tự động xuất trong báo cáo kết quả.
