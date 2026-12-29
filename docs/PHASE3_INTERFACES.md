# Interface cho Giai đoạn 3

> Cập nhật triển khai: React Admin và Agent polling đã được bổ sung trong Giai đoạn3. Mọi hướng dẫn “PIN tạm” bên dưới được hiểu theo chính sách mới: mặc định `123456`, bắt buộc đổi trong Applet, không sinh PIN khởi tạo ngẫu nhiên. Hợp đồng tích hợp mới: [CARD_AGENT_API_SPECIFICATION](CARD_AGENT_API_SPECIFICATION.md); interface JavaFX được chuyển sang [PHASE4_INTERFACES](PHASE4_INTERFACES.md).

## React Admin

Dùng OpenAPI và Bearer token, không chứa issuer private key trong bundle browser. Các màn hình: Admin login, Student/profile/photo, issuance sessions và card status, equipment/categories, pending borrow/return, handover/inspection, violations/settlement, dashboard/audit/settings.

Hoàn tất issuance cần phối hợp Host phát hành tin cậy. Trình duyệt không tự giả proof hoặc đặt public key tùy ý. Status pending verification phải hiển thị rõ, khác ACTIVE. Remote lock/revoke hiển thị là Backend state, không khẳng định chip đã bị khóa.

## JavaFX User

Adapter PC/SC dùng CardClient Giai đoạn1. SELECT, đọc CardID/status, xử lý PIN tạm → CHANGE_PIN → VERIFY lại. Backend login dùng nonce và AUTHENTICATE_CARD. Mỗi request/handover/return proof phải VERIFY_PIN lại rồi ký apduData65 chính xác từ backend.

UI giữ token trong memory phù hợp, logout khi rút thẻ, che PIN và không log APDU chứa PIN. Show SW63Cx/6983/6982 đúng ý nghĩa. Profile có hai nguồn: encrypted card và database; hiển thị version/sync required rõ ràng, không giả cập nhật database sẽ cập nhật chip.

## Bàn giao và trả

User chuẩn bị proof BORROW_HANDOVER/RETURN_CONFIRMATION, Admin gửi challengeId vào physical commit. Không lấy chữ ký cũ của request ban đầu để nhận/trả thực tế. Khi proof hết TTL hoặc session bị revoke, tạo proof mới sau xác thực lại. Retry409 cần đọc lại trạng thái để tránh lặp thao tác vật lý.

Return ngoại lệ chỉ Admin sau xác minh danh tính, ghi nhận không có PIN proof. Vi phạm/nợ không chặn trả thiết bị. Hình ảnh gốc MySQL cần resize bằng PhotoTool trước khi ghi card4KiB.

## Những việc phải nghiệm thu tiếp

Chạy CAP trên JAVACOS và thẻ thật, budget bộ nhớ/transaction và thời gian KDF; secure messaging nếu yêu cầu chống nghe lén APDU; thiết lập TLS HTTP/JDBC, keystore/HSM và quy trình quản lý issuer. Kiểm thử CORS theo origin UI được cấp, không mở `*`. Chưa viết React/JavaFX trong đợt Giai đoạn2 này.
