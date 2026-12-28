# Báo cáo bàn giao Giai đoạn 1

Ngày thực hiện: 28/12/2026. Phạm vi: Smart Card Applet, Host/APDU test, công cụ PC/SC và tài liệu. Không triển khai giai đoạn giao diện/Backend/Database.

## 1. Hiện trạng trước triển khai

Workspace ban đầu không có source, build, README hay APDU contract. Chỉ có cấu hình RTK/Codex và bộ skill. Không xóa hoặc tạo lại source dự án cũ. Đã kiểm tra công cụ thực tế và tìm thấy SDK3.0.4, JCIDE/JAVACOS, JDK8/JDK21 và Maven.

## 2. Kiến trúc đã triển khai

Applet package `vn.edu.smartcard`, package AID `F0455155495001`, instance AID `F045515549500101`, CLA80. Các sơ đồ lifecycle, PIN lần đầu, key hierarchy và PIN rewrapping nằm trong `PHASE1_ARCHITECTURE.md` và `KEY_MANAGEMENT.md`.

Hồ sơ/ảnh sử dụng hai slot ciphertext, chunk192, AES-CBC + HMAC-SHA256 trước giải mã. PIN dùng hai OwnerPIN và selector atomic; MK không đổi khi đổi PIN. Admin phải ký nonce và command hash bằng issuer P-256; card identity dùng RSA2048 riêng. Mọi quyền nghiệp vụ được kiểm tra trong Applet.

## 3. Source và file mới

Source Applet, dưới `smartcard-applet/src/main/java/vn/edu/smartcard/`:

- `EquipmentCard.java`: APDU, lifecycle, OwnerPIN, first login, reauthentication, identity signature và one-time transaction authorization.
- `AdminAuthentication.java`: provision P-256 public key, challenge/proof, command-bound one-shot grant.
- `CryptoManager.java`: key hierarchy, random key generation, unlock/rewrap, AES/HMAC records và key wiping.
- `KeyDerivation.java`: PBKDF2-HMAC-SHA256 output32 và HMAC primitive.
- `KeyWrapping.java`: RFC3394 wrap/unwrap MK256 bằng KEK256.
- `EncryptedStore.java`: hai slot, staging, chunk sequence, commit và kiểm tra toàn vẹn toàn blob.
- `ProfileCodec.java`: CardID/date/PIN/TLV/UTF-8 validation.

Host dưới `host-tests/src/main/java/vn/edu/smartcard/host/`: `CardClient.java`, `PcscRunner.java`, `PhotoTool.java`, `CardTool.java`.

Test dưới `host-tests/src/test/java/vn/edu/smartcard/`: `CardFixture.java`, `FirstSliceTest.java`, `IssuanceTest.java`, `PinManagementTest.java`, `CryptoTest.java`, `ProfilePhotoTest.java`, `SecurityTest.java`, `PersistenceTest.java`, `HostToolTest.java`, `KdfBenchmark.java`.

Build/công cụ: `pom.xml`, `.gitignore`, `scripts/Test.ps1`, `scripts/BuildCap.ps1`, `scripts/WriteTestReport.ps1`.

Tài liệu: `README.md`, `docs/PHASE1_ARCHITECTURE.md`, `docs/KEY_MANAGEMENT.md`, `docs/APDU_SPECIFICATION.md`, `docs/SECURITY_DESIGN.md`, `docs/JCIDE_TEST_GUIDE.md`, `docs/PHASE2_INTERFACES.md`, báo cáo này và `docs/TEST_RESULTS_GENERATED.md`.

Các file có sẵn đã chỉnh sửa: **không có**. `AGENTS.md`, `RTK.md`, `.codex/hooks.json` và bộ skill được giữ nguyên trong đợt triển khai Smart Card này. Thư mục không có Git metadata nên không có commit/diff từ Git; danh sách trên là file mới đã tạo trong workspace.

## 4. Kiểm thử tự động

Nguồn kết quả là JUnit XML thật, tổng hợp bằng `scripts/WriteTestReport.ps1`; danh sách từng ca trong [TEST_RESULTS_GENERATED.md](TEST_RESULTS_GENERATED.md). Không coi ca chưa chạy trên môi trường khác là PASS.

| Nhóm | Ca tự động | Nội dung |
|---|---:|---|
| CryptoTest | 4 | PBKDF2, HKDF RFC5869, AES Key Wrap RFC3394, integrity unwrap |
| FirstSliceTest | 3 | Status mới, issuance cần Admin, dữ liệu chưa đủ không finalize |
| HostToolTest | 1 | Smoke tool dùng cùng transport, phát hành/đổi PIN/round trip/chữ ký, không phát hành lại ACTIVE |
| IssuanceTest | 8 | CardID/date, quyền đọc, immutable CardID, CLA/INS/P1P2/Lc |
| PinManagementTest | 6 | PIN tạm, first-change gate, reverify, 3 retries qua deselect/reset, retry restoration, logout khi đổi |
| PersistenceTest | 14 | IV/cipher/MAC corruption, chunk swap, toàn vẹn chunk sau, unwrap fail, MK/ciphertext không đổi khi đổi PIN, key wiping, reset trước commit selector |
| ProfilePhotoTest | 15 | UTF-8, cập nhật có quyền, sequential chunks, interrupted upload, giới hạn4096, JPEG/SHA256 round trip |
| SecurityTest | 14 | Card challenge, signed transaction context, fresh PIN, lock/unlock, replay, nonce/grant one-shot, reset/logout/deselect |
| **Tổng** | **65** | Kết quả PASS/FAIL/SKIP lấy từ báo cáo tự động bên cạnh |

Reflection trong `PersistenceTest` chỉ dùng trong JVM để quan sát invariant hoặc mô phỏng lỗi dữ liệu. Không có APDU debug/bypass/secret export trong source được đưa vào CAP. Reset sau staging chưa chứng minh mất nguồn trong `commitTransaction`.

## 5. Build và artifact

Các lệnh đã chạy:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/BuildCap.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/WriteTestReport.ps1
java -cp "target/test-classes;target/classes;.tools/m2/com/klinec/jcardsim/3.0.5.11/jcardsim-3.0.5.11.jar" vn.edu.smartcard.KdfBenchmark
java -cp target/test-classes vn.edu.smartcard.host.PcscRunner
java -cp target/test-classes vn.edu.smartcard.host.PcscRunner 0
```

CAP được compile với `api_classic.jar`3.0.4 bằng JDK8, converter Oracle v26.0 nhắm target3.0.4, không `-i`, không `-noverify`. Log converter `target/cap-build.log`: **0 errors, 0 warnings**. Compiler JDK8 có một cảnh báo bootstrap classpath; không nhầm cảnh báo compiler với kết quả verifier.

Artifact: `target/cap/vn/edu/smartcard/javacard/smartcard.cap`, **38.711 byte**. SHA256 của bản build bàn giao:

```text
65148EC85A784488A6DCD280BC9AFEB474E6FC5D6D3C546A13ACEDC0004AD12A
```

Hash trên áp dụng cho đúng artifact bàn giao; converter có timestamp ZIP nên build lại có thể đổi hash. Thời gian VERIFY_PIN (1024 vòng, jCardSim/JDK21) ghi trong `target/phase1-metrics.json`: trung bình **4,031 ms**, mười mẫu sau ba lần warmup. Đây là đo JVM, không phải số đo thẻ thật và chưa đủ để chốt iteration count sản xuất.

## 6. Ma trận môi trường và blocker

| Hạng mục | Host/jCardSim | SDK/CAP verifier | JCIDE/JAVACOS runtime | Thẻ vật lý |
|---|---|---|---|---|
| Luồng APDU/PIN/issuance/profile/photo/chữ ký | Đã chạy, xem kết quả65 ca | Compile/verify đạt | Chưa chạy được CAP | Chưa chạy |
| API Java Card3.0.4, không int/SE trên thẻ | Source được JVM compile | Đã compile API thật và verify target3.0.4 | Chưa xác nhận primitive chip | Chưa xác nhận |
| PBKDF2/HKDF/key wrapping vectors | Đã chạy | Source trong CAP | Chưa chạy vectors ở runtime này | Chưa chạy |
| Mất nguồn đúng giữa transaction | Chỉ staging/reset logic | Không chứng minh runtime atomicity | Chưa có fault hook hoạt động | Chưa có power-cut harness |
| Bộ nhớ và PBKDF2/keygen latency | Chỉ giới hạn cấu hình và đo JVM | Không chứng minh RAM thẻ | Chưa đo | Chưa đo |

PC/SC liệt kê hai reader ảo JAVACOS, nhưng connect trả `CardNotPresentException`/`SCARD_W_REMOVED_CARD`. Đã tải GlobalPlatformPro25.10.20 chính thức, chạy bản sao JAVACOS trong `.tools/javacos-runtime` và thử `--list`; vẫn `Card not present`. Đã dừng tiến trình bản sao; không reset simulator/thẻ hiện hữu. Vì vậy **không đánh dấu PASS cho INSTALL hoặc chạy CAP trên JAVACOS**.

Các mục chờ môi trường được báo là NOT RUN/BLOCKED ở bảng, không cộng giả vào65 test JUnit hoặc tự tạo test SKIP rỗng. Để gỡ blocker cần kết nối simulator trong JCIDE để reader có card present, hoặc cung cấp thẻ/đầu đọc phù hợp. Không cần mở rộng sang Backend để giải quyết việc này.

## 7. Mức hoàn thành và bước tiếp theo

Đã bàn giao implementation của các chức năng Smart Card Core, APDU contract, host tool, kiểm thử tự động và tài liệu. **Chưa nghiệm thu toàn bộ Giai đoạn1 trên môi trường đích** do còn runtime JAVACOS/thẻ vật lý, dung lượng thực, thời gian KDF và mất nguồn giữa transaction chưa xác minh.

Giới hạn chủ ý: không reset PIN/secure reinitialization; trường hợp quên PIN cấp thẻ mới. Admin update cần holder unlock, không có recovery wrap. APDU transport chưa được mã hóa; chữ ký Admin không phải secure messaging. Ảnh4096 byte là cấu hình phát triển, chưa phải dung lượng đo được của thẻ. Xem `SECURITY_DESIGN.md` để biết ranh giới bảo mật.

Trước giai đoạn2: chạy lại smoke trên runtime đích, thử power-cut/transaction buffer, đo và chọn iteration count có căn cứ, xác nhận budget RAM/persistent/APDU timeout. Sau khi đạt, mới nối JavaFX/Spring Boot theo `PHASE2_INTERFACES.md`, bổ sung challenge TTL/consumed registry, revocation, enrollment và nghiệp vụ mượn/trả.
