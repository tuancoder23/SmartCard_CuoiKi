# Issuer Keystore

Workspace hiện có `.tools/local-issuer/issuer.p12`, alias mặc định script `issuer`, `issuer-public.cer`, `public-point.txt`. Sự tồn tại của file không chứng minh alias hoặc issuer trên chip khớp; phải kiểm tra bằng prompt kín và thao tác hợp lệ trên card test.

Trong PowerShell tại `E:\SmartCard_CuoiKi`:

```powershell
keytool -list -keystore .tools/local-issuer/issuer.p12 -storetype PKCS12
```

Nhập mật khẩu tại prompt. Ghi nhận alias của PrivateKeyEntry; không gửi mật khẩu, không bật transcript. Script dưới đây hỏi mật khẩu kín, dùng lại keystore hiện có và xuất raw public point từ chứng thư:

```powershell
$issuerAlias = Read-Host 'Nhap alias vua kiem tra'
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/InitializeIssuer.ps1 -Keystore .tools/local-issuer/issuer.p12 -Alias $issuerAlias
```

Nếu chưa có keystore, cùng script tạo key P-256 development/test khi đường dẫn chưa tồn tại; mật khẩu mới tối thiểu 12 ký tự, xác nhận kín. Không chạy với đường dẫn khác chỉ để vượt lỗi issuer mismatch của card cũ. `.p12` bị Git ignore. Không export private key; không đưa password vào command line/log.

INSTALL cần raw point `04 || X[32] || Y[32]`, 65 byte/130 hex; không phải X.509 SPKI. Đã kiểm tra public point hiện có khớp chứng thư public và có 65 byte. Chưa mở private key trong Giai đoạn 5, chưa kiểm tra pair bằng chữ ký native trên chip.

GP SCP02/SCP03 key là key của Card Manager để nạp CAP, khác issuer ECDSA dùng trong APDU quản trị EquipmentCard. Không thay thế hai loại key cho nhau; không cung cấp giá trị GP mặc định nếu chưa biết cấu hình runtime.
