import {
  Alert,
  App,
  Button,
  Card,
  Form,
  InputNumber,
  Space,
  Typography,
} from "antd";
import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../api/client";
import type { Setting } from "../api/types";
import { Failure } from "../components/common";
const policies: Record<
  string,
  { label: string; max: number; decimal?: boolean }
> = {
  max_borrowed: { label: "Số thiết bị tối đa mỗi sinh viên", max: 100 },
  max_borrow_days: { label: "Thời hạn mượn tối đa (ngày)", max: 365 },
  reservation_minutes: { label: "Thời hạn giữ chỗ (phút)", max: 1440 },
  challenge_seconds: { label: "Thời hạn challenge (giây)", max: 600 },
  session_minutes: { label: "Thời hạn phiên mới (phút)", max: 10080 },
  issuance_minutes: { label: "Thời hạn phát hành (phút)", max: 1440 },
  card_valid_days: { label: "Thời hạn thẻ mới (ngày)", max: 3650 },
  login_attempts: { label: "Số lần thử đăng nhập Admin", max: 100 },
  login_window_minutes: { label: "Cửa sổ giới hạn đăng nhập (phút)", max: 60 },
  overdue_daily_fee: {
    label: "Phí quá hạn mỗi ngày (VND)",
    max: 1000000,
    decimal: true,
  },
  loss_multiplier: {
    label: "Hệ số bồi thường mất thiết bị",
    max: 1000000,
    decimal: true,
  },
};
function Policy({ setting }: { setting: Setting }) {
  const [busy, setBusy] = useState(false);
  const { message, modal } = App.useApp();
  const cache = useQueryClient();
  const config = policies[setting.key];
  if (!config) return null;
  return (
    <Card size="small">
      <Form
        layout="inline"
        initialValues={{ value: Number(setting.value) }}
        onFinish={(values) =>
          modal.confirm({
            title: "Cập nhật chính sách hệ thống?",
            content: config.label,
            onOk: async () => {
              setBusy(true);
              try {
                await api(`/admin/settings/${setting.key}`, {
                  method: "PUT",
                  body: { value: String(values.value) },
                });
                cache.invalidateQueries({ queryKey: ["settings"] });
                message.success("Đã cập nhật chính sách.");
              } catch (e) {
                message.error((e as Error).message);
              } finally {
                setBusy(false);
              }
            },
            okText: "Cập nhật",
            cancelText: "Hủy",
          })
        }
      >
        <Form.Item style={{ minWidth: 340 }}>
          <Typography.Text strong>{config.label}</Typography.Text>
        </Form.Item>
        <Form.Item
          name="value"
          rules={[{ required: true, message: "Vui lòng nhập giá trị." }]}
        >
          <InputNumber
            aria-label={config.label}
            min={config.decimal ? 0 : 1}
            max={config.max}
            precision={config.decimal ? 2 : 0}
          />
        </Form.Item>
        <Button htmlType="submit" loading={busy}>
          Lưu
        </Button>
      </Form>
    </Card>
  );
}
export default function Settings() {
  const q = useQuery({
    queryKey: ["settings"],
    queryFn: () => api<Setting[]>("/admin/settings"),
  });
  return (
    <>
      <div className="page-intro">
        <Typography.Title level={2}>Cài đặt hệ thống</Typography.Title>
      </div>
      <Alert
        type="info"
        showIcon
        title="Chính sách được Backend hỗ trợ"
        description="Thay đổi có audit. Thời hạn phiên/thẻ áp dụng khi cấp mới; không tự gia hạn phiên hoặc thay đổi PIN thẻ đã phát hành."
        style={{ marginBottom: 20 }}
      />
      {q.error ? (
        <Failure error={q.error} retry={() => q.refetch()} />
      ) : (
        <Space orientation="vertical" style={{ width: "100%" }}>
          {q.data?.map((s) => (
            <Policy key={`${s.key}-${s.value}`} setting={s} />
          ))}
        </Space>
      )}
    </>
  );
}
