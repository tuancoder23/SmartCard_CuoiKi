# Kiến trúc Smart Card Core

## Hiện trạng và lựa chọn

Trước triển khai, `E:\SmartCard_CuoiKi` chỉ có `.agents`, `.codex`, `AGENTS.md`, `RTK.md`; không có source, README, build/test hay APDU contract. Không thay đổi cấu hình RTK hoặc skill đã cài.

Đã tìm thấy SDK thật tại `E:/TheThongMinh/JavaCardKit/SDK/Tools/ChipPack/JAVACOS/lib/java_card_kit/3_0_4`, JCIDE tại `E:/TheThongMinh/JavaCardKit/SDK/Tools/JCIDE/JCIDE.exe`. Host sử dụng JDK 21; Applet được biên dịch riêng bằng JDK 8 với SDK 3.0.4. Maven/jCardSim không phải CAP builder.

## Phân trách nhiệm

```mermaid
flowchart LR
    Test[JUnit hoặc ứng dụng Host] --> Client[CardClient: hợp đồng APDU]
    Client --> Sim[jCardSim adapter]
    Client --> PCSC[javax.smartcardio adapter]
    Sim --> App[EquipmentCard]
    PCSC --> Card[Java Card / JAVACOS]
    Card --> App
    App --> Admin[AdminAuthentication: P-256]
    App --> Pins[Hai OwnerPIN và active selector]
    App --> Crypto[CryptoManager: key hierarchy]
    Crypto --> KDF[PBKDF2-HMAC-SHA256]
    Crypto --> KW[RFC 3394]
    App --> Store[EncryptedStore: hai slot ciphertext]
    Store --> Codec[ProfileCodec: canonical TLV / UTF-8]
```

`EquipmentCard` là điểm vào và thực thi quyền truy cập. `CryptoManager` giữ MK và khóa dữ liệu trong RAM, cất Wrapped MK trong persistent. `EncryptedStore` chịu trách nhiệm staging/commit, bố trí bản ghi, toàn vẹn và khôi phục bản cũ sau ngắt kết nối. Host chỉ biết APDU, không có tham chiếu đến khóa trong Applet. Hai adapter thật là simulator và PC/SC.

## Vòng đời

```mermaid
stateDiagram-v2
    [*] --> UNISSUED: cài Applet + issuer public key
    UNISSUED --> ISSUING: INIT_CARD có chữ ký Admin
    ISSUING --> ACTIVE: hồ sơ và ảnh commit + FINALIZE_ISSUANCE
    ACTIVE --> LOCKED: LOCK_CARD có chữ ký Admin
    LOCKED --> ACTIVE: UNLOCK_CARD có chữ ký Admin, PIN chưa blocked
```

PIN blocked là trạng thái riêng của OwnerPIN, không đổi lifecycle. Không có APDU reset PIN, xuất khóa, cá nhân hóa lại hoặc xóa khóa cũ trong bản này. Thẻ quên/khóa PIN được thay thẻ mới; chưa hỗ trợ tái cá nhân hóa nên không có quy trình hủy/khôi phục giả tạo.

## Lần đăng nhập đầu

```mermaid
sequenceDiagram
    participant H as Host
    participant C as Applet
    H->>C: VERIFY_PIN(PIN tạm)
    C-->>H: mustChangePin = 1
    Note over C: Không cấp quyền đọc dữ liệu/ký
    H->>C: CHANGE_PIN(PIN mới)
    C->>C: Stage PIN/Wrap/Salt, commit selector
    C->>C: Xóa toàn bộ phiên và khóa RAM
    C-->>H: 9000
    H->>C: VERIFY_PIN(PIN mới)
    C-->>H: mustChangePin = 0
    H->>C: AUTHENTICATE_CARD(challenge)
    C-->>H: Chữ ký RSA, hủy quyền ký giao dịch còn lại
    H->>C: VERIFY_PIN(PIN mới) cho giao dịch
    H->>C: AUTHORIZE_TRANSACTION(context + challenge)
    C-->>H: Chữ ký, tiêu thụ quyền một lần
```

## Dữ liệu lớn và mất kết nối

Mỗi chunk chứa tối đa 192 byte plaintext, mã hóa thành bản ghi cố định 256 byte: IV16 + ciphertext208 + HMAC32. Container plaintext có 192 byte (dữ liệu + zero fill) và một block PKCS#7 gồm 16 byte `10`. Độ dài thực được MAC bảo vệ.

Mỗi hồ sơ/ảnh có hai slot. BEGIN khởi tạo offset tạm; WRITE chỉ chấp nhận offset kế tiếp, chunk đủ 192 byte trừ chunk cuối; COMMIT kiểm tra mọi MAC, kiểm tra TLV nếu là hồ sơ, rồi transaction chuyển slot/total/version. Không ghi payload lớn trong transaction. Reset/deselect bỏ staging; bản đã commit không đổi.

Trước mỗi READ, toàn bộ bản đã commit được xác minh; chỉ sau đó trả chunk được yêu cầu. Do đó lỗi ở chunk sau không khiến chunk đầu được trả trước khi phát hiện.

## Ngân sách bộ nhớ

| Hạng mục | Dung lượng payload, chưa gồm overhead |
|---|---:|
| Profile tối đa | 768 byte plaintext, 2 × 4 × 256 = 2.048 byte persistent |
| Ảnh tối đa | 4.096 byte plaintext, 2 × 22 × 256 = 11.264 byte persistent |
| Salt + wrapped MK + Card ID | 130 byte persistent |
| Buffer RAM khai báo trực tiếp, gồm short staging | Khoảng 2.125 byte |
| Khóa transient, crypto engine và object runtime | Bổ sung theo implementation thẻ |

Giới hạn ảnh 4 KiB là cấu hình bảo thủ đã thử trên jCardSim, chưa phải số đo dung lượng trống của thẻ. Cần đo `JCSystem.getAvailableMemory`, transient memory và transaction buffer trên đúng thẻ; provisioning phải thất bại nếu thiếu tài nguyên. Code không tạo array hoặc object mới trong `process()`. Không dùng JSON, Java SE crypto hoặc tính toán `int` trong Applet.
