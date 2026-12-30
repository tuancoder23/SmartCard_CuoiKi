# Build và kiểm thử JCIDE/JAVACOS

## Công cụ trên máy

| Công cụ | Đường dẫn đã tìm thấy |
|---|---|
| JCIDE | `E:/TheThongMinh/JavaCardKit/SDK/Tools/JCIDE/JCIDE.exe` |
| SDK 3.0.4 | `E:/TheThongMinh/JavaCardKit/SDK/Tools/ChipPack/JAVACOS/lib/java_card_kit/3_0_4` |
| JDK 8 | `C:/Program Files/Eclipse Adoptium/jdk-8.0.492.9-hotspot` |
| Converter | `E:/Smart_Card/Smart_Card/java_card_devkit_tools` |

Dùng `scripts/BuildCap.ps1` để compile với API 3.0.4 và convert/verify CAP2.2 target3.0.4. Oracle mô tả target tại [hướng dẫn converter](https://docs.oracle.com/en/java/javacard/3.2/jctug/converting-exporting-java-class-files.html). Converter hiện có v26.0; kết quả Java Card3.0.4 độc lập với phiên bản tool.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/BuildCap.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/WriteTestReport.ps1
```

## Tạo issuer key thử nghiệm

Chỉ dùng keystore thử nghiệm; môi trường thực dùng keystore/HSM của dịch vụ phát hành. Không có khóa AES master hoặc issuer private key mặc định trong source.

```powershell
keytool -genkeypair -alias issuer -keyalg EC -groupname secp256r1 -dname "CN=Phase1 Test Issuer" -validity 365 -storetype PKCS12 -keystore issuer-test.p12
java -cp target/test-classes vn.edu.smartcard.host.CardTool point issuer-test.p12 issuer
```

`keytool` và CardTool hỏi password qua terminal; không đưa password vào command line. CardTool `point` chỉ in public point65, không in private key/PIN. Giữ cùng keystore để ký APDU sau INSTALL. `.gitignore` bỏ qua p12/key/pem.

## Cài CAP vào simulator qua JCIDE

1. Mở JCIDE, chọn chip pack JAVACOS và simulator tương thích Classic3.0.4 trở lên. Có thể dùng Standard3.0.5 nhưng phải ghi rõ version runtime khi báo cáo.
2. Kết nối Virtual Contact Reader, chạy/reset simulator thử nghiệm qua JCIDE để reader báo card present. Không reset thẻ/simulator chứa dữ liệu cần giữ.
3. Dùng Card Manager/GlobalPlatform của JCIDE tải `target/cap/vn/edu/smartcard/javacard/smartcard.cap`. Package AID `F0455155495001`, Applet/instance AID `F045515549500101`.
4. INSTALL app-specific parameters là **point65** vừa tạo, không phải toàn bộ params JCRE và không có private key. Công cụ GP bao gói AID/control/appDataLength; Applet parser nhận cấu trúc đó. Nếu bỏ point hoặc sai length, INSTALL bị từ chối.
5. Không chọn `default selected`/quyền đặc biệt nếu không cần. SELECT bằng AID rồi GET_CARD_STATUS; thẻ mới trả state0. Nếu thiếu primitive/RAM, giữ lỗi INSTALL để chẩn đoán, không sửa source để bỏ kiểm tra bảo mật.

Nếu dùng GlobalPlatformPro (thay vì GUI), trên **simulator thử nghiệm** đã có reader card present:

```powershell
# gp.jar là GlobalPlatformPro chính thức; xem đúng tên reader trước khi thao tác.
java -jar .tools/gp-25.10.20.jar --reader "JAVACOS Virtual Contact Reader 0" --list
# <PUBLIC_POINT_HEX> thay bằng point65 do CardTool point in ra.
java -jar .tools/gp-25.10.20.jar --reader "JAVACOS Virtual Contact Reader 0" --install target/cap/vn/edu/smartcard/javacard/smartcard.cap --params <PUBLIC_POINT_HEX>
```

Thay placeholder trước khi chạy. Không dùng credential mặc định của simulator trên thẻ sản xuất; dùng keyset do đơn vị phát hành cung cấp. SCP để cài CAP không cấp quyền Admin nghiệp vụ trong Applet.

## Kiểm tra PC/SC

### INSTALL thiếu issuer public key

Nếu lệnh INSTALL có `C9 00`, application-specific parameters đang rỗng. Applet này yêu cầu đúng 65 byte public point P-256 dạng uncompressed bắt đầu `04`; không bỏ điều kiện kiểm tra trong `EquipmentCard.install` và không dùng public key tùy ý vì Agent cần private key tương ứng.

Tạo issuer mới cho Applet chưa cài, hoặc đọc lại keystore hiện có (không thay private key):

```powershell
Set-Location E:\SmartCard_CuoiKi
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\InitializeIssuer.ps1
# Với keystore riêng đã có:
# powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\InitializeIssuer.ps1 -Keystore 'C:\duong-dan\issuer.p12' -Alias 'issuer'
```

Script hỏi kín mật khẩu tại terminal, tạo/đọc PKCS12, xuất public point và điền `parameter` vào các project JCIDE hiện có. Keystore mặc định `.tools/local-issuer/issuer.p12`, alias `issuer`; point công khai `.tools/local-issuer/public-point.txt`. Giữ cùng keystore cho Card Agent. Script không cài, reset hoặc phát hành thẻ.

Sau khi lưu/đóng project và chạy script, mở lại project đã cập nhật. Nếu cài thủ công qua cửa sổ GlobalPlatform, đọc `public-point.txt` và dán vào ô application/install data: chỉ chuỗi hex 65 byte, không thêm `C9`, byte độ dài `41` hay private key. GP tool bao gói thành `C9 41 ...`. Trước khi INSTALL kiểm tra package đã được Download thành công và Applet chưa tồn tại; không xóa package hoặc reset simulator đang giữ dữ liệu để thử lại.

Mã `6985` còn có thể xuất phát từ trạng thái GlobalPlatform. Sau khi sửa tham số, nếu vẫn lỗi, cần giữ toàn bộ log Select Card Manager/Auth/Download/Install để xác định tiếp; không tuyên bố đã cài thành công chỉ vì XML đã có public key.

```powershell
# Chỉ liệt kê reader:
java -cp target/test-classes vn.edu.smartcard.host.PcscRunner
# Chỉ SELECT và đọc trạng thái, không phát hành/ghi thẻ:
java -cp target/test-classes vn.edu.smartcard.host.PcscRunner 0
```

Sau khi INSTALL với issuer key trên **thẻ thử nghiệm dùng một lần, còn UNISSUED**, chạy smoke test cá nhân hóa thật:

```powershell
java -cp target/test-classes vn.edu.smartcard.host.CardTool smoke issuer-test.p12 issuer 0 SC-20261228-999999
```

Lệnh này sẽ phát hành dữ liệu giả, sinh PIN ngẫu nhiên, đổi PIN, đọc lại hồ sơ/ảnh và kiểm chữ ký, rồi logout. Chỉ chấp nhận UNISSUED, không có reset/reinitialize. PIN không được in/lưu nên thẻ smoke test không dùng tiếp như thẻ sinh viên; thay instance thử nghiệm mới khi cần chạy lại. Không chạy smoke lên thẻ cần bàn giao. Luồng này được kiểm thử tự động qua cùng transport jCardSim; chạy PC/SC cần card present và issuer key khớp lúc INSTALL.

## Kiểm thử thủ công

Dùng APDU mẫu trong `APDU_SPECIFICATION.md`, đồng thời đọc điều kiện quyền/state. Thử fixture chỉ trên instance mới dành riêng: INIT hợp lệ, ghi profile/ảnh, finalize, PIN tạm không đọc/ký, đổi PIN và reverify, sai ba lần, reset không phục hồi tries, lock/unlock, ký challenge, transaction phải VERIFY lại. Với lệnh Admin phải dùng chữ ký mới cho từng payload; không dùng hex giả.

Thử rút thẻ/mất nguồn trước và giữa commit cần phần cứng hoặc simulator có fault hook. Không thể chứng minh bằng cách gọi reset sau khi APDU đã trả 9000. Ghi lại ATR, version, thuật toán hỗ trợ, dung lượng RAM/persistent/commit, thời gian VERIFY_PIN/keygen và PASS/FAIL theo từng môi trường.

## Bằng chứng hiện có và blocker

Máy nhận `JAVACOS Virtual Contact Reader 0` và `JAVACOS Virtual Contactless Reader 1`. PC/SC connect hiện báo `CardNotPresentException` / `SCARD_W_REMOVED_CARD`. Đã thử bản sao `jcvm_Default.exe -reset -debug` trong `.tools/javacos-runtime`, reader vẫn báo card not present; đã dừng đúng tiến trình bản sao. Không reset dữ liệu simulator gốc, không nạp CAP vào thẻ hiện hữu.

Vì chưa thiết lập được kết nối reader–simulator bằng CLI, chưa có bằng chứng INSTALL/chạy CAP trên JAVACOS. Build/verify CAP và toàn bộ kiểm thử jCardSim vẫn thực hiện được. Cần kết nối simulator trong JCIDE hoặc gắn thẻ thật để hoàn tất phần xác nhận môi trường này.
