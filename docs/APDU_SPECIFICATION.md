# Hợp đồng APDU v1

> Chính sách PIN Giai đoạn3: INIT_CARD vẫn nhận CardID18 + PIN6 nhưng PIN6 bắt buộc ASCII `123456`; PIN khác bị từ chối6A80. CHANGE_PIN không được về `123456`, kể cả sau đổi lần đầu. Binary INS/độ dài giữ nguyên. Xem PIN_POLICY_UPDATE.md; không cập nhật tự động thẻ cũ.

## Quy ước chung

Applet AID `F045515549500101`; package AID `F0455155495001`; class `vn.edu.smartcard.EquipmentCard`. SELECT theo ISO7816: `00 A4 04 00 08 F0 45 51 55 49 50 01 01 00`.

Lệnh riêng dùng CLA **80** trên basic channel; không hỗ trợ logical channel/chaining/secure-messaging CLA. P1=P2=00 trừ lệnh offset hoặc selector public key. Offset = P1×256+P2, giới hạn short dương. Các trường số trong payload big-endian; độ dài dùng u16 nhưng chỉ chấp nhận giá trị không âm vừa short. Payload đầu vào tối đa 240 byte. Dùng short APDU; không dựa vào extended APDU. Có xử lý nhận fragmented APDU bằng `setIncomingAndReceive`/`receiveBytes`.

Trong bảng, Lc bằng đúng độ dài Data; ký hiệu `0` nghĩa không có Data, dùng APDU case 2 với Le=00. Với lệnh trả dữ liệu, Host gửi Le=00 (256 byte); Le nhỏ hơn dữ liệu trả bị từ chối bằng 6700. Response Data không bao gồm SW. Lệnh thành công không có dữ liệu trả chỉ trả 9000.

Mỗi lỗi APDU xóa phiên PIN, khóa RAM, grant Admin và staging đang dở. Bản committed không bị xóa. Sau lỗi cần VERIFY_PIN lại; upload chưa hoàn tất cần BEGIN lại.

## Quyền

- **Public**: không cần PIN, nhưng một số metadata chỉ tồn tại sau INIT.
- **Admin**: mỗi lệnh có bằng chứng chữ ký ECDSA riêng theo giao thức phía dưới, grant chỉ dùng một lần.
- **Keys**: đã INIT trong phiên hiện tại, hoặc VERIFY_PIN thành công. Cho phép Admin ghi dữ liệu ở ISSUING; ở ACTIVE cần holder VERIFY_PIN để mở khóa dữ liệu trước.
- **User**: ACTIVE, PIN đã xác thực, `mustChangePin=false`. PIN tạm không cấp User.

## Danh sách lệnh

| INS / Tên | P1/P2 | Lc và Data | Le | Response Data | Điều kiện |
|---|---|---|---|---|---|
| 01 INIT_CARD | 00/00 | 24: CardID18 + PIN6 | 00 | rỗng | Admin, UNISSUED; tạo MK/CardSecret/Salt/identity riêng, vào ISSUING |
| 02 FINALIZE_ISSUANCE | 00/00 | 0 | 00 | rỗng | Admin + Keys, ISSUING, profile và photo đã commit; vào ACTIVE, xóa phiên |
| 03 LOCK_CARD | 00/00 | 0 | 00 | rỗng | Admin, ACTIVE; vào LOCKED, xóa phiên |
| 04 UNLOCK_CARD | 00/00 | 0 | 00 | rỗng | Admin, LOCKED và PIN chưa blocked; vào ACTIVE, không reset retry |
| 10 GET_CARD_STATUS | 00/00 | 0 | 00 | lifecycle1 + mustChange1 + tries1 + userAuth1 | Public |
| 11 GET_CARD_ID | 00/00 | 0 | 00 | CardID18 ASCII | Public, đã INIT |
| 20 VERIFY_PIN | 00/00 | 6: sáu số ASCII | 00 | mustChange1 | ACTIVE hoặc ISSUING; OwnerPIN chấp nhận rồi mới unwrap; normal verify cấp quyền giao dịch một lần |
| 21 CHANGE_PIN | 00/00 | 6: PIN mới | 00 | rỗng | ACTIVE + Keys + OwnerPIN validated, PIN mới khác cũ; thành công xóa phiên |
| 22 GET_PIN_TRIES | 00/00 | 0 | 00 | tries1 | Public; UNISSUED trả 0 |
| 23 LOGOUT | 00/00 | 0 | 00 | rỗng | Public; xóa phiên/grant/staging |
| 30 BEGIN_WRITE_PROFILE | 00/00 | 2: tổng số byte TLV | 00 | rỗng | Admin + Keys, ISSUING |
| 31 WRITE_PROFILE | offset | 1..192: chunk TLV | 00 | rỗng | Admin + Keys, đã BEGIN; offset tuần tự |
| 32 COMMIT_PROFILE | 00/00 | 0 | 00 | rỗng | Admin + Keys; đủ byte, mọi MAC và TLV hợp lệ |
| 33 READ_PROFILE | offset | 0 | 00 | 1..192 byte TLV | User; offset bội 192 và nhỏ hơn total |
| 34 UPDATE_PROFILE | 00/00 | 2: tổng số byte TLV mới | 00 | rỗng | Admin + Keys, ACTIVE; tương đương BEGIN vào slot dự phòng |
| 40 BEGIN_WRITE_PHOTO | 00/00 | 2: tổng số byte ảnh | 00 | rỗng | Admin + Keys, ISSUING/ACTIVE |
| 41 WRITE_PHOTO_CHUNK | offset | 1..192: chunk ảnh | 00 | rỗng | Admin + Keys; offset tuần tự |
| 42 COMMIT_PHOTO | 00/00 | 0 | 00 | rỗng | Admin + Keys; đủ byte và mọi MAC hợp lệ |
| 43 READ_PHOTO_CHUNK | offset | 0 | 00 | 1..192 byte ảnh | User; xác minh toàn bộ ảnh trước mỗi READ |
| 44 GET_PHOTO_INFO | 00/00 | 0 | 00 | photoTotal2 + chunkSize2 + photoVersion2 + profileTotal2 | User |
| 50 GET_PUBLIC_KEY | 00/00 hoặc 01/00 | 0 | 00 | P1=00: RSA exponent, P1=01: modulus256 | Public sau INIT; unsigned big-endian |
| 51 AUTHENTICATE_CARD | 00/00 | 32: challenge backend | 00 | chữ ký RSA256 | User; hủy quyền transaction đã cấp lúc đăng nhập |
| 52 AUTHORIZE_TRANSACTION | 00/00 | 65: txID16 + action1 + equipmentID16 + challenge32 | 00 | chữ ký RSA256 | User + VERIFY_PIN mới chưa dùng; action1=borrow,2=return; tiêu thụ quyền trước khi ký |
| 70 ADMIN_CHALLENGE | 00/00 | 35: targetINS1 + targetP1 + targetP2 + SHA256(targetData)32 | 00 | nonce32 | Public; thay nonce/grant cũ |
| 71 ADMIN_AUTHENTICATE | 00/00 | DER ECDSA signature, thường 70..72 byte | 00 | rỗng | nonce chưa dùng; kiểm tra bằng issuer key provision lúc INSTALL |

State trong GET_CARD_STATUS: 00 UNISSUED, 01 ISSUING, 02 ACTIVE, 03 LOCKED. GET_PIN_TRIES và CardID không phải bằng chứng xác thực. Không có lệnh xuất secret/private key hoặc reset PIN.

## Giao thức quản trị

1. Host tạo target Data và SHA-256 của **đúng byte payload**, không gồm CLA/INS/Lc/Le.
2. Gửi `80 70 00 00 23 [INS P1 P2 hash32] 00`.
3. Ký `455141444D494E01 || nonce32 || targetINS || targetP1 || targetP2 || hash32` bằng SHA256withECDSA/P-256. Dạng chữ ký ASN.1 DER.
4. Gửi `80 71 00 00 Lc [signature] 00`.
5. **APDU ngay kế tiếp** phải là target với đúng INS/P1/P2/Data. Grant tiêu thụ dù APDU tiếp theo đúng hay sai; không chèn GET_STATUS giữa AUTH và target.

Nonce bị tiêu thụ ngay khi thử ADMIN_AUTHENTICATE và xóa khi logout/deselect/reset/lỗi. Replay chữ ký cũ hoặc sửa payload bị từ chối. Lệnh ghi ảnh/hồ sơ yêu cầu ký riêng từng BEGIN/CHUNK/COMMIT; quyền Admin không tự mở khóa dữ liệu người dùng.

INSTALL app-specific data chỉ gồm issuer P-256 uncompressed public point65: `04 || X32 || Y32`. JCRE truyền toàn bộ `[aidLength, aid, controlLength, control, appDataLength, appData]` vào install. Không truyền private key. Bản cài không có issuer point bị từ chối; không có khóa Admin mặc định trong source.

## Dữ liệu ký của thẻ

SHA256withRSA PKCS#1 v1.5, RSA-2048:

- Đăng nhập: `45510101 || CardID18 || challenge32`.
- Giao dịch: `45510102 || CardID18 || txID16 || action1 || equipmentID16 || challenge32`.

txID/equipmentID là định danh binary 16 byte opaque, có thể dùng UUID network byte order. Host/Backend phải dùng cùng encoding. Backend sinh challenge ngẫu nhiên, gắn tài khoản/thẻ/ngữ cảnh, giới hạn TTL, đánh dấu một lần, kiểm tra thu hồi và trạng thái thẻ từ nguồn tin cậy. Chữ ký riêng lẻ không thực hiện các bước backend đó.

## Card ID và hồ sơ

CardID đúng 18 byte `SC-YYYYMMDD-NNNNNN`. Kiểm tra ngày lịch thực tế, kể cả năm nhuận, năm 1900..9999; sáu ký tự cuối là số ASCII. Không có bộ sinh ID trong thẻ.

Profile là TLV **theo thứ tự chính xác** 01..08, không thiếu/lặp/thêm tag: `tag1 || length2 || UTF8[length]`. Length tính byte, không tính số ký tự.

| Tag | Trường | Giới hạn byte | Kiểm tra |
|---|---|---:|---|
| 01 | studentCode | 20 | ASCII không khoảng trắng/control |
| 02 | fullName | 80 | UTF-8 hợp lệ |
| 03 | dateOfBirth | 10 | YYYY-MM-DD, ngày lịch hợp lệ |
| 04 | gender | 1 | ASCII 0/1/2; 0=không xác định,1=nam,2=nữ |
| 05 | className | 24 | UTF-8 |
| 06 | faculty | 48 | UTF-8 |
| 07 | email | 64 | ASCII không khoảng trắng/control; backend kiểm tra ngữ nghĩa email |
| 08 | phoneNumber | 16 | ASCII không khoảng trắng/control; backend chuẩn hóa số điện thoại |

Mọi trường bắt buộc và không rỗng. Từ chối UTF-8 overlong, surrogate, code point vượt U+10FFFF, byte continuation lỗi và ASCII control. Upload buffer tối đa 768 byte; tổng canonical tối đa theo các giới hạn là 287 byte. READ trả TLV, host ráp chunk rồi decode UTF-8. Applet không parse JSON và không render ảnh; ảnh là binary opaque tối đa 4.096 byte, host dùng `PhotoTool` resize/nén trước.

## Status Word

| SW | Nghĩa |
|---|---|
| 9000 | Thành công |
| 63C2 / 63C1 / 63C0 | Sai PIN, còn 2 / 1 / 0 lần; lần thứ ba trả 63C0, lần tiếp theo trả 6983 |
| 6982 | Thiếu PIN/quyền Admin, chữ ký hoặc MAC/wrapped-key integrity sai |
| 6983 | PIN blocked; không reset bằng Admin unlock |
| 6985 | Lifecycle không phù hợp, ảnh/hồ sơ chưa đủ, không có upload hoặc chưa có dữ liệu |
| 6700 | Lc/Le không phù hợp, payload quá 240 byte |
| 6A80 | PIN/CardID/TLV/UTF-8/offset/chunk/total không hợp lệ |
| 6A86 | P1/P2 không được hỗ trợ |
| 6D00 | INS không hỗ trợ |
| 6E00 | CLA không hỗ trợ |

Lỗi vendor/runtime như thiếu thuật toán hay bộ nhớ tại INSTALL không được chuyển thành thành công. Không che giấu lỗi runtime chưa dự kiến thành 9000.

## APDU mẫu

Các PIN dưới đây chỉ dành cho fixture. Ví dụ đúng phải thực hiện trong đúng state/quyền, không thể copy chữ ký Admin giữa các phiên.

| APDU | Trạng thái cần thiết / kết quả |
|---|---|
| `00A4040008F04551554950010100` | SELECT; 9000 |
| `8010000000` | Public GET_STATUS; thẻ mới trả `000000009000` |
| `8022000000` | GET_PIN_TRIES |
| `8011000000` | GET_CARD_ID sau INIT; 18 byte + 9000 |
| `802000000631323334353600` | PIN tạm fixture 123456; sau phát hành trả `019000` |
| `802100000636353433323100` | Sau VERIFY tạm: đổi sang fixture 654321; 9000, phiên bị xóa |
| `802000000636353433323100` | Đăng nhập lại PIN mới; `009000` |
| `8033000000` | Đọc chunk hồ sơ đầu khi User |
| `804300C000` | Đọc ảnh offset192 khi User, total>192 |
| `8044000000` | Metadata 8 byte |
| `8050000000` / `8050010000` | RSA exponent / modulus |
| `8023000000` | Logout; 9000 |
| `8010010000` | Sai P1: 6A86 |
| `817F000000` | Sai CLA: 6E00 |
| `807F000000` | INS lạ: 6D00 |
| `8020000005313233343500` | PIN dài5: 6A80 trong state cho phép VERIFY |
| `8043000100` | Offset không bội192: 6A80 khi User |
| `8003000000` | LOCK không có Admin proof: 6982 |

Để thử issuance có chữ ký hợp lệ, dùng `CardClient.admin` và `CardClient.writeBlob`; không dùng signature placeholder làm bằng chứng PASS. `CardFixture.issue` là ví dụ chạy được từ INIT đến FINALIZE.
