import {
  Alert,
  App,
  Button,
  Checkbox,
  Descriptions,
  Form,
  Input,
  InputNumber,
  Modal,
  Select,
  Typography,
} from "antd";
import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../api/client";
import type {
  BorrowDetail,
  HandoverConfirmation,
  ReturnConfirmation,
} from "../api/types";
import { Failure, Status } from "../components/common";

export interface ProofAction {
  kind: "handover" | "return" | "exception";
  id: string;
  student: string;
  equipment: string;
  status: string;
  canConfirm?: boolean;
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
  const checked = Form.useWatch("physicallyChecked", form) === true;
  const cache = useQueryClient();
  const { message } = App.useApp();
  const handover = action.kind === "handover",
    exceptional = action.kind === "exception";
  const readiness = useQuery({
    queryKey: ["inspection-readiness", action.id],
    queryFn: () =>
      api<BorrowDetail>(`/admin/views/borrow-requests/${action.id}`),
    enabled: handover,
    retry: false,
    refetchInterval: false,
    refetchOnWindowFocus: false,
  });
  const allowed =
    action.canConfirm !== false &&
    (handover
      ? action.status === "APPROVED" &&
        !readiness.isFetching &&
        !readiness.error &&
        readiness.data?.borrow.request.status === "APPROVED" &&
        readiness.data?.eligibility.eligible === true
      : exceptional
        ? !["RETURNED", "LOST"].includes(action.status)
        : action.status === "PENDING");
  const save = async (values: {
    physicallyChecked: boolean;
    note: string;
    condition?: string;
    repairFee?: number;
    exceptionReason?: string;
  }) => {
    if (!allowed || !values.physicallyChecked) return;
    setBusy(true);
    try {
      const path = handover
        ? "/admin/borrow-requests/" + action.id + "/handover"
        : exceptional
          ? "/admin/borrow-records/" + action.id + "/exceptional-return"
          : "/admin/return-requests/" + action.id + "/confirm";
      const body: HandoverConfirmation | ReturnConfirmation = handover
        ? { physicallyChecked: true, note: values.note.trim() }
        : {
            physicallyChecked: true,
            note: values.note.trim(),
            condition: values.condition ?? "GOOD",
            repairFee:
              values.condition === "DAMAGED" ? (values.repairFee ?? 0) : null,
            exceptionReason: exceptional
              ? (values.exceptionReason ?? null)
              : null,
          };
      await api(path, { method: "POST", body });
      await cache.invalidateQueries();
      message.success(
        handover ? "Đã xác nhận bàn giao." : "Đã xác nhận tiếp nhận thiết bị.",
      );
      onClose();
    } catch (error) {
      message.error((error as Error).message);
      await cache.invalidateQueries();
    } finally {
      setBusy(false);
    }
  };
  return (
    <Modal
      open
      width={700}
      title={
        handover
          ? "Xác nhận bàn giao"
          : exceptional
            ? "Tiếp nhận trả ngoại lệ"
            : "Xác nhận trả thiết bị"
      }
      onCancel={onClose}
      footer={null}
    >
      <Descriptions
        bordered
        size="small"
        column={1}
        items={[
          { key: "student", label: "Sinh viên", children: action.student },
          { key: "equipment", label: "Thiết bị", children: action.equipment },
          { key: "request", label: "Mã yêu cầu / phiếu", children: action.id },
          {
            key: "state",
            label: "Trạng thái",
            children: <Status value={action.status} />,
          },
        ]}
      />

      {readiness.error && (
        <Failure error={readiness.error} retry={() => readiness.refetch()} />
      )}
      {handover && readiness.isFetching && (
        <Typography.Text type="secondary">Đang kiểm tra điều kiện…</Typography.Text>
      )}
      {!allowed && !readiness.isFetching && (
        <Alert
          type="warning"
          title="Trạng thái hiện tại chưa cho phép xác nhận. Hãy tải lại danh sách."
        />
      )}
      <Form
        form={form}
        layout="vertical"
        initialValues={{
          condition: "GOOD",
          repairFee: 0,
          physicallyChecked: false,
        }}
        onFinish={save}
        style={{ marginTop: 20 }}
      >
        {!handover && (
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
          </>
        )}
        <Form.Item
          label="Ghi chú kiểm tra tình trạng thiết bị"
          name="note"
          rules={[
            {
              required: true,
              whitespace: true,
              message: "Vui lòng ghi chú kết quả kiểm tra thực tế.",
            },
            { max: 1000, message: "Tối đa 1000 ký tự." },
          ]}
        >
          <Input.TextArea maxLength={1000} rows={3} />
        </Form.Item>
        {exceptional && (
          <Form.Item
            label="Lý do và kết quả xác minh danh tính"
            name="exceptionReason"
            rules={[
              {
                required: true,
                min: 10,
                max: 1000,
                message: "Ghi lý do từ 10 đến 1000 ký tự.",
              },
            ]}
          >
            <Input.TextArea rows={3} maxLength={1000} />
          </Form.Item>
        )}

        <Form.Item
          name="physicallyChecked"
          valuePropName="checked"
          rules={[
            {
              validator: (_, value) =>
                value === true
                  ? Promise.resolve()
                  : Promise.reject(
                      new Error("Cần xác nhận đã kiểm tra thực tế."),
                    ),
            },
          ]}
          style={{ marginTop: 16 }}
        >
          <Checkbox>
            Tôi đã kiểm tra thực tế và xác nhận thông tin giao dịch
          </Checkbox>
        </Form.Item>
        <div className="modal-actions">
          <Button onClick={onClose}>Hủy</Button>
          <Button
            htmlType="submit"
            type="primary"
            loading={busy}
            disabled={!checked || !allowed || busy}
          >
            Xác nhận đã kiểm tra thực tế
          </Button>
        </div>
      </Form>
    </Modal>
  );
}
