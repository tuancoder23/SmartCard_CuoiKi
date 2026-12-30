# Kiến trúc tích hợp Giai đoạn 5

Giữ nguyên Applet, AID/CLA/INS, crypto, schema nghiệp vụ và outbound Agent. Feature freeze: chỉ sửa vòng đời, chẩn đoán, read model và trường hiển thị còn thiếu.

```mermaid
flowchart LR
  Admin[Admin React] --> Backend[Spring Boot REST]
  FX[Student JavaFX] --> Backend
  Backend --> DB[(MySQL8 port8081)]
  Agent[Java Card Agent] -->|outbound pairing / heartbeat / jobs| Backend
  Agent -->|exclusive PCSC khi làm job| Reader[JAVACOS Virtual Reader]
  FX -->|exclusive PCSC khi sinh viên kết nối| Reader
  Reader --> Card[EquipmentCard Applet]
```

Một card được chuyển quyền sử dụng từ Agent sang JavaFX sau phát hành. Không cho hai tiến trình cùng giữ exclusive; JavaFX chỉ liệt kê reader khi chờ, không tự VERIFY/INIT. Agent reader discovery dùng terminal metadata, không SELECT.

```mermaid
sequenceDiagram
  participant User as Sinh viên
  participant Agent
  participant PCSC
  participant API as Backend
  Agent->>PCSC: SYNC preflight SELECT / status / identity
  Agent->>PCSC: Close lease không reset
  Agent->>API: WAITING_FOR_HOLDER_PIN
  Agent->>User: Nhập PIN kín tại terminal
  User-->>Agent: PIN trong RAM
  Agent->>PCSC: Open / SELECT / kiểm tra lại ID và fingerprint
  Agent->>PCSC: VERIFY đúng một lần / ghi snapshot
  Agent->>API: Progress HTTP
  loop HTTP chưa trả sau 1 giây
    Agent->>PCSC: GET_CARD_STATUS trên owner thread
  end
  Agent->>PCSC: LOGOUT / close
```

Không reconnect giữa quá trình ghi. Riêng SYNC preflight được đóng trước thời gian chờ người dùng và kiểm tra identity lại khi kết nối mới. Progress HTTP chạy helper daemon; APDU/close vẫn trên owner. Không retry POST progress hay VERIFY.

```mermaid
flowchart TD
  Start[JavaFX connect] --> Identity[SELECT / card ID / fingerprint]
  Identity --> PIN[PIN hoặc first change]
  PIN --> Challenge[LOGIN / transaction challenge]
  Challenge --> Sign[Applet ký sau VERIFY]
  Sign --> API[Backend xác minh]
  API -->|2xx| Refresh[Tải trạng thái nghiệp vụ]
  API -->|mutation 5xx / mất response| Unknown[OUTCOME_UNKNOWN]
  Unknown --> Lock[Xóa phiên cục bộ / yêu cầu xác thực lại]
  Lock --> Lookup[Tra cứu danh sách và trạng thái Backend]
  Lookup --> Decision[Đối soát trước thao tác tiếp]
```

Đóng JavaFX: reset phiên ngay, dừng polling/card, cho business worker hoàn tất cleanup token đến muộn, rồi mới shutdown revocation worker. Chờ kết thúc có deadline khi ứng dụng gọi `shutdown`.

Môi trường test: `smartcard_equipment_management_test` trên 127.0.0.1:8081. jCardSim E2E và JAVACOS có evidence riêng; không dùng kết quả môi trường này thay môi trường kia. Profile runtime test JAVACOS chưa được tạo/xác minh; bản project JCIDE riêng không tự tạo card runtime riêng.
