# Kiến trúc Giai đoạn 3

## Các module

`admin-web` là React/TypeScript, Vite, Ant Design, React Router, TanStack Query và Recharts. Giao diện tiếng Việt, màu chủ đạo #2563EB, nền #F5F7FB, có 12 màn hình quản trị. Token Admin chỉ nằm trong RAM. Fetch dùng timeout 15 giây, không tự retry mutation, không cookies, không token trong URL.

`card-agent` là Maven/Java21/PCSC, tái sử dụng trực tiếp source CardClient, CardTool và PhotoTool. Không nhân bản hợp đồng APDU. Issuer Private Key lấy từ PKCS12 đã tồn tại, mật khẩu nhập kín tại terminal. Không tự sinh issuer mới trong production.

Backend Giai đoạn2 được mở rộng tối thiểu: pairing/agent jobs, DTO truy vấn có join và bộ lọc phía server, overview và danh sách bằng chứng VERIFIED cho Admin. V3 thêm `card_agents` và `card_agent_jobs`; V1/V2 giữ nguyên. Auth, chữ ký RSA, trạng thái mượn/trả và tính phí vẫn do các service Giai đoạn2 quyết định.

```mermaid
flowchart LR
  A[Admin React :3000] -->|Bearer Admin /api qua proxy| B[Spring Boot :8080]
  B --> D[(MySQL8 :8081)]
  C[Java Card Agent / terminal kín] -->|HTTPS hoặc HTTP loopback / token Agent| B
  C --> K[Issuer PKCS12 cục bộ]
  C --> P[CardClient / PCSC]
  P --> S[Applet Java Card 3.0.4]
  H[Host Tool / JavaFX tương lai] -->|Challenge và chữ ký RSA| B
  H --> S
```

Chọn Backend-mediated polling thay Local HTTP: trình duyệt không gọi localhost Agent, không cần mở CORS/Origin cho cổng 8765, tránh mixed content và chính sách Local Network Access. Agent không có HTTP listener. Các ca Origin/Host của Local HTTP không áp dụng cho production Agent. Backend không mở wildcard CORS. Vite proxy dùng cùng origin trong phát triển; triển khai thật cần reverse proxy cùng origin và HTTPS.

## Phiên và quyền

```mermaid
sequenceDiagram
  actor A as Admin
  participant W as Website
  participant B as Backend
  participant C as Agent
  A->>W: Username / password
  W->>B: Login Admin
  B-->>W: Opaque session token
  W->>B: /auth/me xác minh ADMIN
  W->>B: Tạo pairing (120 giây)
  A->>C: Nhập mã pairing tại terminal
  C->>B: Redeem một lần
  B-->>C: Token riêng <=30 phút, gắn Admin session
  C->>B: Heartbeat / inventory / claim
  A->>W: Logout
  W->>B: Revoke Admin session
  C->>B: Heartbeat / mutation tiếp theo
  B-->>C: 401, Agent phải ghép lại
```

Agent token không được TokenFilter diễn giải thành Admin; đường dẫn `/agent/**` xác thực riêng tại AgentService trên mọi thao tác trừ redeem pairing. Token chỉ lưu hash SHA256; mã pairing cũng chỉ lưu hash. Job có requestId, nonce riêng, deadline 5 phút, target, reader, CardID/fingerprint. Không có route raw APDU, ký dữ liệu tùy ý, xuất khóa hay reset PIN.

## Phát hành và lỗi

Xem CARD_ISSUANCE_UI_FLOW.md. PIN mặc định `123456` theo PIN_POLICY_UPDATE.md có ưu tiên cao hơn prompt Giai đoạn3 cũ. Backend không nhận PIN trong DTO phát hành.

```mermaid
flowchart TD
  J[Job được claim đúng một lần] --> S[SELECT + GET_STATUS]
  S -->|UNISSUED| I[INIT default PIN + khóa riêng]
  S -->|Đã phát hành| E[Từ chối khởi tạo lại]
  I --> R[Biên nhận public metadata + progress fingerprint]
  R --> P[Ghi profile và ảnh chunk192]
  P --> F[FINALIZE + đọc lại status]
  F --> B[Backend complete / pending proof]
  P -->|Mất thẻ / APDU lỗi| Q[Cách ly chip ISSUING / không tự resume]
  B -->|Mất ACK| C[Đối soát cùng phiên CardID + fingerprint]
  C -->|Chip finalized đúng danh tính| B
  C -->|Thiếu receipt hoặc sai danh tính| Q
```

Một job dùng cùng connection, không tự reconnect khi đang ghi. Fingerprint được ghi nhận sau INIT; biên nhận trên đĩa chỉ có CardID/fingerprint/SPKI công khai. Nếu tiến trình mất ngay sau INIT trước khi Backend nhận fingerprint, quy trình không tự nhận thẻ khác: cần kiểm tra biên nhận và xử lý thủ công. MySQL rollback không rollback chip. Hết TTL không đồng nghĩa có thể tái INIT.

## Kiểm thử

Unit Frontend có mock HTTP tách riêng. Card Agent tests dùng Applet thật trong jCardSim, source simulator chỉ thuộc test. BrowserFixture nằm trong backend test source, bắt buộc biến PHASE3_BROWSER_TEST=true và schema `_test` MySQL8 loopback:8081. Harness chỉ bind loopback18766, yêu cầu test secret/Host chính xác, từ chối Origin; không đóng gói vào production. Browser E2E dùng React thật, Backend thật, MySQL thật, actual CardWorker và chữ ký Applet thật.

Phiên bản dependency chính xác nằm trong package-lock.json và các pom.xml; hướng dẫn tương thích tham khảo [Vite](https://vite.dev/guide/), [Ant Design](https://ant.design/docs/react/introduce/), [Playwright](https://playwright.dev/docs/intro). Node thực kiểm tra: 24.12.0. jsdom29.1.1 được chọn vì tương thích Node hiện có; jsdom mới hơn yêu cầu Node cao hơn. Không nâng Java Card SDK hoặc JDK8 BuildCap.
