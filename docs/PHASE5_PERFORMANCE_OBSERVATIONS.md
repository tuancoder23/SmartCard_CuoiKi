# Quan sát thời gian Giai đoạn 5

Môi trường: Windows/JDK21, jCardSim3.0.5.11, card synthetic mới chỉ trong JVM; không PC/SC, không Backend/DB trong probe. Đo một lần bằng `System.nanoTime`, chưa warm-up/thống kê lặp; số chỉ mô tả lần chạy này, không phải SLA hay số đo chip thật. Log local `.tools/phase5-timing.log`, probe debug `.tools/phase5/TimingProbe.java`.

| Thao tác | Thời gian lần đo (ms) |
|---|---:|
| Issue gồm RSA key generation và ghi profile/photo synthetic | 443.040 |
| Connect + SELECT/status/identity | 9.260 |
| VERIFY PIN mặc định | 8.224 |
| CHANGE PIN/rewrap | 5.812 |
| VERIFY PIN mới | 6.164 |
| Ký LOGIN RSA | 4.366 |
| Đọc profile/photo synthetic | 11.933 |

Không tách RSA generation/ghi ảnh khỏi tổng issue trong probe này; không suy ra chúng bằng phép trừ. API latency, CPU/RAM, persistent memory và transaction buffer chưa có số đo riêng. Mọi metric JAVACOS/physical và power-cut: NOT_RUN/BLOCKED do chưa có card test/runtime instrumentation an toàn.

Browser E2E Phase3 hoàn thành38.9s, full-system Admin+JavaFX41.7s trong lần PASS cuối; đây là thời gian toàn ca gồm chờ UI/polling, không phải thời gian một giao dịch hoặc một APDU. Kết quả TestFX xác nhận FX pulse vẫn đáp ứng khi card operation chậm; không thay cho đo UX/DPI/phần cứng.
