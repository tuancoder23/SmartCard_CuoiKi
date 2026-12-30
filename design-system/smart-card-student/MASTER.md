# Smart Card Student — JavaFX

## Hướng thiết kế

Áp dụng skill `ui-ux-pro-max`, truy vấn `student equipment desktop portal`, mật độ 7, biến thiên 3. Kết quả phù hợp: App Shell, bộ lọc, bảng dữ liệu, phong cách Minimalism & Swiss Style. Điều chỉnh theo JavaFX 21 và màu thương hiệu của Admin: menu xanh đậm, nội dung sáng, nút xanh dương. Không tải font từ bên ngoài hoặc thêm thư viện giao diện.

## Quy ước

- Nền `#F5F7FB`, mặt nội dung trắng, chữ `#172B4D`, chữ phụ `#52647D`, viền `#DCE4EF`.
- Menu `#101F35`, tab chọn `#244D86`, nút chính `#2563EB`. Biểu tượng SVGPath đi cùng nhãn chữ.
- Font Segoe UI / Arial; tiêu đề 25px, nội dung 13px. Nút cao ít nhất 40px, điều hướng 44px; giữ focus bàn phím.
- Màu được khai báo bằng looked-up colors của JavaFX trong `student.css`. File CSS phải là UTF-8 không BOM.
- Đăng nhập và đổi PIN dùng khung nội dung vừa đủ chiều cao. Thanh thông báo chỉ chiếm chỗ khi có thông báo hoặc đang xử lý.
- Trang chủ dùng lưới thống kê ba cột. Bảng giữ sáu cột và chính sách co giãn hiện có; hàng ảo trống không vẽ lưới.
- Bộ lọc và thao tác dùng FlowPane để xuống hàng khi cần. Nội dung chính cuộn dọc khi cửa sổ nhỏ, giữ mức tối thiểu của ứng dụng là 1060 × 720.
- Không thêm animation hoặc cập nhật liên tục vào render, không thay danh sách dữ liệu khi kết quả polling không đổi.
- Không thêm lại các dòng hướng dẫn đã bỏ. Những thông báo lỗi, trạng thái thẻ và thông tin PIN cần thiết vẫn giữ nguyên.

## Phạm vi thay đổi

- `main.fxml`: bố cục, nhóm menu, form, hồ sơ, thống kê, bộ lọc và vùng cuộn.
- `student.css`: theme dùng chung cho màn hình và hộp thoại.
- `MainController.java`: trang trí menu, pseudo-class cho tab đang chọn, nhãn form, ẩn thanh thông báo trống và nạp theme vào Alert.
- `JavaFxViewTest.java`: thêm bước dựng CSS skin trên Scene trước khi tìm node trong ScrollPane. Giữ nguyên toàn bộ assertion và 67 test hiện có.

Không sửa API, service, PIN, challenge, mã hóa, Applet, reader, Backend hoặc Admin.

## Kiểm chứng ngày 30/12/2026

- `mvn -o -f student-desktop/pom.xml -Dmaven.repo.local=E:/SmartCard_CuoiKi/.tools/m2 verify`: BUILD SUCCESS, 67 test PASS, không lỗi hoặc bỏ qua.
- JAR mới: `student-desktop/target/student-desktop-0.4.0-SNAPSHOT.jar`.
- Preview native tải FXML/CSS thật trong tiến trình riêng: 10 ảnh cho đăng nhập, thông báo nhập liệu, Trang chủ, danh sách thiết bị, hồ sơ, đổi PIN và hai hộp thoại. Kiểm tra ở kích thước khoảng 1320 × 880 và 1060 × 720; không còn cảnh báo phân giải màu CSS.
- Preview xác nhận thanh thông báo trống bị loại khỏi layout và xuất hiện khi có thông báo. Chỉ dùng dữ liệu giả, không khởi tạo coordinator, không kết nối Backend hoặc thẻ. Đây không phải E2E nghiệp vụ trên JAVACOS.
- Log: `.tools/javafx-ui-verify.log`, `.tools/javafx-ui-preview.log`. Ảnh: `.tools/javafx-ui-preview/`.

Đóng cửa sổ JavaFX cũ rồi chạy `scripts/StartStudentApp.ps1` để dùng JAR mới. Không cần khởi động lại Backend, Agent hoặc JAVACOS. Bản app-image `.exe` riêng chưa được đóng gói lại.
