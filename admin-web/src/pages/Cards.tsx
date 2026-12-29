import {
  Alert,
  App,
  Button,
  Card,
  Descriptions,
  Drawer,
  Form,
  Input,
  Modal,
  Space,
  Table,
  Typography,
} from "antd";
import { useState } from "react";
import { api } from "../api/client";
import type { CardRow, Card as SmartCard, Issuance } from "../api/types";
import { useRows } from "../hooks/useRows";
import { ListToolbar } from "../components/ListToolbar";
import {
  date,
  empty,
  Failure,
  Status,
  StudentName,
} from "../components/common";
import ActionDialog, { type ActionSpec } from "../features/ActionDialog";
import AgentPanel from "../features/AgentPanel";
import IssuanceWizard from "../features/IssuanceWizard";
export default function Cards() {
  const q = useRows<CardRow>("cards");
  const [action, setAction] = useState<ActionSpec>();
  const [agentCard, setAgentCard] = useState<SmartCard>();
  const [detail, setDetail] = useState<CardRow>();
  const [recover, setRecover] = useState(false);
  const [issuance, setIssuance] = useState<Issuance>();
  const { message } = App.useApp();
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>Quản lý Smart Card</Typography.Title>
          <Typography.Text type="secondary">
            Phát hành từ hồ sơ sinh viên. Cấp lại: thu hồi thẻ cũ rồi phát hành
            thẻ mới.
          </Typography.Text>
        </div>
        <Button onClick={() => setRecover(true)}>Mở lại phiên phát hành</Button>
      </div>
      <Alert
        type="info"
        showIcon
        title="Trạng thái Backend, khóa chip và khóa PIN là ba trạng thái riêng"
        description="Danh sách lấy trạng thái Backend. Dùng Card Agent đọc chip trực tiếp để biết khóa vật lý, số lần thử PIN và yêu cầu đổi PIN. Admin không được đọc hoặc reset PIN."
        style={{ marginBottom: 20 }}
      />
      <Card>
        <ListToolbar
          search={q.filters.search}
          status={q.filters.status}
          statuses={[
            "ISSUING",
            "ISSUED_PENDING_VERIFICATION",
            "ACTIVE",
            "LOCKED",
            "REVOKED",
            "EXPIRED",
            "ISSUE_FAILED",
          ]}
          onChange={q.update}
          onReload={() => q.refetch()}
        />
        {q.error && <Failure error={q.error} />}
        <Table<CardRow>
          rowKey={(r) => r.card.id}
          loading={q.isPending}
          dataSource={q.data?.items}
          locale={{ emptyText: empty }}
          scroll={{ x: 1250 }}
          pagination={{
            current: q.page + 1,
            total: q.data?.total,
            pageSize: q.size,
            onChange: (page) => q.update({ page: page - 1 }),
          }}
          columns={[
            {
              title: "Card ID",
              render: (_, r) => (
                <Typography.Text strong>{r.card.cardId}</Typography.Text>
              ),
            },
            {
              title: "Sinh viên",
              render: (_, r) => (
                <StudentName
                  code={r.student.studentCode}
                  name={r.student.fullName}
                />
              ),
            },
            { title: "Phát hành", render: (_, r) => date(r.issuedAt) },
            {
              title: "Backend",
              render: (_, r) => <Status value={r.card.status} />,
            },
            {
              title: "Hồ sơ",
              render: (_, r) => (
                <Space orientation="vertical" size={0}>
                  <Typography.Text>
                    Chip v{r.card.syncedProfileVersion} / hồ sơ v
                    {r.student.profileVersion}
                  </Typography.Text>
                  {r.card.profileSyncRequired && (
                    <Typography.Text type="warning">
                      Cần đồng bộ
                    </Typography.Text>
                  )}
                </Space>
              ),
            },
            {
              title: "Thao tác",
              width: 300,
              render: (_, r) => (
                <Space wrap>
                  <Button size="small" onClick={() => setDetail(r)}>
                    Chi tiết
                  </Button>
                  <Button size="small" onClick={() => setAgentCard(r.card)}>
                    Thao tác chip
                  </Button>
                  {["ACTIVE", "ISSUED_PENDING_VERIFICATION"].includes(
                    r.card.status,
                  ) && (
                    <Button
                      size="small"
                      onClick={() =>
                        setAction({
                          title: "Khóa thẻ trên Backend?",
                          path: `/admin/cards/${r.card.id}/lock`,
                          reason: true,
                        })
                      }
                    >
                      Khóa Backend
                    </Button>
                  )}
                  {r.card.status === "LOCKED" && (
                    <Button
                      size="small"
                      onClick={() =>
                        setAction({
                          title: "Mở khóa Backend?",
                          path: `/admin/cards/${r.card.id}/unlock`,
                        })
                      }
                    >
                      Mở Backend
                    </Button>
                  )}
                  {r.card.status !== "REVOKED" && (
                    <Button
                      size="small"
                      danger
                      onClick={() =>
                        setAction({
                          title: "Thu hồi thẻ vĩnh viễn?",
                          description:
                            "Thẻ bị thu hồi không thể khôi phục. Lịch sử sinh viên được giữ nguyên. Để cấp lại, phát hành thẻ mới từ hồ sơ sau khi thu hồi.",
                          path: `/admin/cards/${r.card.id}/revoke`,
                          reason: true,
                        })
                      }
                    >
                      Thu hồi / cấp lại
                    </Button>
                  )}
                </Space>
              ),
            },
          ]}
        />
      </Card>
      {action && (
        <ActionDialog action={action} onClose={() => setAction(undefined)} />
      )}{" "}
      {agentCard && (
        <AgentPanel
          open
          card={agentCard}
          onClose={() => setAgentCard(undefined)}
        />
      )}{" "}
      {detail && (
        <Drawer
          open
          size="large"
          onClose={() => setDetail(undefined)}
          title={detail.card.cardId}
        >
          <Descriptions
            bordered
            column={1}
            items={[
              {
                key: "student",
                label: "Sinh viên",
                children: detail.student.fullName,
              },
              {
                key: "status",
                label: "Backend",
                children: <Status value={detail.card.status} />,
              },
              {
                key: "chip",
                label: "Chip",
                children: "Chưa đọc trực tiếp — không suy đoán từ Database",
              },
              {
                key: "aid",
                label: "Applet AID",
                children: detail.card.appletAid,
              },
              {
                key: "fp",
                label: "Public Key fingerprint",
                children: (
                  <Typography.Text copyable>
                    {detail.card.publicKeyFingerprint ?? "Chưa đăng ký"}
                  </Typography.Text>
                ),
              },
              {
                key: "expiry",
                label: "Hết hạn",
                children: date(detail.card.expiredAt),
              },
            ]}
          />
        </Drawer>
      )}
      {recover && (
        <Modal
          open
          title="Mở phiên phát hành hiện có"
          onCancel={() => setRecover(false)}
          footer={null}
        >
          <Form
            layout="vertical"
            onFinish={async (values) => {
              try {
                setIssuance(
                  await api<Issuance>(
                    `/admin/cards/issuances/${encodeURIComponent(values.id)}`,
                  ),
                );
                setRecover(false);
              } catch (e) {
                message.error((e as Error).message);
              }
            }}
          >
            <Form.Item
              name="id"
              label="Mã phiên phát hành"
              rules={[
                { required: true, message: "Vui lòng nhập mã phiên." },
                {
                  pattern: /^[a-f0-9-]{36}$/,
                  message: "Mã phiên UUID không hợp lệ.",
                },
              ]}
            >
              <Input />
            </Form.Item>
            <Button htmlType="submit" type="primary">
              Mở phiên để đối soát
            </Button>
          </Form>
        </Modal>
      )}
      {issuance && (
        <IssuanceWizard
          student={issuance.student}
          initial={issuance}
          onClose={() => setIssuance(undefined)}
        />
      )}
    </>
  );
}
