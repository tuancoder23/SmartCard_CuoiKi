# Build và cài Applet trên JAVACOS

**Máy hiện tại đã cài thành công:** INSTALL9000, registry có instance, SELECT9000, GET_CARD_STATUS000000009000. Xem [evidence native](JAVACOS_INSTALL_DEBUG_REPORT.md). Không bấm Install/Run/Reset lại trên instance này. Thẻ mới ở UNISSUED, chưa có hồ sơ/PIN phát hành; tiếp theo phát hành qua Admin/Card Agent với issuer hiện có.

## Cập nhật công cụ INSTALL cùng phiên SCP02

Tình huống mới: package đã có theo log người dùng, chưa có instance. Xem [điều tra INSTALL](JAVACOS_INSTALL_DEBUG_REPORT.md). Không tải lại/xóa package đang có chỉ vì INSTALL thất bại.

```powershell
Set-Location E:\SmartCard_CuoiKi
# Offline, không mở card hay private key:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/InstallJavacosApplet.ps1 -Mode Plan
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/TestJavacosInstaller.ps1
# Chỉ sau khi CheckCardReader báo present=true:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/InstallJavacosApplet.ps1 -Mode Inspect
# Chỉ trên card mới khác, khi Inspect/auth/registry thành công và instance chưa tồn tại:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/InstallJavacosApplet.ps1 -Mode Install
```

Install hỏi password keystore kín tại terminal; không pipe password, không thêm password vào arguments hoặc log. Alias issuer và đường file mặc định trỏ keystore hiện có. GP keys dùng config SDK hiện có, không phải issuer key; không có fallback key mặc định. Mặc định không LOAD nếu package vắng; chỉ dùng `-LoadIfMissing` khi đã xác nhận đúng card test được phép nạp. Không DELETE/reset/INIT/ghi đè instance.

`-Mode Inspect` đã xác minh native SCP02/C-MAC và registry. `-Mode InstallPublic` đã cài instance hiện tại bằng public point khớp chứng thư, sau đó SELECT/status xác minh độc lập. Chế độ này chưa mở private keystore hoặc chạy issuer-private-key authentication; mode Install đầy đủ vẫn yêu cầu prompt PKCS12 kín và từ chối cài đè instance. Không gọi Install/InstallPublic lần nữa trên instance hiện tại.

Những lần CARD_NOT_PRESENT trước đó là blocker lịch sử; không phải trạng thái cuối. Plan/18 check offline được báo riêng, không thay cho native PASS. Binary APDU thủ công trong tab khác không tự giữ/chứng minh SCP02; công cụ mới giữ auth→registry→INSTALL trong cùng session và từ chối INSTALL chưa được secure messaging.

Đối với config project, `SetJcideIssuer.ps1 -DryRun` hiện tìm cả `.jcproj` và `.jcideslndata/.../BuildAndDebugConfigItem`. Không đóng project/debug session đang giữ package chỉ để sửa file. Sau khi đã lưu bằng chứng và kết thúc runtime được phép, lưu/đóng project trước cập nhật cache rồi mở lại; không suy rằng nút Install GlobalPlatform Manager đọc cấu hình project.

Các phần bên dưới mô tả baseline và quy trình chuẩn; thông tin trạng thái mới nhất ở báo cáo điều tra phía trên.

## Chuẩn bị an toàn

Người dùng yêu cầu giữ nguyên simulator hiện tại. Chưa có profile card test riêng: bước DELETE/INSTALL/INIT và E2E native đang BLOCKED. Không chạy nút Run có thể reset profile đang giữ dữ liệu. Tạo bản project nguồn riêng không đồng nghĩa đã tạo runtime card riêng.

Đã chuẩn bị project `E:\SmartCard_CuoiKi\.tools\jcide\EquipmentCard-Phase5\EquipmentCard.jcproj` với đủ bảy source và public install parameter. Mở bằng File → Open trong JCIDE. Source chuẩn vẫn tại `smartcard-applet/src/main/java/vn/edu/smartcard`; không sửa bản copy.

Để tái tạo project và CAP, PowerShell tại workspace:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/PrepareJcideProject.ps1 -OutputDirectory .tools/jcide/EquipmentCard-Phase5
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/BuildCap.ps1
Get-FileHash target/cap/vn/edu/smartcard/javacard/smartcard.cap -Algorithm SHA256
```

CAP đã verify: `A8087DD465B7E02A31D9A9C26B0E94893C37561FBD29690039B02F3077E64919`. Xem `target/cap-build.log`. GUI compiler/config có thể khác; dùng CAP từ script làm artifact chuẩn.

## Kiểm tra trước khi nạp

1. Trong JCIDE xác định profile/card runtime mới dành riêng kiểm thử, vị trí lưu dữ liệu của profile và xác nhận không dùng dữ liệu card cũ. Không chỉ đổi tên project rồi giả định cách ly. Nếu bản JCIDE không cho chọn profile/storage riêng, dừng bước nạp và cung cấp ảnh cửa sổ cấu hình để xác định đúng chức năng.
2. Khởi chạy profile test bằng JCIDE; để JCIDE cấp debug port động. Binary hiện có: `E:\TheThongMinh\JavaCardKit\SDK\Tools\ChipPack\JAVACOS\simulators\jcvm_Default.exe`. Không gọi thủ công với `-reset` trên profile chưa xác định.
3. Đóng Debug Shell/APDU và JavaFX trước kiểm tra; đợi Agent hết job.
4. Chạy liệt kê reader (chưa SELECT):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/CheckCardReader.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/CheckCardReader.ps1 -Registry
```

`present=true` cần có trước registry. Registry phải ghi nhận Card Manager, package và instance AID. Nếu cần GP authentication, dùng cấu hình được cấp cho profile test; không tự đoán key hoặc làm nhiều lần thử. Không bật `--debug` khi có secret.

## Phân tích hai lỗi 6985

`80 E6 02 00` là INSTALL [for load]. Chưa có registry từ card hiện diện nên chưa chứng minh package trùng, quyền thiếu, GP authentication, runtime/CAP compatibility hay memory là nguyên nhân. Giữ trạng thái BLOCKED; không xóa để thử.

INSTALL [for install] trong log chứa `C9 00`, còn `EquipmentCard.install()` kiểm tra application data phải dài 65 byte và constructor dùng issuer P-256 public point. Đây là mismatch chắc chắn; sửa input cần `C9 41 04...`, nhưng chưa đủ bằng chứng quy toàn bộ SW6985 về một nguyên nhân. Không bỏ kiểm tra Applet hoặc chấp nhận parameter rỗng.

Nếu SELECT thành công sau INSTALL thất bại, có instance AID đang phản hồi; chưa chứng minh bản CAP mới. Đối chiếu registry, artifact hash và hành vi status/issuer hợp lệ.

## INSTALL trên card test đã xác nhận

Chỉ dùng một công cụ quản lý tại một thời điểm. GlobalPlatformPro hiện có tại `.tools/gp-25.10.20.jar`; cờ `--params` nhận raw application bytes và tự đóng gói C9. Đọc public point, kiểm tra trước khi truyền:

```powershell
$issuerPoint = (Get-Content .tools/local-issuer/public-point.txt -Raw).Trim()
if ($issuerPoint -notmatch '^04[0-9A-Fa-f]{128}$') { throw 'Sai raw P-256 point' }
```

Sau khi registry xác nhận chưa có package/instance và GP authentication của profile đã sẵn sàng, lệnh cài là:

```powershell
java -jar .tools/gp-25.10.20.jar -r 'JAVACOS Virtual Contact Reader 0' --install target/cap/vn/edu/smartcard/javacard/smartcard.cap --params $issuerPoint
```

Lệnh này **chưa được thực thi** trong Giai đoạn 5 vì chưa có card test. Không chạy lại trên card đã phát hành, không thêm `--force`, `--uninstall` hay GP key đoán. Nếu package đã tồn tại, xác định bản cũ/dữ liệu và quyền xử lý trước; không tự xóa.

Trong JCIDE, nút Install ở tab GlobalPlatform/Manager đã ghi nhận gửi parameter rỗng. Nếu giao diện không có ô application data, không bấm lại nút đó; dùng project có APPLET `parameter` và xác minh contract của đúng bản JCIDE, hoặc công cụ CLI trên. Không dán C9/41 vào ô chỉ nhận raw bytes.

Kiểm tra sau cài:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/CheckCardReader.ps1 -Inspect
```

SELECT AID `F045515549500101` phải SW9000; GET_CARD_STATUS bốn byte, card mới `00000000`. CLI này SELECT lại nên không chạy giữa luồng cần giữ PIN/staging. Nếu ACTIVE/ISSUING thì không INIT lại.

Kiểm tra issuer bằng luồng phát hành hợp lệ trên card test sẽ xác nhận chữ ký quản trị; SELECT/status riêng lẻ không xác minh issuer. RSA2048, ECDSA P-256, AES/HMAC và dung lượng vẫn cần xác minh trên runtime; CAP verifier PASS không thay thế kiểm thử này.

```mermaid
flowchart TD
  Source[Source Applet] --> Build[JDK8 / converter target3.0.4 / verify]
  Build --> Hash[CAP hash]
  Hash --> Profile[Card test riêng đã xác định]
  Profile --> Registry[GP registry / Card Manager]
  Registry --> Auth[GP authentication theo runtime]
  Auth --> Load[INSTALL for load / LOAD nếu chưa có package]
  Load --> Install[INSTALL for install / C9 chứa raw issuer65byte]
  Install --> Check[SELECT / status / issuer verification]
```

```mermaid
flowchart LR
  Store[PKCS12 hiện có] --> Cert[Chứng thư P-256]
  Cert --> Point[Raw point04 X Y]
  Point --> Install[Applet INSTALL]
  Store --> Private[Private key trong Agent RAM]
  Private --> Sign[Issuer ký APDU quản trị]
  Install --> Verify[Applet kiểm tra issuer signature]
  Sign --> Verify
```
