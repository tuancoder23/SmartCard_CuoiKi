# Luồng mượn, bàn giao, trả và vi phạm

> Cập nhật 30/12/2026: sinh viên chỉ nhập PIN/ký khi gửi BORROW_REQUEST và RETURN_REQUEST. Bàn giao/nhận trả do Admin kiểm tra thực tế, ghi chú và tích checkbox; xem [quy trình đang áp dụng](ADMIN_PHYSICAL_CONFIRMATION.md). Các bước proof BORROW_HANDOVER/RETURN_CONFIRMATION dưới đây mô tả thiết kế cũ, không còn áp dụng cho giao dịch mới.

## Mượn và phê duyệt

```mermaid
sequenceDiagram
    participant U as User
    participant B as Backend
    participant A as Admin
    U->>B: Signed BORROW_REQUEST
    B->>B: Eligibility + PENDING request
    A->>B: Approve
    B->>B: Recheck Card/Student/limits, lock Equipment
    B->>B: AVAILABLE thành RESERVED, APPROVED + reservation TTL
    Note over B: Chưa tạo BorrowRecord
    U->>B: Fresh PIN + signed BORROW_HANDOVER, authorize proof
    A->>B: Handover với proofId
    B->>B: Recheck tại thời điểm thực, consume proof
    B->>B: Tạo BorrowRecord, RESERVED thành BORROWED, request FULFILLED
```

Eligibility: Student/Card/session hợp lệ, không khoản UNPAID, không thiết bị quá hạn chưa trả, tổng đang mượn + approved reservations chưa vượt max3, thiết bị phù hợp, thời hạn tối đa7ngày. Các số là system_settings, không hardcode trong logic. Khi handover, giới hạn ngày tính từ **thời điểm bàn giao thực tế**, không dùng expectedBorrowAt trong tương lai để kéo dài vượt chính sách.

Request state: PENDING→APPROVED/REJECTED/CANCELLED; APPROVED→FULFILLED/CANCELLED/EXPIRED. Cancellation/expiry giải phóng reservation, không sinh phiếu mượn. Không đổi trạng thái thiết bị thủ công khi RESERVED/BORROWED/INSPECTION. FK/UNIQUE và lock ngăn hai Admin cấp cùng thiết bị.

## Trả thực tế

```mermaid
sequenceDiagram
    participant U as User
    participant A as Admin
    participant B as Backend
    U->>B: Signed RETURN_REQUEST
    B->>B: Tạo PENDING ReturnRequest
    Note over B: BorrowRecord vẫn chưa returned, quá hạn vẫn tính
    A->>A: Nhận thiết bị và kiểm tra tình trạng
    U->>B: Fresh PIN + signed RETURN_CONFIRMATION, authorize proof
    A->>B: Confirm với proof, condition, repairFee nếu cần
    B->>B: Consume proof + physical returnedAt + trạng thái Equipment
    B->>B: Ghi OVERDUE và DAMAGED hoặc LOST nếu có
```

GOOD→AVAILABLE, DAMAGED→MAINTENANCE, LOST→LOST. Thời gian gửi yêu cầu không phải returned_at. Nợ/vi phạm không chặn tạo yêu cầu trả; không dùng eligibility mượn để cấm hoàn trả.

Nếu thẻ gắn với phiếu mượn bị khóa/thu hồi/hết hạn hoặc Student bị khóa, Admin có thể gọi exceptional-return, cung cấp lý do xác minh danh tính tối thiểu10ký tự. Không nhận challengeId trong quy trình này; lưu exceptional=true, confirmation proof NULL và audit action riêng. Không giả chữ ký hoặc đánh dấu đã xác thực PIN. Với thẻ thay thế hoạt động, ưu tiên luồng trả bình thường trên cùng student_id.

## Vi phạm và bồi thường

```mermaid
flowchart TD
    Receipt[Physical return confirmation] --> Late{Trả sau dueAt?}
    Late -->|Có| Overdue[OVERDUE: ceil khoảng trễ chia24giờ nhân đơn giá]
    Late -->|Không| Condition{Tình trạng}
    Overdue --> Condition
    Condition -->|GOOD| Ready[AVAILABLE]
    Condition -->|DAMAGED| Damage[Repair fee do Admin xác nhận + MAINTENANCE]
    Condition -->|LOST| Loss[Replacement value nhân multiplier + LOST]
    Damage --> Debt[UNPAID hoặc RESOLVED nếu0]
    Loss --> Debt
    Overdue --> Debt
    Debt --> Paid[Admin settle: PAID + paidAt + audit]
```

Phí dùng BigDecimal, lưu rate/fee áp dụng tại thời điểm nhận trả; thay policy không thay lịch sử. Một phần24giờ trễ tính một ngày, kể cả phần nhỏ hơn1ms; đúng24giờ là1ngày. OVERDUE có thể cùng DAMAGED hoặc LOST, nhưng không tính cả hư hỏng và mất cho cùng tổn thất. UNIQUE borrow+type và trạng thái return terminal ngăn phí trùng. Không tích hợp thanh toán trực tuyến.
