# Hợp đồng Card Agent

Agent production không mở HTTP port. Tất cả endpoint dưới đây nằm ở Backend `/api/v1`. Admin dùng Bearer session; Agent dùng Bearer token riêng do pairing cấp. Các request/response chính xác được mô tả trong source AgentController/AgentService và OPENAPI_PHASE3.json.

| Endpoint | Quyền | Chức năng |
|---|---|---|
| POST `/admin/card-agents/pairings` | Admin | Trả id, code một lần, expiresAt (120 giây) |
| GET `/admin/card-agents` | Admin | Agent thuộc đúng session; connected dựa heartbeat <15 giây |
| POST `/admin/card-agents/{id}/jobs` | Admin sở hữu Agent | operation, targetId, reader, requestId UUID |
| GET `/admin/card-agents/jobs/{id}` | Admin sở hữu | trạng thái, stage, deadline, public result |
| POST `/agent/pair` | Mã pairing một lần | `{code}` → `{id,token,expiresAt}` |
| POST `/agent/heartbeat` | Agent | `{readers:[{name,present}]}` |
| POST `/agent/claim` | Agent | Job kế tiếp + nonce chỉ trả khi claim; không job → body rỗng |
| POST `/agent/jobs/{id}/progress` | Agent + nonce | stage, cardLabel, publicKey lúc INITIALIZED |
| POST `/agent/jobs/{id}/complete` | Agent + nonce | success/errorCode, cardLabel, publicKey, chipStatus, profileVersion |

Danh sách operation đóng: INSPECT, ISSUE, RECONCILE_ISSUANCE, LOCK_CHIP, UNLOCK_CHIP, SYNC_PROFILE. Không nhận số INS/APDU hay payload ký tùy ý từ browser.

INSPECT không có targetId. ISSUE/RECONCILE_ISSUANCE dùng issuance session id. LOCK_CHIP/UNLOCK_CHIP/SYNC_PROFILE dùng id UUID của smart_cards, khác CardID in trên thẻ. Reader là tên chính xác từ inventory. requestId dùng lại chỉ cho cùng một thao tác/cùng ngữ cảnh; khác nội dung →409. Không tạo song song job chưa hết hạn trên cùng Agent hoặc cùng phiên issuance. ISSUE đã thử một lần thì phải đối soát, không tự khởi tạo lại.

Job TTL 300 giây; token Agent tối đa 1800 giây và không dài hơn phiên Admin. Mọi heartbeat/claim/progress/complete kiểm tra phiên Admin còn sống. Token Agent không thể dùng trên API Admin/User. Nonce job lưu hash, không ghi vào result hoặc biên nhận. Hoàn thành lại với cùng nonce và đúng public result là idempotent; thay kết quả →409. Sai Agent/nonce →403; hết hạn →409. Phiên Agent/Admin không hợp lệ →401.

`chipStatus` là hex bốn byte GET_STATUS: state, mustChangePin, triesRemaining, authenticated. Phát hành thành công yêu cầu `02010300`, CardID đúng, khóa đúng fingerprint đã ghi nhận và CardService.complete còn hợp lệ. Đây là ranh giới workstation phát hành tin cậy, không phải hardware attestation mới. Backend vẫn yêu cầu first-login proof thực tế trước ACTIVE.

Profile và ảnh snapshot chỉ được trả cho Agent đã claim đúng job, không cho Agent tự chọn URL tải file. Dữ liệu profile/ảnh không lưu trong audit/job result. Reader inventory là metadata cục bộ được cán bộ cho phép khi pairing. Error codes là allowlist, không chuyển exception message hoặc APDU data vào Backend.

## Truy vấn Admin bổ sung

GET `/admin/views/{resource}` có các resource đóng: students, cards, equipment, borrow-requests, borrow-records, return-requests, violations, audit-logs. Các filter tùy loại: search, status, studentId, equipmentId, categoryId, from/to ISO instant, page0, size (1..100). Lọc trên database trước phân trang, không lọc một trang trong browser. DTO chỉ chứa các View đã công khai, không trả entity/ảnh gốc/PIN/khóa bí mật.

GET `/admin/views/borrow-records/{id}` trả join phiếu/sinh viên/thiết bị. GET `/admin/overview` bổ sung tổng thẻ, thẻ pending/locked, sinh viên active, bảo trì và số vi phạm chưa thanh toán, bên cạnh dashboard Giai đoạn2. GET `/admin/transaction-proofs?purpose=BORROW_HANDOVER|RETURN_CONFIRMATION&targetId=UUID` chỉ trả id/purpose/target/expiry của proof VERIFIED, không chữ ký/nonce; thao tác bàn giao/trả vẫn kiểm tra chữ ký và phiên lại tại thời điểm commit.

GET `/admin/views/categories` hỗ trợ tìm kiếm/phân trang toàn bộ danh mục; GET/PUT `/admin/equipment-categories/{id}` đọc/sửa danh mục. API danh sách legacy vẫn giữ contract cũ. GET `/admin/views/borrow-requests/{id}` trả CardID thực, điều kiện hiện tại theo EligibilityService và trang bồi thường chưa thanh toán. Bộ lọc `overdue=true` của borrow-records chỉ lấy phiếu chưa trả có dueAt trước giờ Backend. Return view bổ sung overdueDays và overdueFeeEstimate theo policy hiện tại cho yêu cầu PENDING; đây là dự kiến tại giờ đọc, không ghi returnedAt/violation. Kết quả hoàn tất xem phí đã ghi nhận trong violations, không suy diễn lại phí lịch sử theo policy mới. Violation view trả createdAt để hiển thị ngày ghi nhận.

## Không áp dụng Local HTTP

Không có production route localhost8765 nên kiểm thử CORS/Origin/Host của Local HTTP là N/A. Website chỉ gọi Backend cùng origin qua proxy. Backend không cho CORS wildcard. Dev BrowserFixture có listener test-only18766, yêu cầu Host/loopback/test secret, từ chối Origin; source đó bị loại khỏi JAR production.
