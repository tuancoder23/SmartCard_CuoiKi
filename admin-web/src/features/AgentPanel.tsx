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
import { useEffect, useState } from "react";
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
  const selected = agents.data?.find((a) => a.id === agentId && a.connected);
  useEffect(() => {
    if (!agents.data) return;
    const online = agents.data.filter((a) => a.connected);
    if (!agentId && online.length === 1) {
      const available = online[0].readers.filter((r) => r.present);
      onChange(online[0].id, available.length === 1 ? available[0].name : "");
    } else if (selected && !reader) {
      const available = selected.readers.filter((r) => r.present);
      if (available.length === 1) onChange(selected.id, available[0].name);
    }
  }, [agents.data, agentId, reader, selected, onChange]);
  useEffect(() => {
    if (!agents.data || !agentId) return;
    if (!selected) onChange("", "");
    else if (reader && !selected.readers.some((r) => r.name === reader && r.present))
      onChange(agentId, "");
  }, [agents.data, agentId, reader, selected, onChange]);
  return (
    <Space orientation="vertical" style={{ width: "100%" }}>
      {agents.error && <Failure error={agents.error} />}
      {agents.data && !agents.data.some((a) => a.connected) && (
        <Alert type="warning" showIcon title="Card Agent chưa kết nối"
          description="Agent đã đăng ký: chạy StartAdminSystem.ps1 -AutoStartAgent và chờ kết nối lại. Thiết bị mới hoặc đã bị thu hồi: đăng ký bằng RegisterTrustedAgent.ps1." />
      )}
      {selected && selected.readers.length === 0 && (
        <Alert type="warning" showIcon title="Chưa phát hiện đầu đọc"
          description="Kiểm tra JAVACOS và PC/SC, sau đó chờ heartbeat của Agent cập nhật." />
      )}
      {selected && selected.readers.length > 0 && !selected.readers.some((r) => r.present) && (
        <Alert type="warning" showIcon title="Chưa có thẻ trong reader"
          description="Khởi chạy đúng simulator test hoặc kết nối thẻ. Không cần xóa hay nạp lại thẻ đã phát hành." />
      )}
      <Space wrap>
      <Select
        aria-label="Máy Card Agent"
        placeholder="Chọn Agent đã kết nối"
        style={{ minWidth: 240 }}
        value={agentId}
        loading={agents.isPending}
        options={agents.data
          ?.filter((a) => a.connected)
          .map((a) => ({ value: a.id, label: a.name || `Agent ${a.id.slice(0, 8)}` }))}
        onChange={(value) => onChange(value, "")}
      />
      <Select
        aria-label="Reader"
        placeholder="Chọn reader có thẻ"
        style={{ minWidth: 300 }}
        value={reader || undefined}
        disabled={!selected}
        options={selected?.readers.map((r) => ({
            value: r.name,
            label: `${r.name} · ${r.present ? "Có thẻ" : "Chưa có thẻ"}`,
            disabled: !r.present,
          }))}
        onChange={(value) => onChange(agentId!, value)}
      />
      </Space>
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
  const [pairingNow, setPairingNow] = useState(Date.now);
  const pairingExpired = !!paired && pairingNow >= Date.parse(paired.expiresAt);
  useEffect(() => {
    if (!paired) return;
    setPairingNow(Date.now());
    const timer = setInterval(() => setPairingNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, [paired?.id]);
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
          description="Trusted Agent chỉ đăng ký một lần bằng RegisterTrustedAgent.ps1; các lần sau tự xác thực lại. Job ghi thẻ vẫn cần phiên Admin hợp lệ. Agent online, có reader, có thẻ và Applet sẵn sàng là các trạng thái riêng."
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
              value={pairingExpired ? "" : paired.code}
              readOnly
              disabled={pairingExpired}
              aria-label="Mã ghép đôi Agent"
            />
            <Button
              style={{ marginTop: 12, marginBottom: 8 }}
              disabled={pairingExpired}
              onClick={async () => {
                if (Date.now() >= Date.parse(paired.expiresAt)) {
                  setPairingNow(Date.now());
                  return;
                }
                try {
                  await navigator.clipboard.writeText(paired.code);
                  message.success("Đã sao chép mã ghép đôi 43 ký tự. Dán vào terminal Card Agent.");
                } catch {
                  message.error("Không sao chép được. Bấm biểu tượng con mắt và chọn đủ 43 ký tự trong ô mã; không dùng ID Agent trong bảng.");
                }
              }}
            >
              Sao chép mã ghép đôi
            </Button>
            <Typography.Paragraph type="secondary">
              Mã ghép đôi gồm 43 ký tự. ID Agent 8 ký tự trong bảng bên dưới không phải mã ghép đôi.
            </Typography.Paragraph>
            {pairingExpired && (
              <Alert type="warning" showIcon title="Mã đã hết hạn. Bấm Tạo mã ghép đôi một lần để lấy mã mới." />
            )}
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
              title: "ID Agent",
              render: (_, a) => (
                <Typography.Text>{a.id.slice(0, 8)}</Typography.Text>
              ),
            },
            { title: "Thiết bị", render: (_, a) => <Space orientation="vertical"><Typography.Text>{a.name || "Agent theo phiên"}</Typography.Text><Typography.Text type="secondary">{a.deviceId || "Chưa đăng ký thiết bị"}</Typography.Text></Space> },
            { title: "Đăng ký", render: (_, a) => a.registrationStatus === "REVOKED" ? "Đã thu hồi" : a.registrationStatus === "EXPIRED" ? "Hết hạn — cần đăng ký lại" : a.trusted ? "Đã đăng ký" : "Theo phiên Admin" },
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
            { title: "Reader / thẻ", render: (_, a) => a.readers.length ? a.readers.map((r) => <div key={r.name}>{r.name}: {!r.present ? "Chưa có thẻ" : r.ready ? "Applet UNISSUED — sẵn sàng phát hành" : r.appletStatus ? `Applet: ${r.appletStatus}` : "Có thẻ — Applet chưa kiểm tra"}</div>) : "Chưa có reader đang online" },
            { title: "Quản lý", render: (_, a) => a.trusted && a.registrationStatus !== "REVOKED" && <Button danger onClick={() => modal.confirm({title:"Thu hồi quyền thiết bị này?",content:"Agent sẽ không thể xác thực hoặc nhận job mới. APDU đã thực hiện không thể hoàn tác. Muốn sử dụng lại, đăng ký bằng mã ghép đôi mới.",okText:"Thu hồi",cancelText:"Hủy",onOk:async()=>{try{await api(`/admin/card-agents/${a.id}/revoke`,{method:"POST",body:{}});await cache.invalidateQueries({queryKey:["agents"]});message.success("Đã thu hồi Agent");}catch(e){message.error((e as Error).message);}}})}>Thu hồi</Button> },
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
