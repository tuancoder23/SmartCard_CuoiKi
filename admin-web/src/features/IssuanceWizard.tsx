import {
  Alert,
  App,
  Button,
  Descriptions,
  Modal,
  Space,
  Steps,
  Typography,
} from "antd";
import { useEffect, useRef, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../api/client";
import type { Issuance, Job, Student } from "../api/types";
import { date, Failure, Status } from "../components/common";
import { AgentSelection, JobStatus, useJob, useAgents } from "./AgentPanel";
export default function IssuanceWizard({
  student,
  initial,
  onClose,
}: {
  student: Student;
  initial?: Issuance;
  onClose: () => void;
}) {
  const [agent, setAgent] = useState<string>();
  const [reader, setReader] = useState("");
  const [issuance, setIssuance] = useState<Issuance | undefined>(initial);
  const [jobId, setJobId] = useState<string>();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<unknown>();
  const requestId = useRef(crypto.randomUUID());
  const job = useJob(jobId);
  const agents = useAgents();
  const selected = agents.data?.find((a) => a.id === agent && a.connected);
  const selectedReader = selected?.readers.find((r) => r.name === reader && r.present);
  const cardReady = !!selectedReader && (!selected?.trusted || selectedReader.ready === true);
  const [inspectId, setInspectId] = useState<string>();
  const inspection = useJob(inspectId);
  useEffect(() => {
    if (inspection.data?.status === "SUCCEEDED") cache.invalidateQueries({queryKey:["agents"]});
  }, [inspection.data?.status]);
  const history = useQuery({
    queryKey: ["issuance-jobs", initial?.id],
    queryFn: () =>
      api<Job[]>(`/admin/card-agents/issuances/${initial!.id}/jobs`),
    enabled: !!initial,
    refetchInterval: 5000,
  });
  const priorJob = history.data?.[0];
  const { message, modal } = App.useApp();
  const cache = useQueryClient();
  useEffect(() => {
    if (job.data?.status === "SUCCEEDED" && issuance) {
      api<Issuance>(`/admin/cards/issuances/${issuance.id}`)
        .then(setIssuance)
        .catch(setError);
      cache.invalidateQueries({ queryKey: ["rows"] });
    }
  }, [job.data?.status]);
  const start = async () => {
    setBusy(true);
    setError(undefined);
    try {
      const result = await api<Issuance>("/admin/cards/issuances", {
        method: "POST",
        body: { studentId: student.id },
      });
      setIssuance(result);
      message.success("Backend đã cấp Card ID và chụp snapshot hồ sơ.");
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };
  const run = async (reconcile = false) => {
    if (!agent || !reader || !issuance) return;
    setBusy(true);
    setError(undefined);
    try {
      const result = await api<Job>(`/admin/card-agents/${agent}/jobs`, {
        method: "POST",
        body: {
          operation: reconcile ? "RECONCILE_ISSUANCE" : "ISSUE",
          targetId: issuance.id,
          reader,
          requestId: reconcile ? crypto.randomUUID() : requestId.current,
        },
      });
      setJobId(result.id);
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };
  const done = issuance?.status === "COMPLETED";
  const failed = job.data && ["FAILED", "EXPIRED"].includes(job.data.status);
  const current = done
    ? 5
    : job.data?.stage === "PHOTO_WRITTEN"
      ? 4
      : jobId
        ? 3
        : issuance
          ? 2
          : agent && reader
            ? 1
            : 0;
  return (
    <Modal
      open
      title="Phát hành Smart Card"
      width={1000}
      onCancel={() => {
        if (issuance && !done)
          modal.confirm({
            title: "Đóng cửa sổ phát hành?",
            content: `Phiên ${issuance.id} vẫn tồn tại. Không tự cấp Card ID khác hoặc ghi lại thẻ. Lưu mã phiên để đối soát.`,
            onOk: onClose,
            okText: "Đóng cửa sổ",
            cancelText: "Tiếp tục",
          });
        else onClose();
      }}
      footer={null}
      maskClosable={false}
    >
      <Steps
        current={current}
        size="small"
        items={[
          "Hồ sơ",
          "Reader",
          "Phiên phát hành",
          "Ghi thẻ",
          "Đối soát",
          "Bàn giao",
        ].map((title) => ({ title }))}
      />
      <Space
        orientation="vertical"
        size="large"
        style={{ width: "100%", marginTop: 24 }}
      >
        <Descriptions
          bordered
          size="small"
          column={2}
          items={[
            {
              key: "student",
              label: "Sinh viên",
              children: `${student.studentCode} · ${student.fullName}`,
            },
            {
              key: "photo",
              label: "Ảnh gốc",
              children: student.photoContentType ?? "Chưa có ảnh",
            },
            {
              key: "version",
              label: "Phiên bản hồ sơ",
              children: student.profileVersion,
            },
          ]}
        />
        <Alert
          type="warning"
          showIcon
          title="PIN mặc định khi phát hành / cấp lại: 123456"
          description="Đây là PIN công khai của phạm vi đồ án. Bất kỳ ai giữ thẻ trước khi kích hoạt đều có thể nhập PIN mặc định và đổi PIN. Cần bàn giao trực tiếp, xác minh người nhận và yêu cầu sinh viên đổi ngay. Không tương đương độ an toàn của PIN tạm ngẫu nhiên."
        />
        <AgentSelection
          agentId={agent}
          reader={reader}
          onChange={(a, r) => {
            setAgent(a);
            setReader(r);
          }}
        />
        {selected?.trusted && (
          <>
            <Alert type={cardReady ? "success" : "warning"} showIcon
              title={cardReady ? "Applet UNISSUED đã được kiểm tra — sẵn sàng phát hành" : "Cần kiểm tra Applet trên thẻ trước khi phát hành"}
              description="Kết quả có hiệu lực 60 giây. Giữ nguyên thẻ trong reader. Agent sẽ kiểm tra lại thẻ ngay trước khi ghi. Đọc trạng thái sẽ SELECT Applet và có thể kết thúc phiên xác thực đang có trên thẻ." />
            <Button disabled={!agent || !reader || busy || (!!inspection.data && ["QUEUED","RUNNING"].includes(inspection.data.status))} onClick={async()=>{
              try{const result=await api<Job>(`/admin/card-agents/${agent}/jobs`,{method:"POST",body:{operation:"INSPECT",reader,requestId:crypto.randomUUID()}});setInspectId(result.id);}catch(e){setError(e);}
            }}>Kiểm tra Applet trước phát hành</Button>
            <JobStatus job={inspection.data} />
          </>
        )}
        {!issuance && (
          <Button
            type="primary"
            loading={busy}
            disabled={!student.photoContentType || !agent || !reader || !cardReady}
            onClick={start}
          >
            Tạo phiên phát hành từ Backend
          </Button>
        )}
        {issuance && (
          <>
            <Descriptions
              bordered
              size="small"
              column={2}
              items={[
                {
                  key: "id",
                  label: "Mã phiên",
                  children: (
                    <Typography.Text copyable>{issuance.id}</Typography.Text>
                  ),
                },
                {
                  key: "card",
                  label: "Card ID do Backend cấp",
                  children: issuance.card.cardId,
                },
                {
                  key: "ttl",
                  label: "Thời hạn",
                  children: date(issuance.expiresAt),
                },
                {
                  key: "status",
                  label: "Trạng thái Backend",
                  children: <Status value={issuance.card.status} />,
                },
              ]}
            />
            {!jobId && !done && (!initial || history.data?.length === 0) && (
              <Button
                type="primary"
                loading={busy}
                disabled={!reader || !cardReady}
                onClick={() =>
                  modal.confirm({
                    title: "Ghi vào thẻ chưa phát hành?",
                    content:
                      "Agent sẽ SELECT Applet, kiểm tra UNISSUED, khởi tạo PIN mặc định, ghi snapshot hồ sơ/ảnh và đăng ký khóa công khai. Không tự đổi PIN hộ sinh viên.",
                    onOk: () => run(),
                    okText: "Bắt đầu ghi thẻ",
                    cancelText: "Hủy",
                  })
                }
              >
                Cá nhân hóa thẻ qua Agent
              </Button>
            )}
          </>
        )}
        {!!error && <Failure error={error} />}
        {history.error && <Failure error={history.error} />}
        <JobStatus job={job.data ?? priorJob} />
        {(failed || (initial && !done && !jobId && !!priorJob)) && (
          <>
            <Alert
              type="error"
              title="Chưa xác nhận phát hành thành công"
              description="Giữ nguyên thẻ và phiên. Nếu chip đã finalize và fingerprint đã được ghi nhận, dùng đối soát. Thẻ ISSUING ghi dở cần kiểm tra trực tiếp; không hỗ trợ tự ghi tiếp sau mất phiên RAM."
            />
            <Space>
              <Button loading={busy} onClick={() => run(true)}>
                Đối soát thẻ đã ghi xong
              </Button>
              <Button
                danger
                onClick={() =>
                  modal.confirm({
                    title: "Đánh dấu phiên thất bại?",
                    content:
                      "Chỉ thực hiện sau khi kiểm tra trực tiếp. Không xóa chip và không thu hồi được dữ liệu đã ghi. Giữ thẻ ghi dở ngoài lưu thông.",
                    onOk: async () => {
                      try {
                        await api(
                          `/admin/cards/issuances/${issuance!.id}/fail`,
                          {
                            method: "POST",
                            body: {
                              reason:
                                "Operator inspected incomplete card; quarantined for manual handling",
                            },
                          },
                        );
                        cache.invalidateQueries();
                        onClose();
                      } catch (e) {
                        setError(e);
                      }
                    },
                    okText: "Ghi nhận thất bại",
                    cancelText: "Hủy",
                  })
                }
              >
                Ghi nhận thất bại sau kiểm tra
              </Button>
            </Space>
          </>
        )}
        {done && (
          <Alert
            type="success"
            showIcon
            title="Đã ghi thẻ và đăng ký khóa — chờ xác thực lần đầu"
            description="Bàn giao trực tiếp cho sinh viên. Sinh viên nhập 123456, đổi sang PIN 6 chữ số khác PIN mặc định, rồi nhập lại PIN mới. Backend chỉ chuyển ACTIVE sau khi xác minh chữ ký Challenge–Response thực tế."
          />
        )}
      </Space>
    </Modal>
  );
}
