# Smart Card Admin — giao diện quản trị

Áp dụng cho `admin-web`, React và Ant Design. Không áp dụng cho JavaFX.

## Hướng thiết kế

Tham khảo skill `ui-ux-pro-max`: truy vấn `equipment management admin dashboard`, mật độ 8, độ biến thiên 3, chuyển động 1. Kết quả phù hợp là App Shell, bộ lọc, bảng dữ liệu và bảng chi tiết; phong cách Minimalism & Swiss Style. Chọn lọc hướng dẫn theo ứng dụng hiện có: giữ nền sáng và màu xanh thương hiệu, dùng xanh đậm cho điều hướng; không áp dụng nền tối toàn bộ hoặc font tải từ bên ngoài.

## Quy ước

- Nền `#F5F7FB`, mặt nội dung trắng, chữ chính `#172B4D`, chữ phụ `#52647D`.
- Điều hướng `#101F35`; nút chính `#2563EB`; trạng thái luôn có nhãn chữ.
- Font hệ thống Segoe UI / Arial, hỗ trợ tiếng Việt, không phụ thuộc mạng.
- Khoảng cách 8 / 16 / 24 / 32px; nút mặc định 40px; thao tác trong bảng ít nhất 30px.
- Tổng quan: 4 chỉ số chính, phân bố thiết bị, việc cần xử lý, bồi thường và các số liệu còn lại. Mỗi số liệu dùng dữ liệu Backend hiện có, không sinh số liệu giả trong sản phẩm.
- Menu chia nhóm Tổng quan / Quản lý / Mượn & trả / Hệ thống. Dưới 768px chuyển thành Drawer; bảng cuộn trong vùng nội dung.
- Giữ focus bàn phím, skip link, nhãn nút biểu tượng, hỗ trợ `prefers-reduced-motion`.
- Không thêm lại các hộp hướng dẫn đã bỏ. Giữ thông báo lỗi, xác nhận nghiệp vụ và trạng thái Agent.

## Phạm vi

Các thay đổi chỉ ở presentation của Admin. Giữ nguyên API, phân quyền, ghép đôi Agent và xác thực thẻ. Không thêm thư viện hoặc thay package lock.

## Kiểm chứng ngày 30/12/2026

- `npm run build`: PASS; còn cảnh báo kích thước chunk lớn của Vite.
- `npm test`: 42/42 PASS, 7 file test.
- Playwright chạy bản build: 29 kiểm tra PASS. Tổng quan ở 375 / 768 / 1024 / 1440px; 11 trang chức năng ở 375 / 1440px; form sinh viên kiểm tra bắt buộc nhập và đóng bằng Escape; đăng nhập ở 375px. Không phát hiện tràn ngang toàn trang hoặc lỗi JavaScript runtime.
- Trình duyệt dùng phản hồi API mô phỏng và hồ sơ giả. Đây là kiểm tra presentation, không phải E2E nghiệp vụ với Backend/MySQL/JAVACOS.
- Log: `.tools/admin-ui-build.log`, `.tools/admin-ui-tests.log`, `.tools/admin-ui-browser.log`. Ảnh: `.tools/admin-ui-preview/`.
- Admin dev đang chạy: tải lại trang bằng Ctrl+F5. Khi chạy bản preview, khởi động lại tiến trình preview để dùng build mới nếu cần. Không cần khởi động lại Backend, Agent hoặc simulator.
