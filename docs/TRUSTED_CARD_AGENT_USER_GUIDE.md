# Sử dụng Trusted Card Agent

## Cấu hình lần đầu

Giữ nguyên JAVACOS và Applet đã cài. MySQL giữ `127.0.0.1:8081`. `.env` chỉ dùng cấu hình database hiện tại, không thêm mật khẩu Issuer, PIN, pairing code hoặc device secret.

Đóng Backend cũ bằng Ctrl+C trong terminal của chính nó, hoặc dùng StopAdminSystem nếu chính launcher đã tạo nó. Không dừng toàn bộ Java/MySQL/JCIDE. Cần chạy JAR Backend mới để Flyway áp dụng V4/V5. Launcher tái sử dụng tiến trình còn chạy, không tự restart để nâng phiên bản.

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1 -Build
```

Mở http://127.0.0.1:3000, đăng nhập tài khoản Admin hiện tại. Tại terminal PowerShell tương tác thứ hai:

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\RegisterTrustedAgent.ps1
```

1. Nhập mật khẩu keystore trong prompt kín. Không đưa vào câu lệnh.
2. Nếu muốn AutoStart chạy ẩn không hỏi lại mật khẩu Issuer, chủ động gõ `YES` ở câu hỏi ghi nhớ. Nếu không đồng ý, mật khẩu không được lưu và cần chạy Agent tương tác.
3. Đặt tên thiết bị từ 1–100 ký tự.
4. Trên Website → Card Agent, tạo mã mới và bấm **Sao chép mã ghép đôi**. Dán đủ 43 ký tự vào terminal trong 2 phút. ID 8 ký tự trong bảng không phải mã.
5. Chờ báo Registered. Không cần gửi mã hoặc mật khẩu cho người khác.

Keystore mặc định `.tools/local-issuer/issuer.p12`, alias `issuer`; có thể truyền `-IssuerKeystore`/`-IssuerAlias` khác là đường dẫn/alias công khai. Không sinh khóa Issuer mới.

## Các lần sau

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartAdminSystem.ps1 -AutoStartAgent
```

Launcher kiểm tra MySQL, đợi Backend/Website qua HTTP, rồi chạy Agent đã đăng ký. Credential phải thuộc cùng tài khoản Windows. Không mở JavaFX, reset simulator, INSTALL hoặc tự phát hành. Tiến trình cùng dự án đang chạy được tái sử dụng; xung đột cổng với ứng dụng khác bị từ chối.

Access token của Trusted Agent có hạn **10 phút**, sau đó Agent đang chạy tự xác thực lại. Heartbeat vẫn gửi mỗi 2 giây; mất heartbeat quá 15 giây sẽ báo ngoại tuyến. Nếu log báo `ISSUER_PASSWORD_NOT_SAVED`, Agent chạy ẩn chưa khởi động được: dùng `StartCardAgent.ps1 -Trusted` trong terminal để nhập mật khẩu. Thời hạn token không khắc phục việc tiến trình đã thoát.

Backend launcher dùng JAR trong `backend/target/launcher/`, được build bằng profile Maven `launcher`, để tránh ghi đè JAR cũ còn đang mở. Nếu log báo thiếu Trusted Agent API, cần dừng Backend cũ bằng terminal/launcher đã tạo nó rồi chạy lại lệnh cấu hình đầu tiên; không dừng toàn bộ Java.

Website phân biệt thiết bị đã đăng ký/thu hồi/hết hạn, Agent online, reader, có thẻ và trạng thái Applet. Trong wizard, kiểm tra Applet trước phát hành; chỉ thẻ UNISSUED được kiểm tra trong 60 giây mới sẵn sàng. Với nhiều Agent/reader, chọn rõ thiết bị; không tự tạo job hoặc phiên phát hành.

## Dừng và tác vụ cần nhập PIN

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StopAdminSystem.ps1
```

Chỉ dừng các PID/start time/command line đúng dự án do launcher ghi nhận. Các tiến trình được tái sử dụng nhưng chưa thuộc launcher không bị nhận quyền sở hữu hoặc dừng.

Agent ẩn không hỏi được PIN sinh viên; SYNC_PROFILE sẽ bị từ chối an toàn. Để thao tác cần PIN, dừng hệ thống bằng lệnh trên, khởi động lại Backend/Website **không có** `-AutoStartAgent`, rồi chạy Agent tương tác:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\StartCardAgent.ps1 -Trusted
```

Giữ terminal để sinh viên tự nhập PIN. Không chạy Agent ẩn và tương tác đồng thời trên cùng profile.

## Lỗi thường gặp

| Code / tình huống | Xử lý |
|---|---|
| PAIRING_CODE_INVALID / EXPIRED / ALREADY_USED | Lấy mã mới trong khi Admin đang đăng nhập |
| ADMIN_SESSION_EXPIRED | Đăng nhập lại rồi lấy mã mới |
| AGENT_TOKEN_EXPIRED | Agent tự xác thực lại; không replay ghi thẻ |
| AGENT_REVOKED / DEVICE_CREDENTIAL_EXPIRED | Thu hồi bản cũ nếu cần, chạy đăng ký lại với mã mới |
| CREDENTIAL_MISSING / INVALID | Kiểm tra đúng tài khoản Windows; đăng ký lại, không sửa blob |
| AGENT_ALREADY_RUNNING | Giữ một Agent cho cùng profile; dừng bản cũ đúng cách |
| BACKEND_CONFIGURATION_MISMATCH | Credential thuộc Backend khác; dùng đúng URL hoặc đăng ký lại |
| Không có reader/thẻ | Kiểm tra PC/SC; Agent online không đồng nghĩa có thẻ |
| Ghi thẻ mất kết nối | Kiểm tra receipt/trạng thái chip và dùng đối soát trên Website |

Nếu mất kết nối/nguồn ngay sau Backend đăng ký nhưng trước khi máy lưu DPAPI thành công, không tự thử lại mã cũ: thu hồi Agent chưa sử dụng trên Website rồi đăng ký mới.

Log an toàn nằm ở `.tools/admin-system-*-error.log` và `.tools/admin-system-*.log`. Không bật HTTP body/header trace chứa token. Nút **Thu hồi** trên Website ngăn xác thực và job mới; không hoàn tác thao tác chip đã diễn ra.
