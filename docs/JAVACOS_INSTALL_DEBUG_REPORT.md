# Điều tra INSTALL 6985 trên JAVACOS

## Kết quả cuối — INSTALL native đã thành công

Sau khi reader Contact báo `present=true`, đã thực thi trên **jcvm_Default thực tế qua PC/SC**, giữ nguyên package đã có:

| Kiểm tra | Kết quả native |
|---|---|
| ATR | `3BD01100C0FFB1209F1F07E8` |
| Card Manager | `A000000003000000` |
| SCP02 / key version | C-MAC, version255; xác thực thành công |
| Registry trước INSTALL | package có, instance chưa có |
| INSTALL [for install and make selectable] | **9000** |
| Registry sau INSTALL và lần inspect độc lập | instance `F045515549500101` tồn tại |
| SELECT | **9000** |
| GET_CARD_STATUS | **000000009000** — UNISSUED |

Log thực tế: `.tools/phase5-install-native-public.log`, `phase5-install-native-registry-after.log`, `phase5-install-native-select-after.log`; tổng hợp có timestamp/hash log trong `.tools/phase5-native-install-evidence.json`. Không reset, không DELETE, không LOAD lại package, không INIT/PIN. Source Applet không sửa. Không có dữ liệu hồ sơ sinh viên nào được ghi trong bước sửa INSTALL.

**Nguyên nhân xác định đối với lệnh C900:** thiếu application data65byte theo contract Applet. Luồng sửa truyền đúng issuer public point và bảo đảm xác thực/registry/INSTALL cùng một session SCP02/C-MAC. Nút Install mặc định Manager gửi C900 không phù hợp Applet này; sửa project parameter không chứng minh nút Manager đọc project. Đối với lần manual có key vẫn6985 trước đó, không có full wire/session trace nên chưa tách riêng được nguyên nhân; không khẳng định mọi6985 đều do thiếu key hoặc do mất secure channel. Lần cài hiện tại bằng flow đúng đã được kiểm chứng thành công.

Chế độ `InstallPublic` dùng đúng public point khớp chứng thư hiện có để INSTALL; private keystore không cần thiết cho GP INSTALL và chưa được mở trong bước này. **Issuer private-key challenge authentication, INIT/phát hành, Backend registration và JavaFX first-login vẫn NOT_RUN** ở lượt sửa lỗi này. Kiểm tra PKCS12/keypair sau bằng terminal tương tác, không nhập password vào command line. Applet vẫn cưỡng chế issuer authentication cho lệnh quản trị; không thêm bypass.

Các đoạn dưới lưu lại quá trình điều tra trước khi PC/SC nhận card; những trạng thái BLOCKED cũ chỉ mô tả thời điểm đó, được thay thế bởi bảng kết quả cuối ở trên.

## Snapshot điều tra trước khi reader có card

Ở snapshot trước, chưa xác định được nguyên nhân cuối cùng của lần manual có đủ public key vẫn6985. Đã xác minh mismatch C900, lỗi công cụ bỏ sót cache debug và thiếu metadata debug trong CAP release. Không quy6985 cho memory hoặc thuật toán chưa được kiểm chứng. Lần INSTALL thành công sau đó chứng minh không cần thay đổi Applet/mật mã để cài package hiện tại.

Log mới người dùng cung cấp: package GET STATUS trả9000, applet GET STATUS6A88, SELECT instance6A82. Vì vậy tình huống hiện tại khác snapshot đầu Giai đoạn5: package đã có theo log native, chưa có instance. Không download lại/xóa package để thử.

## Bằng chứng kiểm tra trực tiếp

- JCIDE18196, jcvm_Default9320 và tiến trình công cụ cùng Windows session22; không phải khác Windows session.
- SCardSvr Running, cả hai thiết bị JAVACOS reader có trạng thái PnP OK. Không cài lại driver hoặc restart service.
- Cả hai reader qua PC/SC vẫn `present=false`, kể cả sau khi người dùng xác nhận bật PCSC và Disconnect riêng APDU Tool. Kết nối socket Contact đã được nhả, simulator9320 vẫn chạy. Việc nhả APDU Tool không tự giải quyết presence trong lần kiểm tra này.
- `InstallJavacosApplet.ps1 -Mode Inspect` dừng ở `phase=READER code=CARD_NOT_PRESENT`, chưa đọc GP keys, chưa authenticate, chưa gửi INSTALL. Đây là blocker transport hiện tại, không phải bằng chứng nguyên nhân6985 trước đó.
- Hash bảy source ở `.tools/jcide/EquipmentCard/src/vn/edu/smartcard` đều khớp source chính.
- Cả hai `.jcproj` và hai snapshot `.jcideslndata/.../BuildAndDebugConfigItem/EquipmentCard.a603905470e2a5b8c13e96b579ef0dba` đang có `parameter` rỗng lúc khảo sát. Script cũ chỉ tìm file cấp ngoài, bỏ sót snapshot này. Đã tái hiện trong fixture và sửa scan, backup có timestamp, tùy chọn `-ProjectDirectory`/`-DryRun`; metadata khác được giữ nguyên.
- Không sửa project đang chạy trong RAM hoặc đóng project/debug session để tránh làm mất runtime đang khảo sát. DryRun đã liệt kê đúng4 config. Không chứng minh nút Install riêng trong GlobalPlatform Manager đọc bất kỳ project parameter nào.

## APDU và secure channel

APDU rỗng người dùng ghi nhận:

```text
80E60C002007F045515549500108F04551554950010108F045515549500101010002C90000
```

Lệnh này không đáp ứng EquipmentCard.install: application data phải65 byte. Điều kiện source ném6A80 nếu buffer vào không đúng, nhưng không đủ bằng chứng chứng minh runtime đã gọi method và quy toàn bộ6985 cho điều kiện đó.

Kế hoạch plaintext đã sinh từ public-point.txt hiện có, khớp chứng thư P-256:

```text
80E60C006107F045515549500108F04551554950010108F045515549500101010043C9410442345DCB34927F8F51C7F7A694BC8D43B46BF0754F2D2F8A0E539834B65A9C017B2B151F2DC069B1D738253282860D646B828688ADBFAD84B23986D349D49C4300
```

Đây là public key và **plan offline, không phải APDU đã gửi tới runtime**. LC97/0x61, total102byte, case3 khôngLe; Install Parameters Length67/0x43, C941 + point65byte, Token Length00. Cấu trúc mẫu có key của người dùng đúng các độ dài này; toàn bộ bytes thực tế từ GUI chưa được capture.

Installer dùng thư viện GP hiện có, mở SCP02 với C-MAC một lần, rồi registry/INSTALL cùng connection/session, không chuyển tab/reconnect giữa chừng. Explicit C9 tránh heuristic nhận nhầm raw EC bytes là TLV; test đối chiếu encoder GP xác nhận không double-wrap. Transport từ chối INSTALL chưa có bit secure messaging, từ chối DELETE/PUT_KEY/INIT/VERIFY/CHANGE_PIN và không cho Inspect gửi LOAD/INSTALL.

**INSTALL_WIRE đã capture sau khi reader có card:**

```text
84E60C006907F045515549500108F04551554950010108F045515549500101010043C9410442345DCB34927F8F51C7F7A694BC8D43B46BF0754F2D2F8A0E539834B65A9C017B2B151F2DC069B1D738253282860D646B828688ADBFAD84B23986D349D49C4300A66DEBFA110A17FB00
```

Wire dùng secure-messaging CLA84; Lc105/0x69 gồm payload97byte và C-MAC8byte, Le00. Đây là APDU thực tế trả9000, không phải mẫu tự dựng. Các key/password không được ghi vào log. Không bật JVM/library debug logging.

## install() và constructor

Ở lần cài thành công, JCRE đã hoàn tất khởi tạo/đăng ký Applet, registry và SELECT/status đã xác minh độc lập. Chưa capture biến local hoặc trace từng dòng bằng breakpoint. Với các lần lỗi cũ, entry/exception reason/dòng native vẫn UNKNOWN. Không kết luận method không được gọi chỉ vì breakpoint chưa dừng; không cần sửa constructor để đạt lần cài thành công này.

CAP release được build `-g:none`, không có Debug.cap. Đã bổ sung build riêng:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/BuildCap.ps1 -DebugMetadata
```

Artifact riêng `target/cap-debug/vn/edu/smartcard/javacard/smartcard.cap`, có Debug.cap; SHA256 `CAE1A90B0ED9ABFDD00B03F4AC791118F3FA0343ED9C7F26B7443CAEFE6021CA`. CAP release ở đầu điều tra có SHA256 `A8087DD465B7E02A31D9A9C26B0E94893C37561FBD29690039B02F3077E64919`; sau chạy lại build/verify release, archive hiện tại có hash mới ghi đầy đủ bên dưới. Source Applet không đổi. Không suy archive byte-identical chỉ vì source giống; không LOAD/CAP nào được nạp lại vào simulator trong vòng này.

SHA256 release đầy đủ sau build lại: `AD44C857C7B89AFD612D01D4C3C4C8F02048BB49D9A441480E1E2A92DF9ED36D`. Phiên runtime/package đang có chưa được đọc lại registry để đối chiếu provenance; hash artifact trên disk không chứng minh binary đang nạp trên card.

Không nạp đè debug CAP lên package đã có. Muốn debug bytecode native phải xác nhận đúng artifact/source mapping và môi trường được phép thay package trước. Các điểm cần dừng: entry install; offset/length/end/p trước và sau hai LV; điều kiện data[p]==65; new EquipmentCard/register; field initializers của CryptoManager, EncryptedStore, KeyPair, Signature và constructor AdminAuthentication/setW. Không catch exception rồi trả thành công.

Các primitive đã đọc trong source nhưng **chưa xác minh native**: OwnerPIN; secure RandomData; SHA256; HMAC-SHA256 và HMAC keys; AES256 transient keys/CBC/ECB; EC FP public key/setFieldFP/setG/setR/setW/ECDSA-SHA256; RSA2048 CRT key objects và RSA-SHA256 signer; transient arrays và persistent allocation. RSA key generation diễn ra lúc INIT, không phải chỉ tạo KeyPair object trong constructor. Chưa kết luận primitive nào thiếu.

EncryptedStore cấp phát hai slot ciphertext: profile2048byte và photo11264byte, tổng13312byte chưa kể object/key/crypto buffers. Đây là tính từ source (photo plaintext max4096 nhưng sealed records chiếm5632 mỗi slot), không phải số đo memory khả dụng; không dùng con số này để khẳng định thiếu bộ nhớ.

## Công cụ và kết quả

- `scripts/InstallJavacosApplet.ps1`: Plan mặc định offline; Inspect chỉ đọc với SCP02; Install yêu cầu terminal có console để nhập kín password PKCS12, kiểm tra alias/public point/keypair, từ chối instance có sẵn, optional LOAD khi bật LoadIfMissing, kiểm tra registry/SELECT/status/issuer. Không có password/key mặc định hoặc retry.
- GP keys đọc từ config SDK hiện có `[ControlCenter] authkey/cmackey/dekkey`, không hardcode và không dùng issuer ECDSA thay key GP. Chưa chạy auth native để xác minh keyset này khớp card hiện tại.
- Private keystore chưa được mở trong lần điều tra: Plan kiểm tra chứng thư public, Inspect dừng trước keys. Chưa ghi card hoặc Backend/Database development.
-18 kiểm tra contract/allowlist offline PASS và1 kiểm tra sync project/cache PASS. Không cộng vào tổng JUnit hoặc gọi là JAVACOS PASS.
- Regression Applet/Host75, Backend77, Agent20, Student56 =228 PASS,0FAIL/SKIP trong lần chạy sau sửa. Frontend32 và2 browser/full-system E2E ở lần PASS Giai đoạn5 trước đó, chưa chạy lại trong vòng điều tra INSTALL; source ứng dụng không bị sửa ở vòng này.

## Bước tiếp theo cần GUI

Người dùng đã xác nhận bật Enable PCSC Interface và Disconnect APDU Tool nhưng presence vẫn false. Cần xem ảnh **Tool → IDE Options → Run/Debug/Configuration** và vùng log **Debug Shell** hiện tại (che thông tin nhạy cảm, không mở tab Auth/key). Công cụ GUI node_repl/sky không được cấp trong phiên này nên chưa thể tự quan sát/điều khiển đúng option runtime; không dùng tọa độ cũ hoặc tự reset để thay thế.

Sau khi có present=true: chạy Inspect trước; nếu auth/registry PASS và instance vẫn vắng, người dùng chạy Install tại terminal tương tác và nhập kín password. Installer không đóng/mở lại channel giữa auth và INSTALL. Nếu6985 còn, lấy phase/SW/wire và debug entry/exception trên artifact có mapping. Chỉ sau SELECT9000/status000000009000/issuer PASS mới tiếp tục phát hành Website, sau đó JavaFX cùng card.

Nguồn cấu hình PCSC của hãng: [Virtual Card Reader User Guide](https://javacardos.com/javacardforum/viewtopic.php?t=3). Tài liệu này mô tả menu bật interface; không chứng minh trạng thái bridge của máy hiện tại.
