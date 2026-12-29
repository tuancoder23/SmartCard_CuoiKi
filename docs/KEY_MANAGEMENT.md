# Quản lý khóa

## Chính sách PIN mới — ưu tiên áp dụng

Thẻ phát hành/cấp lại dùng mặc định `123456`, `mustChangePin=true`; Applet từ chối INIT với PIN khác. PIN mới sáu chữ số ASCII phải khác PIN hiện tại và khác `123456`; đổi thành công xóa phiên, bắt buộc VERIFY lại. Mỗi thẻ vẫn có Card Secret, salt, MK và RSA riêng. Cơ chế dẫn xuất dưới đây đã được đối chiếu trực tiếp với KeyDerivation.java/CryptoManager.java và **không thay đổi** khi áp dụng chính sách mới. Không dùng PIN làm AES key trực tiếp.

PIN mặc định công khai tạo nguy cơ người giữ thẻ đổi PIN trước sinh viên; không tương đương PIN tạm ngẫu nhiên. Xem [chính sách/rủi ro/quy trình](PIN_POLICY_UPDATE.md). Không tự đổi PIN hoặc ghi đè thẻ đã phát hành trước đây.

## Phân cấp

```mermaid
flowchart TD
    PIN[PIN 6 chữ số] --> PRF[HMAC-SHA256: Card Secret, domain + PIN]
    CS[Card Secret: ngẫu nhiên 256 bit trong HMACKey persistent] --> PRF
    PRF --> PBK[PBKDF2-HMAC-SHA256: salt16, 1024 vòng]
    Salt[Salt ngẫu nhiên mới khi thiết lập/đổi PIN] --> PBK
    PBK --> KEK[KEK AES-256 trong RAM]
    RNG[RandomData.ALG_SECURE_RANDOM] --> MK[Master Key ngẫu nhiên 256 bit]
    MK --> KW[RFC 3394 AES Key Wrap]
    KEK --> KW
    KW --> WMK[Wrapped MK40 persistent]
    MK --> HKDF[HKDF-SHA256 extract / expand]
    HKDF --> DEK[DEK AES-128 transient]
    HKDF --> MAC[MAC Key HMAC-SHA256 transient]
    RNG --> RSA[Cặp khóa RSA-2048 riêng mỗi thẻ]
    RSA --> Sign[SHA256withRSA cho định danh / giao dịch]
```

Card Secret là key object persistent, không có APDU đọc; không dùng một secret chung. MK, KEK và DEK không có byte array plaintext persistent. Khóa định danh RSA tách biệt MK. Issuer P-256 private key nằm ngoài thẻ, Applet chỉ giữ public key provision tại INSTALL.

## Thông số chính xác

- PIN: sáu byte ASCII `30`..`39`. Không dùng PIN trực tiếp làm AES key.
- Prehash: `HMAC-SHA256(CardSecret, 455150494E01 || PIN)`, 32 byte.
- KEK: PBKDF2-HMAC-SHA256(prehash, salt16, iterations=1024, dkLen=32), theo [RFC 8018](https://www.rfc-editor.org/rfc/rfc8018.html). Chỉ hỗ trợ output một block 32 byte; không quảng bá implementation này như PBKDF2 đa độ dài.
- MK: 32 byte ngẫu nhiên. Wrap thành 40 byte bằng KEK256 theo [RFC 3394](https://www.rfc-editor.org/rfc/rfc3394.html), IV `A6` lặp 8 lần; kiểm tra đủ 8 byte integrity register trước khi dùng MK. AES-ECB chỉ là primitive nội bộ RFC 3394, không phải phương thức mã hóa hồ sơ.
- HKDF extract: PRK = HMAC-SHA256(zero32, MK). Expand một block theo [RFC 5869](https://www.rfc-editor.org/rfc/rfc5869.html): info DEK = `45512F0144454B`, info MAC = `45512F014D4143`; nối byte counter `01`. DEK lấy 16 byte đầu; MAC lấy đủ 32 byte. Không dùng KEK mã hóa dữ liệu.
- Dữ liệu: AES-128-CBC + HMAC-SHA256 toàn bộ tag32, Encrypt-then-MAC, IV16 mới cho mỗi bản ghi.
- Bản ghi MAC: `CardID18 || type1 || version2 || total2 || index2 || actualLength2 || IV16 || ciphertext208`; số nhiều byte big-endian. Type1=profile, type2=photo. Phiên bản tăng khi commit, chặn khi đạt 32767 thay vì wrap số.

1024 vòng là cấu hình phát triển **chưa được hiệu chỉnh cho thẻ thật**, không phải mức khuyến nghị chung cho password máy chủ. PIN chỉ có một triệu khả năng; an toàn còn dựa vào Card Secret không xuất thẻ và OwnerPIN giới hạn ba lần thử. Nếu mất cả Card Secret lẫn Wrapped MK, PIN entropy thấp; hệ thống không được quảng bá như chống mọi tấn công trích xuất phần cứng. Không thực thi KDF trước khi OwnerPIN chấp nhận, ngoại trừ INIT_CARD có bằng chứng Admin.

SDK 3.0.4 cung cấp API HMAC-SHA256, SHA-256, AES CBC/ECB, transient AES/HMAC key, RSA-SHA256 và ECDSA-SHA256. Có hằng số API không chứng minh thiết bị cài primitive. Constructor cố ý để `NO_SUCH_ALGORITHM`/thiếu bộ nhớ làm INSTALL thất bại, không hạ cấp thuật toán.

## Đổi PIN an toàn

```mermaid
sequenceDiagram
    participant U as User
    participant A as Applet
    participant I as Slot không hoạt động
    participant P as Selector persistent
    U->>A: VERIFY_PIN cũ
    A->>A: OwnerPIN check, unwrap MK trong RAM
    U->>A: CHANGE_PIN mới khác PIN cũ
    A->>I: Salt mới + Wrapped MK mới
    A->>A: Unwrap staging và so với MK
    A->>I: OwnerPIN mới
    A->>P: beginTransaction
    A->>P: pinSlot = inactive; mustChangePin = false
    A->>P: commitTransaction
    A->>A: Xóa phiên, MK/KEK/DEK/MAC RAM
    Note over U,A: Phải VERIFY_PIN mới lại
```

Hai OwnerPIN cho phép stage trước transaction cuối. Trước commit, selector vẫn trỏ đúng PIN/salt/wrap cũ. Sau commit, cả ba được chọn bằng cùng một byte selector. Không đổi MK, DEK, MAC, ciphertext hoặc cặp khóa định danh. Retry counter của `OwnerPIN.check` không rollback theo transaction; không đặt `check` trong transaction rồi mong phục hồi counter. Cần xác nhận timing mất nguồn và bảo đảm atomicity của JCRE trên phần cứng; jCardSim không chứng minh mất nguồn vật lý.

## Kiểm thử chuẩn và đo thời gian

`CryptoTest` đối chiếu PBKDF2 với vector một block trong [RFC 7914 §11](https://www.rfc-editor.org/rfc/rfc7914.html#section-11), các vector password/salt 1, 2, 4096 vòng, HKDF extract/expand block đầu của RFC5869 test case1 và AES Key Wrap 256/256 tại RFC3394 §4.6. Kiểm thử vector kiểm tra tương thích, không phải đánh giá độ khó phá thuật toán.

`KdfBenchmark` đo mười lần VERIFY_PIN sau ba lần warmup và ghi `target/phase1-metrics.json`. Đây là thời gian JVM/jCardSim gồm cả unwrap và HKDF; không dùng kết quả đó làm thời gian MCU. Độ trễ và iteration count sản xuất còn chờ thử đúng thiết bị.
