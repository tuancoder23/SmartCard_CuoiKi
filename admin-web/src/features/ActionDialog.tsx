import { App, Button, Form, Input, Modal, Select } from "antd";
import { useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api } from "../api/client";
export interface ActionSpec {
  title: string;
  path: string;
  reason?: boolean;
  state?: boolean;
  description?: string;
  body?: unknown;
}
export default function ActionDialog({
  action,
  onClose,
}: {
  action: ActionSpec;
  onClose: () => void;
}) {
  const [busy, setBusy] = useState(false);
  const { message } = App.useApp();
  const cache = useQueryClient();
  return (
    <Modal open title={action.title} onCancel={onClose} footer={null}>
      <p>
        {action.description ??
          "Xác nhận thực hiện thao tác? Backend sẽ kiểm tra lại điều kiện và trạng thái hiện tại."}
      </p>
      <Form
        layout="vertical"
        onFinish={async (values) => {
          setBusy(true);
          try {
            await api(action.path, {
              method: "POST",
              body:
                action.body ??
                (action.reason
                  ? { reason: values.reason }
                  : action.state
                    ? { status: values.status }
                    : undefined),
            });
            await cache.invalidateQueries();
            message.success("Đã cập nhật trạng thái.");
            onClose();
          } catch (e) {
            message.error((e as Error).message);
            cache.invalidateQueries();
          } finally {
            setBusy(false);
          }
        }}
      >
        {action.reason && (
          <Form.Item
            name="reason"
            label="Lý do"
            rules={[
              { required: true, message: "Vui lòng nhập lý do." },
              { max: 500, message: "Tối đa 500 ký tự." },
            ]}
          >
            <Input.TextArea rows={3} maxLength={500} />
          </Form.Item>
        )}
        {action.state && (
          <Form.Item
            name="status"
            label="Trạng thái thiết bị"
            rules={[{ required: true, message: "Vui lòng chọn trạng thái." }]}
          >
            <Select
              options={[
                { value: "AVAILABLE", label: "Khả dụng" },
                { value: "MAINTENANCE", label: "Bảo trì" },
                { value: "RETIRED", label: "Ngừng sử dụng" },
              ]}
            />
          </Form.Item>
        )}
        <div className="modal-actions">
          <Button onClick={onClose}>Hủy</Button>
          <Button htmlType="submit" type="primary" loading={busy}>
            Xác nhận
          </Button>
        </div>
      </Form>
    </Modal>
  );
}
