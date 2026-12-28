# ERD và cardinality

```mermaid
erDiagram
    ADMIN_USERS ||--o{ CARD_ISSUANCE_SESSIONS : initiates
    STUDENTS ||--o{ SMART_CARDS : owns_history
    STUDENTS ||--o{ CARD_ISSUANCE_SESSIONS : receives
    SMART_CARDS ||--o{ CARD_ISSUANCE_SESSIONS : reconciles
    SMART_CARDS o|--o{ AUTH_SESSIONS : identifies_user
    SMART_CARDS ||--o{ AUTH_CHALLENGES : authenticates
    AUTH_SESSIONS o|--o{ AUTH_CHALLENGES : binds_transaction
    EQUIPMENT_CATEGORIES ||--o{ EQUIPMENT : classifies
    STUDENTS ||--o{ BORROW_REQUESTS : requests
    SMART_CARDS ||--o{ BORROW_REQUESTS : authorizes
    EQUIPMENT ||--o{ BORROW_REQUESTS : requested_item
    AUTH_CHALLENGES ||--o| BORROW_REQUESTS : one_effect
    ADMIN_USERS o|--o{ BORROW_REQUESTS : decides
    BORROW_REQUESTS ||--o| BORROW_RECORDS : fulfilled_once
    STUDENTS ||--o{ BORROW_RECORDS : borrows
    EQUIPMENT ||--o{ BORROW_RECORDS : borrow_history
    AUTH_CHALLENGES ||--o| BORROW_RECORDS : handover_proof
    ADMIN_USERS ||--o{ BORROW_RECORDS : delivers
    ADMIN_USERS o|--o{ BORROW_RECORDS : receives
    BORROW_RECORDS ||--o{ RETURN_REQUESTS : returns_history
    AUTH_CHALLENGES o|--o| RETURN_REQUESTS : request_proof
    AUTH_CHALLENGES o|--o| RETURN_REQUESTS : confirmation_proof
    ADMIN_USERS o|--o{ RETURN_REQUESTS : inspects
    BORROW_RECORDS ||--o{ VIOLATIONS : incurs
    ADMIN_USERS ||--o{ VIOLATIONS : records
    STUDENTS {
        varchar id PK
        varchar student_code UK
        longblob photo
        bigint profile_version
        varchar status
    }
    SMART_CARDS {
        varchar id PK
        varchar card_id UK
        varchar student_id FK
        varchar public_key_fingerprint UK
        longblob public_key
        varchar live_student_id UK
        varchar status
    }
    AUTH_SESSIONS {
        varchar id PK
        varchar token_hash UK
        varchar card_id FK
        datetime expires_at
        datetime revoked_at
    }
    AUTH_CHALLENGES {
        varchar id PK
        varchar card_id FK
        varchar session_id FK
        longblob challenge
        varchar purpose
        varchar transaction_context
        varchar payload_hash
        varchar status
    }
    CARD_ISSUANCE_SESSIONS {
        varchar id PK
        varchar card_id FK
        varchar student_id FK
        varchar initiated_by FK
        longblob profile_tlv
        longblob photo
    }
    BORROW_RECORDS {
        varchar id PK
        varchar request_id FK,UK
        varchar student_id FK
        varchar equipment_id FK
        varchar handover_authorization_id FK
        datetime returned_at
        varchar live_equipment_id UK
    }
    VIOLATIONS {
        varchar id PK
        varchar borrow_id FK
        varchar violation_type
        decimal compensation_fee
        decimal applied_rate
        varchar payment_status
    }
    CARD_DAILY_SEQUENCES {
        date sequence_date PK
        int last_sequence
    }
    SYSTEM_SETTINGS {
        varchar setting_key PK
        varchar setting_value
    }
    AUTH_LOGIN_LIMITS {
        varchar bucket_key PK
        int attempts
        datetime window_start
    }
    AUDIT_LOGS {
        varchar id PK
        varchar actor_type
        varchar actor_id
        varchar action
        varchar result
        varchar request_id
    }
```

Các quan hệ actor đa hình của session/audit được kiểm tra ở service, không vẽ thành FK giả. Một borrow chỉ có một record, nhưng có thể có nhiều return request trong lịch sử; tối đa một PENDING. Mỗi borrow có thể đồng thời OVERDUE và DAMAGED hoặc LOST; API không ghi cả DAMAGED và LOST cho cùng tổn thất. Danh sách đầy đủ cột/FK nằm trong Flyway, không dùng sơ đồ để thay migration.
