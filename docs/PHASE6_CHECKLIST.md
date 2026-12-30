# Checklist nghiệm thu Giai đoạn 6

- [ ] Tạo và xác minh profile/storage JAVACOS test riêng; giữ nguyên card hiện tại của người dùng.
- [ ] Reader present=true; lưu runtime/SDK/ATR/driver/profile và GP registry không chứa secret.
- [ ] Xác định nguyên nhân riêng INSTALL for load6985 bằng registry/auth/privileges/runtime/memory.
- [ ] INSTALL với public issuer đúng65 byte, kiểm tra CAP/hash/instance/SELECT/status/issuer hợp lệ.
- [ ] Card Agent standard outbound pairing và Website chọn Agent/reader đúng; không fixture shortcuts.
- [ ] Phát hành từ Website rồi JavaFX dùng cùng card thực tế, đổi PIN, RSA login, profile/photo.
- [ ] Hoàn thành BORROW_REQUEST/HANDOVER/RETURN_REQUEST/CONFIRMATION và Admin xác nhận vật lý, đối chiếu MySQL.
- [ ] Native network/ACK/removal/reader contention/revocation/saiPIN/blocked/reissue trên card test riêng.
- [ ] Bổ sung số đo JAVACOS và physical riêng: KDF/RSA/ảnh/sign/latency/memory/CPU/RAM.
- [ ] Power-cut có harness an toàn; không dùng reset jCardSim để tuyên bố power-cut atomicity native.
- [ ] Chạy lại regression trên snapshot bàn giao, gắn source revision/hash và packaging smoke mới.
- [ ] Kiểm tra secure messaging, HTTPS/PKI, code signing, issuer lifecycle/backup/rotation và OS permissions theo thiết kế được duyệt.
- [ ] Kiểm tra UI nhiều DPI/màn hình, accessibility và đa reader thực tế.
- [ ] Chỉ nghiệm thu tích hợp khi tất cả blocker native có evidence; không suy từ test JVM PASS.
