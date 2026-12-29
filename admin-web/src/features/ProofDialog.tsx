import {
  Alert,
  App,
  Button,
  Form,
  Input,
  InputNumber,
  Modal,
  Select,
  Space,
} from "antd";
import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api, query } from "../api/client";
import type { Proof, ReturnConfirmation } from "../api/types";
import { date, Failure } from "../components/common";
export interface ProofAction {
  kind: "handover" | "return" | "exception";
  id: string;
  student: string;
  equipment: string;
}
export default function ProofDialog({
  action,
  onClose,
}: {
  action: ProofAction;
  onClose: () => void;
}) {
  const [busy, setBusy] = useState(false);
  const [form] = Form.useForm();
  const condition = Form.useWatch("condition", form);
  const cache = useQueryClient();
  const { message } = App.useApp();
  const exceptional = action.kind === "exception";
  const purpose =
    action.kind === "handover" ? "BORROW_HANDOVER" : "RETURN_CONFIRMATION";
  const proofs = useQuery({
    queryKey: ["proofs", purpose, action.id],
    queryFn: () =>
      api<Proof[]>(
        `/admin/transaction-proofs${query({ purpose, targetId: action.id })}`,
      ),
    enabled: !exceptional,
    refetchInterval: 2000,
  });
  const save = async (values: {
    challengeId?: string;
    condition?: string;
    repairFee?: number;
    note?: string;
    exceptionReason?: string;
  }) => {
    setBusy(true);
    try {
      let path: string, body: unknown;
      if (action.kind === "handover") {
        path = `/admin/borrow-requests/${action.id}/handover`;
        body = { challengeId: values.challengeId };
      } else {
        path = exceptional
          ? `/admin/borrow-records/${action.id}/exceptional-return`
          : `/admin/return-requests/${action.id}/confirm`;
        body = {
          challengeId: exceptional ? null : (values.challengeId ?? null),
          condition: values.condition ?? "GOOD",
          repairFee:
            values.condition === "DAMAGED" ? (values.repairFee ?? 0) : null,
          note: values.note ?? "",
          exceptionReason: exceptional
            ? (values.exceptionReason ?? null)
            : null,
        } satisfies ReturnConfirmation;
      }
      await api(path, { method: "POST", body });
      await cache.invalidateQueries();
      message.success(
        action.kind === "handover"
          ? "Đã xác nhận bàn giao."
          : "Đã xác nhận tiếp nhận thiết bị.",
      );
      onClose();
    } catch (e) {
      message.error((e as Error).message);
      proofs.refetch();
      cache.invalidateQueries();
    } finally {
      setBusy(false);
    }
  };
  return (
    <Modal
      open
      width={700}
      title={
        action.kind === "handover"
          ? "Xác nhận bàn giao"
          : exceptional
            ? "Tiếp nhận trả ngoại lệ"
            : "Xác nhận trả thiết bị"
      }
      onCancel={onClose}
      footer={null}
    >
      <p>
        <strong>{action.student}</strong> · {action.equipment}
      </p>
      {exceptional ? (
        <Alert
          type="warning"
          showIcon
          title="Giao dịch ngoại lệ — không có bằng chứng PIN"
          description="Backend chỉ cho phép khi thẻ hoặc quyền sinh viên không còn khả dụng. Cán bộ phải kiểm tra danh tính, ghi rõ lý do và chịu trách nhiệm audit."
        />
      ) : (
        <Alert
          type="info"
          showIcon
          title={
            proofs.data?.length
              ? "Đã có bằng chứng sinh viên — Backend sẽ kiểm tra lại lúc xác nhận"
              : "Đang chờ bằng chứng xác thực mới từ sinh viên"
          }
          description="Sinh viên dùng Host Tool / ứng dụng Giai đoạn 4 để VERIFY PIN và ký đúng challenge. Không dùng chữ ký yêu cầu ban đầu để bàn giao/trả thực tế."
        />
      )}
      {proofs.error && (
        <Failure error={proofs.error} retry={() => proofs.refetch()} />
      )}
      <Form
        form={form}
        layout="vertical"
        initialValues={{ condition: "GOOD", repairFee: 0 }}
        onFinish={save}
        style={{ marginTop: 20 }}
      >
        {!exceptional && (
          <Form.Item
            label="Bằng chứng giao dịch còn hạn"
            name="challengeId"
            rules={[
              {
                required: true,
                message: "Chờ sinh viên hoàn thành xác thực giao dịch.",
              },
            ]}
          >
            <Select
              placeholder="Chọn bằng chứng từ Backend"
              options={proofs.data?.map((p) => ({
                value: p.id,
                label: `${p.id.slice(0, 8)} · hết hạn ${date(p.expiresAt)}`,
              }))}
            />
          </Form.Item>
        )}
        {action.kind !== "handover" && (
          <>
            <Form.Item
              label="Tình trạng thực tế khi tiếp nhận"
              name="condition"
              rules={[{ required: true }]}
            >
              <Select
                options={[
                  { value: "GOOD", label: "Tốt" },
                  { value: "DAMAGED", label: "Hư hỏng" },
                  { value: "LOST", label: "Bị mất" },
                ]}
              />
            </Form.Item>
            {condition === "DAMAGED" && (
              <Form.Item
                label="Chi phí sửa chữa đã xác nhận (VND)"
                name="repairFee"
                rules={[{ required: true }]}
              >
                <InputNumber min={0} max={999999999999.99} precision={2} />
              </Form.Item>
            )}
            <Form.Item
              label="Ghi chú kiểm tra"
              name="note"
              rules={[{ max: 1000, message: "Tối đa 1000 ký tự." }]}
            >
              <Input.TextArea maxLength={1000} />
            </Form.Item>
            {exceptional && (
              <Form.Item
                label="Lý do và kết quả xác minh danh tính"
                name="exceptionReason"
                rules={[
                  { required: true, message: "Vui lòng ghi rõ lý do." },
                  { min: 10, message: "Ít nhất 10 ký tự." },
                  { max: 1000, message: "Tối đa 1000 ký tự." },
                ]}
              >
                <Input.TextArea rows={3} maxLength={1000} />
              </Form.Item>
            )}
            <Alert
              type="info"
              title="Phí chính thức do Backend tính khi tiếp nhận"
              description="Phí quá hạn dựa trên thời điểm nhận thực tế; hư hỏng theo chi phí sửa chữa, mất theo giá trị thay thế và chính sách hiện hành. Xem kết quả tại Vi phạm và bồi thường."
            />
          </>
        )}
        <div className="modal-actions">
          <Button onClick={onClose}>Hủy</Button>
          <Button
            htmlType="submit"
            type="primary"
            loading={busy}
            disabled={!exceptional && !proofs.data?.length}
          >
            Xác nhận đã kiểm tra thực tế
          </Button>
        </div>
      </Form>
    </Modal>
  );
}
