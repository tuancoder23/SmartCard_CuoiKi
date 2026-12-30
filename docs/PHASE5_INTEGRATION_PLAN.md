# Kế hoạch tích hợp Giai đoạn 5

Ngày bắt đầu: 2026-12-30. Feature freeze: giữ nguyên nghiệp vụ, APDU, AID và thiết kế mật mã Giai đoạn 1–4.

1. Chụp Git status, giữ nguyên mọi thay đổi Giai đoạn 4 chưa commit; chạy baseline từng module và ghi log `.tools/phase5-baseline-*`.
2. Chẩn đoán phát hành theo từng tầng: dịch vụ Backend → pairing Agent → heartbeat → danh sách reader → card present → SELECT/status → eligibility. Không bỏ điều kiện an toàn để bật nút.
3. Kiểm tra keystore hiện có bằng public metadata; không tạo issuer thay thế, không truyền password qua command line. Kiểm tra GP registry chỉ đọc khi có card.
4. Sửa từng lỗi đã tái hiện bằng test trước sửa; kiểm tra hồi quy liên quan, sau đó chạy toàn bộ regression và E2E trên schema `_test`.
5. Tách kết quả jCardSim khỏi JAVACOS/PCSC. Không reset, xóa, INIT hoặc ghi đè card đã phát hành. Chỉ nạp/ghi trên profile test riêng đã xác định.
6. Hoàn thiện hướng dẫn, báo cáo lỗi, evidence, các mục BLOCKED/NOT_RUN và checklist Giai đoạn 6.

## Môi trường ban đầu quan sát được

- MySQL80 đang chạy, port 8081; port 3306 có MySQL khác và không được dùng cho test.
- Backend 8080 và Website 3000 chưa chạy ở thời điểm kiểm tra. Không có tiến trình Card Agent đang hoạt động.
- GlobalPlatformPro phát hiện hai tên reader JAVACOS. Truy vấn registry reader Contact trả `Card not present`; không thể xác minh registry hoặc bản Applet đang cài từ kết quả này.
- Có `.tools/local-issuer/issuer.p12`, chứng thư public và raw point 130 ký tự hex. Chưa suy ra private key hoặc issuer đang provision trên card chỉ từ sự tồn tại của file.
- Người dùng xác nhận chưa có profile test riêng; giữ nguyên simulator hiện tại. Chưa cho phép xóa package/Applet hay ghi lại card đó.

## Giả thuyết chẩn đoán blocker phát hành

1. Không có Agent heartbeat còn hạn: dự đoán `/admin/card-agents` không có `connected=true`; kiểm tra process và API đã xác thực.
2. Agent có reader nhưng không có card: dự đoán `present=false`; PC/SC hiện trả `Card not present`.
3. Frontend thiếu giải thích trạng thái hoặc giữ lựa chọn cũ sau heartbeat: kiểm tra UI bằng response fixture và test component.
4. Applet/issuer/registry không phù hợp: chỉ kiểm tra sau khi card test hiện diện; `6985` riêng lẻ không phân biệt được các nguyên nhân.

Không đồng nhất INSTALL [for load] lỗi với INSTALL [for install] lỗi; SELECT thành công chỉ chứng minh instance AID hiện có, không chứng minh CAP mới đã được cài.
