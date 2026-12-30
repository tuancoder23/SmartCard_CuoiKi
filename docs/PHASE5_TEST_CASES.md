# Ma trận kiểm thử Giai đoạn 5

| ID | Ca kiểm thử | Môi trường/evidence | Trạng thái |
|---|---|---|---|
| T01 | Applet/Host regression, PIN, KDF, wrap, encrypted store, signature, reset/deselect | 75 JUnit | PASS |
| T02 | Backend auth/card/transaction/borrowing/return/policy/concurrency/MySQL | 77 JUnit | PASS |
| T03 | Agent issue/sync/lock/reconcile/receipt/reader/failure | 20 JUnit | PASS |
| T04 | Admin HTTP/UI/contract/forms/session/Agent availability | 32 Vitest | PASS |
| T05 | JavaFX actual FXML/TestFX/coordinator/card/HTTP/DTO/contract | 56 JUnit | PASS |
| T06 | HTTP5xx mutation giữ trạng thái unknown, không retry | BackendApiTest + Coordinator behavior | PASS |
| T07 | Close khi LOGIN verify đang chờ, token đến muộn được revoke | CoordinatorTest | PASS |
| T08 | 401 cũ sau phiên Admin mới | client.test.ts | PASS |
| T09 | Agent offline/reader stale có giải thích và xóa lựa chọn cũ | agent-selection.test.tsx | PASS |
| T10 | Slow monitor / exclusive idle5s | CardProtocolTest mô phỏng Windows deadline | PASS; native NOT_RUN |
| T11 | Human PIN wait không giữ lease; progress HTTP6s không làm hết exclusive | CardWorkerTest seam deadline | PASS; native NOT_RUN |
| T12 | Proof target còn TTL giữa101 proof target khác | Phase3ReadModelsTest/MySQL | PASS |
| T13 | Busy filter không bị đổi lặng lẽ; details giữ reason/submission/return | TestFX + DisplayRowTest | PASS |
| T14 | .env precedence/schema URL guard | TestConfiguration + URLdevelopment rejection | PASS ngoài tổng JUnit |
| T15 | Stale packaged artifact bị report từ chối | ReportPhase4 guard | PASS guard; smoke package mới NOT_RUN |
| T16 | CAP build/verification3.0.4 | BuildCap/log/hash | PASS build; không phải runtime |
| T17 | Admin browser ký mượn/trả qua Agent/Applet test | Playwright Phase3 | Xem báo cáo cuối |
| T18 | Admin browser + JavaFX thật + một card logic dùng chung | Playwright Phase4 full-system | Xem báo cáo cuối |
| T19 | GP registry và SCP02/C-MAC | Có log native registry trước/sau, package có, instance tạo mới | PASS registry/auth; privilege/memory chi tiết chưa đo |
| T20 | INSTALL raw issuer65byte/SELECT/status | Native INSTALL9000/SELECT9000/status000000009000; issuer-private-key signature chưa chạy | PASS INSTALL/status; issuer private auth NOT_RUN |
| T21 | Native pairing/Website issue/JavaFX activate/bốn purpose/return | Cùng card JAVACOS test từ đầu đến cuối | BLOCKED |
| T22 | Native sai PIN1/2/3, block, revoke/reissue giữ history | Chỉ card test được phép hủy dữ liệu | BLOCKED |
| T23 | Rút card lúc read/sign/issue, mất ACK/reconcile, busy reader native | Chỉ runtime test riêng | BLOCKED |
| T24 | Reject, reservation expired, maxborrow, overdue/unpaid/damage/loss/payment/exceptional return | Backend rules/security suites | PASS tự động; UI native NOT_RUN |
| T25 | Card swap/challenge expired/backend offline/late callbacks | JVM seams + Backend security | PASS tự động; native NOT_RUN |
| T26 | SELECT/KDF/changePIN/RSA/ảnh/APDU latency/memory/CPU/RAM chip | Có probe JVM đơn lẻ trong PHASE5_PERFORMANCE_OBSERVATIONS; chưa có native profile/instrumentation | JVM quan sát; native NOT_RUN |
| T27 | Power-cut giữa transaction | Không có harness runtime an toàn | NOT_RUN |
| T28 | Physical card, secure messaging, HTTPS/PKI triển khai | Ngoài bằng chứng simulator hiện có | NOT_RUN |

T06–T13/T24/T25 nằm trong tổng T01–T05: không cộng lần thứ hai. RED và GREEN là hai lần chạy cùng ca, chỉ đếm kết quả cuối. Không cộng NOT_RUN/BLOCKED vào PASS/SKIP tự động.
