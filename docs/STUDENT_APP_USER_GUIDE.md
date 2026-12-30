# Hướng dẫn sinh viên

## Kích hoạt lần đầu

1. Cắm đầu đọc và thẻ đã được Admin phát hành. Mở Student App, bấm **Tải lại**, chọn đúng tên reader, bấm **Kết nối thẻ**.
2. Kiểm tra Card ID. Nhập PIN mặc định `123456`, bấm **Đăng nhập**.
3. Ứng dụng bắt buộc mở **Đổi PIN lần đầu**. Nhập hai lần PIN mới đúng 6 chữ số `0`–`9`, khác `123456`. Số 0 đầu được giữ nguyên.
4. Sau thông báo đổi PIN thành công, tự nhập lại PIN mới ở màn hình đăng nhập. Ứng dụng không dùng lại PIN vừa đổi để đăng nhập hộ.
5. Backend xác minh chữ ký thật từ thẻ rồi mới kích hoạt thẻ và mở trang chủ. Hồ sơ và ảnh được đọc từ chip.

PIN sai tối đa 3 lần liên tiếp sẽ khóa PIN trên thẻ. Không có reset hoặc mở khóa PIN trong ứng dụng. Quên hoặc khóa PIN: liên hệ Admin để cấp lại thẻ. Không thử liên tiếp PIN cũ/mới khi vừa bị ngắt kết nối trong lúc đổi PIN.

## Các màn hình

| Mục | Cách sử dụng |
|---|---|
| Trang chủ | Xem số thiết bị đang mượn, yêu cầu chờ, quá hạn, vi phạm, bồi thường và điều kiện mượn thực tế |
| Thông tin cá nhân | Xem dữ liệu/ảnh trên chip; cảnh báo nếu hồ sơ Backend cần đồng bộ |
| Danh sách thiết bị | Tìm theo mã/tên, lọc danh mục/trạng thái, chuyển trang, chọn dòng rồi xem chi tiết hoặc yêu cầu mượn |
| Yêu cầu của tôi | Theo dõi duyệt, từ chối, hết hạn; hủy yêu cầu còn phù hợp; xác nhận nhận thiết bị sau khi được duyệt |
| Thiết bị đang mượn | Xem ngày nhận/hạn trả; chọn thiết bị để gửi yêu cầu trả |
| Trả thiết bị | Xác thực trả thực tế cho yêu cầu đang chờ; vẫn cần Admin kiểm tra và tiếp nhận |
| Lịch sử | Xem kết quả nhận/trả đã được Backend ghi nhận, thời gian và tình trạng |
| Vi phạm và bồi thường | Xem quá hạn, hỏng/mất, phí và trạng thái thanh toán do Backend quyết định |
| Đổi PIN | Nhập PIN hiện tại và hai lần PIN mới; thành công phải đăng nhập lại |
| Đăng xuất | Khóa giao diện ngay, xóa dữ liệu và kết nối thẻ, gửi thu hồi phiên Backend |

## Mượn thiết bị

Chọn thiết bị khả dụng → **Gửi yêu cầu mượn** → nhập lý do, ngày dự kiến nhận và ngày trả → gửi biểu mẫu → xem lại nội dung challenge → tự nhập PIN hiện tại → **Xác thực**. Chờ trạng thái **Chờ duyệt**. Nếu Backend từ chối do quá hạn, giới hạn mượn, bồi thường hoặc thiết bị không còn khả dụng, tải lại và xử lý điều kiện tương ứng.

Khi đã duyệt, vào **Yêu cầu của tôi**, chọn yêu cầu → **Xác nhận nhận thiết bị** → nhập PIN một lần nữa. Sau bước này chỉ mới có proof; mang thiết bị tới điểm bàn giao và chờ Admin xác nhận thực tế. Chỉ khi Backend tạo phiếu mượn, thiết bị mới xuất hiện trong **Thiết bị đang mượn**. Nếu proof hết hạn, tải lại và tạo challenge mới.

## Trả thiết bị

Tại **Thiết bị đang mượn**, chọn dòng → **Gửi yêu cầu trả**, nhập lại PIN để ký yêu cầu. Thiết bị vẫn được tính đang mượn. Tại **Trả thiết bị**, chọn yêu cầu → **Xác nhận trả thực tế**, nhập PIN mới cho challenge mới. Admin kiểm tra tình trạng, ghi phí chính thức nếu có và xác nhận tiếp nhận. Sau đó xem **Lịch sử** và **Vi phạm và bồi thường**. Sinh viên không tự đặt tình trạng nhận, phí hoặc trạng thái đã thanh toán.

## Khi có lỗi

Không có reader: kiểm tra USB/driver/dịch vụ Windows Smart Card rồi tải lại. Reader bận: đóng Agent/CardTool đang giữ thẻ. Sai Applet/chưa phát hành/thẻ khóa hoặc hết hạn: liên hệ Admin, không tự khởi tạo lại thẻ.

Rút thẻ sẽ xóa thông tin và khóa UI. Cắm lại cùng thẻ vẫn phải kết nối và nhập PIN. Mất mạng khi logout: khóa cục bộ vẫn xảy ra; thông báo sẽ nói rõ nếu chưa xác nhận được thu hồi phiên từ xa. Không coi việc đóng cửa sổ là bằng chứng đã thu hồi token trên máy chủ.

Giao dịch đã gửi nhưng mất phản hồi: không gửi lại ngay. Kết nối/đăng nhập lại, tra cứu **Yêu cầu**, **Thiết bị đang mượn**, **Trả thiết bị** hoặc **Lịch sử**. Không kết luận giao dịch thất bại chỉ vì ứng dụng báo mất kết nối.

## Ảnh giao diện thực tế

![Trang chủ JavaFX](screenshots/phase4-dashboard.png)

![Hồ sơ đọc từ chip](screenshots/phase4-profile.png)

![Bắt buộc đổi PIN lần đầu](screenshots/phase4-first-change.png)
## Bản sửa refresh nền chống nhấp nháy

Sau khi cập nhật, đóng JavaFX cũ và chạy lại `scripts/StartStudentApp.ps1`. Bảng và ảnh đang hiển thị được giữ khi Backend đang trả dữ liệu mới; chỉ dòng thay đổi mới được cập nhật. Auto-refresh không liên tục làm mờ nút hoặc nhảy thanh trạng thái. Theo dõi rút thẻ và thời hạn phiên vẫn tự động khóa khi cần.
