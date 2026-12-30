# Các lệnh bật và tắt dự án Smart Card

Mở **PowerShell** trong VS Code hoặc Windows Terminal. Mỗi khối dưới đây có thể sao chép và chạy độc lập. Chỉ chạy phương án phù hợp, không sao chép toàn bộ file để chạy một lượt.

Trước khi dùng thẻ, mở JCIDE/JAVACOS với Applet đã cài và giữ simulator chạy. MySQL hiện tại phải đang hoạt động tại `127.0.0.1:8081`.

Sau cập nhật nghiệp vụ mượn/trả, làm theo [hướng dẫn áp dụng Backend V6 và mở lại JavaFX](docs/ADMIN_PHYSICAL_CONFIRMATION.md#khởi-động-lại-để-áp-dụng). Sinh viên chỉ ký khi gửi yêu cầu mượn/trả; Admin xác nhận bàn giao/nhận lại bằng kiểm tra thực tế.

## Lệnh 1: Khởi động Admin Web, Backend và Card Agent

Dùng hằng ngày khi Trusted Agent đã đăng ký và đã đồng ý lưu mật khẩu Issuer bằng DPAPI.

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1 -AutoStartAgent
```

Chờ thông báo Backend/Website sẵn sàng. Agent tự xác thực bằng credential đã lưu, không cần tạo mã ghép đôi mới.

Token Agent có hạn **10 phút**; Agent đang chạy sẽ tự xác thực lại khi hết hạn. Nếu log báo `ISSUER_PASSWORD_NOT_SAVED`, dùng lệnh 5 rồi lệnh 6 để nhập mật khẩu trong terminal. Dòng ngoại tuyến khi Agent đã thoát không phải do thời hạn token.

## Lệnh 2: Mở giao diện Admin Web trong trình duyệt

Chạy sau lệnh 1, rồi đăng nhập tài khoản Admin hiện tại.

```powershell
Start-Process 'http://127.0.0.1:3000'
```

Địa chỉ Website: **http://127.0.0.1:3000**. Backend: **http://127.0.0.1:8080**.

## Lệnh 3: Khởi động giao diện JavaFX

Mở **terminal PowerShell riêng** để chạy lệnh này. Giữ Backend và simulator hoạt động khi đăng nhập bằng thẻ hoặc thực hiện mượn/trả.

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartStudentApp.ps1
```

Thứ tự sử dụng hằng ngày: **simulator sẵn sàng → lệnh 1 → lệnh 2 → lệnh 3**.

## Lệnh 4: Tắt Admin Web, Backend và Agent do launcher khởi động

Đóng JavaFX trước, rồi chạy:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StopAdminSystem.ps1
```

Lệnh này chỉ dừng các tiến trình do launcher ghi nhận. Các tiến trình được mở bằng terminal riêng cần dừng tại chính terminal đó bằng **Ctrl+C**. MySQL và JCIDE/JAVACOS được giữ nguyên.

**Tắt JavaFX:** bấm nút **X** trên cửa sổ ứng dụng hoặc nhấn **Ctrl+C** trong terminal đang chạy JavaFX.

## Lệnh 5: Chỉ khởi động Admin Web và Backend

Dùng khi chưa đăng ký Trusted Agent, hoặc muốn chạy Agent tương tác ở terminal riêng. Đây là phương án thay cho lệnh 1.

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1
```

Lệnh này **chưa bật Card Agent**, nên Website có thể báo Agent ngoại tuyến. Sau đó dùng lệnh 6 hoặc cấu hình lần đầu bằng lệnh 7.

## Lệnh 6: Khởi động Trusted Agent trong terminal riêng

Dùng sau lệnh 5 khi credential còn hợp lệ nhưng chưa lưu mật khẩu Issuer, hoặc khi cần sinh viên nhập PIN tại terminal để đồng bộ hồ sơ. Giữ terminal này chạy.

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartCardAgent.ps1 -Trusted
```

Nếu được hỏi, nhập mật khẩu keystore = dovantuan123 trong prompt kín. Không cần nhập mã ghép đôi mới khi credential còn hợp lệ.

Chọn **một** cách chạy Agent: tự động bằng lệnh 1, hoặc tương tác bằng lệnh 6. Nếu đang có Agent chạy ẩn và muốn chuyển sang tương tác, dùng lệnh 4, rồi chạy lệnh 5 và lệnh 6. Tắt Agent tương tác bằng **Ctrl+C** tại terminal của nó.

## Lệnh 7: Đăng ký Trusted Agent lần đầu

Chỉ dùng khi chưa đăng ký, hoặc cần đăng ký lại sau khi thu hồi/hết hạn credential. Trước tiên chạy lệnh 5, mở Website bằng lệnh 2 và đăng nhập Admin. Sau đó chạy trong terminal riêng:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\RegisterTrustedAgent.ps1
```

Các bước trong terminal:

1. Nhập mật khẩu Issuer PKCS12 khi được hỏi.
2. Gõ `YES` nếu chủ động đồng ý lưu mật khẩu bằng DPAPI để dùng lệnh 1 ở những lần sau.
3. Nhập tên Agent.
4. Trên Website → Card Agent, tạo mã ghép đôi mới và bấm **Sao chép mã ghép đôi**.
5. Dán đủ **43 ký tự** vào terminal trong 2 phút. ID Agent 8 ký tự trong bảng không phải mã ghép đôi.
6. Chờ báo đăng ký thành công, rồi chạy lệnh 1 để bật Agent.

Nếu hiện `Credential exists ... Type REGISTER to continue`, script đang hỏi **đăng ký lại**, chưa khởi chạy Agent. Nếu chỉ muốn kết nối bằng credential hiện có, nhấn **Ctrl+C**, rồi dùng lệnh 1 hoặc lệnh 6. Chỉ xác nhận thay thế khi thực sự cần đăng ký lại; thu hồi đăng ký cũ trên Website trước khi thay.

## Lệnh 8: Build lại Admin Web, Backend và Agent

Dùng sau khi sửa code hoặc khi báo thiếu bản build. Trước khi build, dừng các thành phần đang chạy bằng lệnh 4; Agent tương tác dừng bằng Ctrl+C tại terminal riêng.

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1 -Build
```

Lệnh này build rồi mở Backend và Website. Nếu đã cấu hình Trusted Agent, tiếp tục dùng lệnh 1 để bật Agent.

## Lệnh 9: Build lại và mở JavaFX

Đóng cửa sổ JavaFX cũ trước khi chạy:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartStudentApp.ps1 -Build
```

## Lệnh 10: Xem log khi Agent tự động không online

```powershell
Set-Location E:\SmartCard_CuoiKi
Get-Content .\.tools\admin-system-agent-error.log -Tail 40
```

Nếu báo thiếu Trusted Agent API, dừng Backend cũ tại terminal/launcher đã tạo nó, rồi chạy lệnh 8. Nếu báo credential hết hạn/bị thu hồi, thực hiện đăng ký lại theo lệnh 7.

Chi tiết: [Hướng dẫn Trusted Agent](docs/TRUSTED_CARD_AGENT_USER_GUIDE.md). Mật khẩu, PIN và mã ghép đôi chỉ nhập tại prompt phù hợp; không ghi vào câu lệnh hoặc file này.
