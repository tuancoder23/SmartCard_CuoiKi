# Trusted Card Agent

## Phạm vi và thay đổi

Trước đây, Agent chỉ có token gắn với một phiên Admin, hết hạn trong tối đa 30 phút; khởi động lại phải ghép đôi. Luồng cũ vẫn được giữ cho tương thích. Luồng mới lưu danh tính thiết bị riêng và xác thực lại bằng ECDSA P-256. Khóa thiết bị độc lập với khóa Issuer và RSA trên thẻ. Không thay đổi Applet, APDU, AID, PIN, KDF, mã hóa, quy trình mượn/trả hoặc dữ liệu thẻ hiện có.

Lỗi HTTP 401 ban đầu: người dùng đã xác nhận nhập ID Agent 8 ký tự thay vì mã ghép đôi 43 ký tự. `PairingFlowTest` kiểm chứng từ chối ID tại máy và cho nhập mã mới. Không tắt Spring Security; `/agent/**` dùng xác thực service riêng, không diễn giải token Agent thành token Admin.

## Đăng ký lần đầu

```mermaid
sequenceDiagram
    actor Admin
    participant Web
    participant Agent
    participant Windows as DPAPI CurrentUser
    participant Backend
    Admin->>Web: Đăng nhập, tạo mã dùng một lần
    Web->>Backend: POST /admin/card-agents/pairings
    Backend-->>Web: Mã 256 bit, TTL 120 giây
    Admin->>Agent: Chạy RegisterTrustedAgent, nhập mã kín
    Agent->>Agent: Sinh khóa thiết bị P-256 riêng
    Agent->>Backend: POST /agent/register (mã, Device ID, tên, public key)
    Backend->>Backend: Khóa hàng, kiểm tra Admin, consume mã
    Backend-->>Agent: Agent ID, hạn đăng ký 90 ngày
    Agent->>Windows: Bảo vệ private key và cấu hình
    Note over Agent,Windows: Chỉ lưu mật khẩu Issuer nếu Admin gõ YES
```

Mã hết hạn, sai, đã dùng, phiên Admin hết hiệu lực có code riêng. Chi tiết chỉ được cung cấp sau khi trình bày mã ngẫu nhiên đủ độ dài. Không trả dữ liệu phiên/tài khoản. Pair hash giữ để phát hiện dùng lại; không lưu mã rõ. Thông tin xác thực thiết bị không tự đăng ký hoặc nâng quyền.

## Kết nối lại

```mermaid
sequenceDiagram
    participant Agent
    participant Windows as DPAPI CurrentUser
    participant Backend
    Agent->>Windows: Đọc credential bảo vệ
    Agent->>Backend: POST /agent/auth/challenge
    Backend-->>Agent: Nonce 256 bit, payload có domain/context, TTL 30 giây
    Agent->>Agent: Kiểm tra payload, ký bằng device private key
    Agent->>Backend: POST /agent/auth/verify
    Backend->>Backend: Kiểm tra public key, expiry, revocation; consume nonce
    Backend-->>Agent: Opaque access token 10 phút
    Agent->>Backend: Heartbeat / claim
    Note over Agent,Backend: 401 token hết hạn → xác thực lại; không replay APDU
```

Mỗi Agent có tối đa một challenge đang hiệu lực, tối đa 12 yêu cầu/phút. Cấp challenge mới thay challenge cũ. Auth thành công xoay token, token cũ hết hiệu lực; Backend chỉ lưu hash. Challenge và token nằm trong MySQL, không phụ thuộc cache tiến trình. Sau Backend restart vẫn xác thực được theo cùng thiết kế. Kiểm chứng restart tiến trình thực tế được ghi riêng trong test report, không suy từ kiến trúc thành PASS.

Thời hạn challenge được canonical hóa tới millisecond trước khi lưu và dựng payload, để round-trip MySQL DATETIME(6) không thay đổi dữ liệu đã ký. Consume pairing refresh lookup hint dưới khóa sau khi khóa phiên Admin, tránh optimistic conflict do hint cũ khi hai request dùng cùng mã.

## Phân quyền và recovery

Trusted Agent thuộc principal Admin đăng ký, có thể xuất hiện sau khi Admin đăng nhập phiên mới. Heartbeat độc lập với phiên đăng nhập. Mỗi job lưu `admin_session_id` riêng và vẫn có Agent/Reader/target/nonce/requestId/deadline 5 phút. Backend kiểm tra phiên Admin tạo job khi claim/progress/complete. Job đang chờ có phiên hết hiệu lực được đánh dấu FAILED và không gửi cho thẻ. Device credential không gọi được API Admin. Thu hồi thiết bị vô hiệu hóa token/challenge và ngăn claim; không thể hoàn tác APDU đã thực hiện.

Reconnect có exponential backoff và jitter, trần 30 giây. Không retry mù các thao tác ghi: Agent chỉ claim job QUEUED, chuyển RUNNING một lần, không nhận lại job RUNNING. Mất ACK hoặc lỗi giữa ghi phải dùng receipt/fingerprint và luồng RECONCILE hiện tại. Reader vắng không cản heartbeat; không được coi Agent Online là Card Ready.

Đối với Trusted Agent, ISSUE cần reader có thẻ và snapshot INSPECT thành công `00000000` trong 60 giây. Snapshot hết hiệu lực khi quan sát thấy rút thẻ hoặc bắt đầu job thay đổi thẻ. Không SELECT ngầm trong heartbeat: kiểm tra Applet cần thao tác rõ ràng của Admin. Snapshot không chứng minh thẻ không bị đổi giữa hai lần polling; CardWorker luôn kiểm tra trực tiếp lại trước ghi và giữ cơ chế Issuer Authentication hiện tại.

## Lưu trữ Windows và giới hạn

`%LOCALAPPDATA%\SmartCard\TrustedAgent\credential.dpapi`: DPAPI CurrentUser, `CRYPTPROTECT_UI_FORBIDDEN`, không dùng LOCAL_MACHINE. Gồm private key thiết bị, Backend URL, metadata và mật khẩu PKCS12 nếu đồng ý. Ghi temp đã mã hóa rồi atomic replace; file lock giữ suốt đời Agent. Không lưu token truy cập dài hạn, PIN, pairing code, secret trong CLI, `.env`, Git hoặc log. Byte buffer được wipe khi có thể; String/key object và RAM JVM không có bảo đảm secure erasure.

DPAPI bảo vệ khi lưu, không thay thế HSM. Mã chạy dưới cùng tài khoản Windows hoặc máy bị chiếm có thể giải mã. Giữ quyền profile Windows, TLS ngoài loopback và quyền MySQL tối thiểu. Credential mất/hỏng/không giải mã được dừng an toàn, không password mặc định. Hết 90 ngày hoặc bị revoke cần Admin phê duyệt mã mới và đăng ký khóa mới. Không tự di chuyển profile/issuer sang máy khác.

Agent chạy ẩn không thể hỏi PIN chủ thẻ. Phát hành dùng PIN mặc định theo chính sách hiện hành không cần hỏi chủ thẻ; SYNC_PROFILE cần chạy Agent ở terminal tương tác sau khi dừng Agent ẩn. Agent ẩn từ chối an toàn tác vụ cần PIN; không tự lấy PIN từ nơi khác.

## API và database

| API | Quyền / mục đích |
|---|---|
| POST `/admin/card-agents/pairings` | Admin sống, mã 120 giây dùng một lần |
| POST `/agent/register` | Mã hợp lệ + deviceId/name/publicKey; không nhận private key |
| POST `/agent/auth/challenge` | Thiết bị đăng ký chưa revoke/hết hạn |
| POST `/agent/auth/verify` | Proof ECDSA của đúng nonce/context |
| POST `/admin/card-agents/{id}/revoke` | Admin sở hữu thiết bị |
| GET `/admin/card-agents` | Thêm metadata tin cậy và readiness reader |
| `/agent/pair`, heartbeat, claim, progress, complete | Giữ tương thích; luồng mới tách quyền thiết bị và job |

V4 mở rộng `card_agents`, bổ sung phiên Admin trên job và backfill job cũ. V5 bổ sung snapshot readiness. V1–V3 giữ nguyên; không DROP/reset dữ liệu. OpenAPI xuất từ Backend test: `OPENAPI_TRUSTED_AGENT.json`.

## File thay đổi

- Backend: `agent/AgentController`, `AgentService`, `CardAgent`, `CardAgentJob`; thêm `TrustedAgentService`; migration V4/V5; `TrustedAgentTest`, `TrustedAgentHttpTest`, cập nhật test migration.
- Agent: `AgentMain`, `BackendChannel`, dependency DPAPI; thêm `DeviceVault`, `TrustedConnection`, `TrustedAgentMain` và hai lớp test.
- Website: `AgentPanel`, `IssuanceWizard`, API types/messages, test lựa chọn Agent và contract.
- Scripts: `RegisterTrustedAgent`, `StartAdminSystem`, `StopAdminSystem`, `StartCardAgent`, `TestTrustedAgentStartup`; `.gitignore` bỏ qua DPAPI.
- Nghiệm thu: `TrustedRuntimeTest` chạy JVM Agent thật qua HTTP outage/restart và revoke; `TrustedAgentStartupFixture` chỉ nằm trong test classpath, bị giới hạn cổng/schema/profile tổng hợp, không tạo card job.
- Tài liệu: README, bộ ba TRUSTED_CARD_AGENT và OpenAPI snapshot.

Các thay đổi Giai đoạn 4/5 và sửa nhấp nháy có sẵn trong working tree được giữ nguyên, không gộp thành thay đổi của riêng tính năng này.
