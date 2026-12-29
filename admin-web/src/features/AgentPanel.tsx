import {
  Alert,
  App,
  Badge,
  Button,
  Card,
  Descriptions,
  Drawer,
  Input,
  Select,
  Space,
  Table,
  Typography,
} from "antd";
import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../api/client";
import type { Agent, Job, Pairing, Card as SmartCard } from "../api/types";
import { date, Failure, labels, Status } from "../components/common";
export const useAgents = () =>
  useQuery({
    queryKey: ["agents"],
    queryFn: () => api<Agent[]>("/admin/card-agents"),
    refetchInterval: 3000,
  });
export function useJob(id?: string) {
  return useQuery({
    queryKey: ["job", id],
    queryFn: () => api<Job>(`/admin/card-agents/jobs/${id}`),
    enabled: !!id,
    refetchInterval: (q) =>
      q.state.data &&
      ["SUCCEEDED", "FAILED", "EXPIRED"].includes(q.state.data.status)
        ? false
        : 1500,
  });
}
export function JobStatus({ job }: { job?: Job }) {
  if (!job) return null;
  let chip: string | undefined;
  try {
    chip = JSON.parse(job.resultJson ?? "{}").chipStatus;
  } catch {
    /* typed response is optional before completion */
  }
  const bytes = chip?.match(/../g)?.map((v) => parseInt(v, 16));
  return (
    <Card size="small" title="Kết quả đọc / thao tác trực tiếp">
      <Space orientation="vertical">
        <Space>
          <Status value={job.status} />
          <Typography.Text>{labels[job.stage] ?? job.stage}</Typography.Text>
        </Space>
        <Typography.Text copyable>{job.id}</Typography.Text>
        {job.cardLabel && (
          <Typography.Text>Card ID: {job.cardLabel}</Typography.Text>
        )}
        {bytes && (
          <Alert
            type={bytes[2] === 0 ? "error" : "info"}
            title={`Chip: ${["Chưa phát hành", "Đang ghi", "Hoạt động", "Khóa vật lý"][bytes[0]] ?? "Không xác định"} • PIN còn ${bytes[2]} lần thử`}
            description={
              bytes[1] === 1
                ? "Bắt buộc đổi PIN lần đầu. Chưa cho phép đọc dữ liệu hoặc đăng nhập Backend."
                : "Trạng thái là kết quả đọc ở tác vụ này; hãy đọc lại nếu vừa đổi thẻ."
            }
          />
        )}
        <Typography.Text type="secondary">
          Thời hạn tác vụ: {date(job.expiresAt)}. Trạng thái chip chỉ được hiển
          thị khi Agent đã đọc trực tiếp.
        </Typography.Text>
      </Space>
    </Card>
  );
}
export function AgentSelection({
  agentId,
  reader,
  onChange,
}: {
  agentId?: string;
  reader?: string;
  onChange: (agentId: string, reader: string) => void;
}) {
  const agents = useAgents();
  return (
    <Space wrap>
      <Select
        aria-label="Máy Card Agent"
        placeholder="Chọn Agent đã kết nối"
        style={{ minWidth: 240 }}
        value={agentId}
        loading={agents.isPending}
        options={agents.data
          ?.filter((a) => a.connected)
          .map((a) => ({ value: a.id, label: `Agent ${a.id.slice(0, 8)}` }))}
        onChange={(value) => onChange(value, "")}
      />
      <Select
        aria-label="Reader"
        placeholder="Chọn reader có thẻ"
        style={{ minWidth: 300 }}
        value={reader || undefined}
        options={agents.data
          ?.find((a) => a.id === agentId)
          ?.readers.map((r) => ({
            value: r.name,
            label: `${r.name} · ${r.present ? "Có thẻ" : "Chưa có thẻ"}`,
            disabled: !r.present,
          }))}
        onChange={(value) => onChange(agentId!, value)}
      />
    </Space>
  );
}
export default function AgentPanel({
  open,
  onClose,
  card,
}: {
  open: boolean;
  onClose: () => void;
  card?: SmartCard;
}) {
  const agents = useAgents();
  const [paired, setPaired] = useState<Pairing>();
  const [agent, setAgent] = useState<string>();
  const [reader, setReader] = useState("");
  const [jobId, setJobId] = useState<string>();
  const [busy, setBusy] = useState(false);
  const job = useJob(jobId);
  const { message, modal } = App.useApp();
  const cache = useQueryClient();
  const run = async (operation: string) => {
    if (!agent || !reader) return;
    setBusy(true);
    try {
      const result = await api<Job>(`/admin/card-agents/${agent}/jobs`, {
        method: "POST",
        body: {
          operation,
          reader,
          targetId: operation === "INSPECT" ? null : card?.id,
          requestId: crypto.randomUUID(),
        },
      });
      setJobId(result.id);
    } catch (e) {
      message.error((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  const confirm = (operation: string, title: string) =>
    modal.confirm({
      title,
      content:
        "Thao tác này thực hiện trên chip đang kết nối. Trạng thái Backend được quản lý riêng. Không có chức năng reset PIN.",
      onOk: () => run(operation),
      okText: "Thực hiện",
      cancelText: "Hủy",
    });
  return (
    <Drawer
      destroyOnHidden
      open={open}
      onClose={onClose}
      title="Card Agent và reader"
      size="large"
    >
      <Space orientation="vertical" style={{ width: "100%" }} size="large">
        <Alert
          type="info"
          showIcon
          title="Agent kết nối ra Backend bằng polling"
          description="Không cần mở cổng localhost trong trình duyệt. Mỗi Agent gắn với phiên Admin hiện tại, tối đa 30 phút. Đăng xuất sẽ thu hồi quyền."
        />
        <Button
          onClick={async () => {
            try {
              setPaired(
                await api<Pairing>("/admin/card-agents/pairings", {
                  method: "POST",
                  body: {},
                }),
              );
              cache.invalidateQueries({ queryKey: ["agents"] });
            } catch (e) {
              message.error((e as Error).message);
            }
          }}
        >
          Tạo mã ghép đôi một lần
        </Button>
        {paired && (
          <Card
            size="small"
            title="Nhập mã tại terminal Card Agent trong 2 phút"
          >
            <Input.Password
              value={paired.code}
              readOnly
              aria-label="Mã ghép đôi Agent"
            />
            <Typography.Text type="secondary">
              Hết hạn: {date(paired.expiresAt)}. Không chia sẻ mã hoặc đưa mã
              vào URL.
            </Typography.Text>
          </Card>
        )}
        {agents.error && <Failure error={agents.error} />}
        <Table
          size="small"
          rowKey="id"
          dataSource={agents.data ?? []}
          pagination={false}
          columns={[
            {
              title: "Agent",
              render: (_, a) => (
                <Typography.Text>{a.id.slice(0, 8)}</Typography.Text>
              ),
            },
            {
              title: "Kết nối",
              render: (_, a) => (
                <Badge
                  status={a.connected ? "success" : "default"}
                  text={a.connected ? "Đang kết nối" : "Ngoại tuyến"}
                />
              ),
            },
            { title: "Lần cuối", render: (_, a) => date(a.lastSeenAt) },
          ]}
        />
        <AgentSelection
          agentId={agent}
          reader={reader}
          onChange={(a, r) => {
            setAgent(a);
            setReader(r);
          }}
        />
        <Space wrap>
          <Button
            disabled={!agent || !reader || busy}
            onClick={() => run("INSPECT")}
          >
            Đọc trạng thái thẻ
          </Button>
          {card && (
            <>
              <Button
                disabled={!agent || !reader || busy}
                onClick={() => confirm("LOCK_CHIP", "Khóa chip vật lý?")}
              >
                Khóa chip
              </Button>
              <Button
                disabled={!agent || !reader || busy}
                onClick={() => confirm("UNLOCK_CHIP", "Mở khóa chip vật lý?")}
              >
                Mở khóa chip
              </Button>
              <Button
                disabled={!agent || !reader || busy || card.status !== "ACTIVE"}
                onClick={() =>
                  confirm("SYNC_PROFILE", "Đồng bộ hồ sơ và ảnh xuống chip?")
                }
              >
                Đồng bộ hồ sơ
              </Button>
            </>
          )}
        </Space>
        {card && (
          <Alert
            type="warning"
            title={`Thẻ được chọn: ${card.cardId}`}
            description="Đồng bộ yêu cầu sinh viên nhập PIN riêng tại terminal Agent. Không nhập PIN trên Website. Nếu hồ sơ đã ghi nhưng mất ACK, thực hiện đồng bộ có chủ thẻ lại; không tự đánh dấu đã đồng bộ."
          />
        )}
        {job.error && <Failure error={job.error} />}
        <JobStatus job={job.data} />
      </Space>
    </Drawer>
  );
}
