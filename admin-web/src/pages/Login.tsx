import { App, Button, Card, Form, Input, Typography } from "antd";
import { SafetyCertificateOutlined } from "@ant-design/icons";
import { useState } from "react";
import { api, ApiError } from "../api/client";
import type { Session, Actor } from "../api/types";
import { session } from "../security/session";
export default function Login() {
  const [busy, setBusy] = useState(false);
  const { message } = App.useApp();
  const submit = async (values: { username: string; password: string }) => {
    setBusy(true);
    try {
      const result = await api<Session>("/admin/auth/login", {
        method: "POST",
        body: values,
      });
      const actor = await api<Actor>("/auth/me", { token: result.token });
      if (actor.principalType !== "ADMIN" || result.role !== "ROLE_ADMIN")
        throw new ApiError(403, "FORBIDDEN");
      session.set({
        token: result.token,
        username: values.username,
        principalId: actor.principalId,
        expiresAt: result.expiresAt,
      });
    } catch (e) {
      message.error(e instanceof Error ? e.message : "Đăng nhập thất bại.");
    } finally {
      setBusy(false);
    }
  };
  return (
    <main className="login-shell">
      <div className="login-intro">
        <div className="brand-mark">
          <SafetyCertificateOutlined />
        </div>
        <Typography.Title>
          Thiết bị sẵn sàng.
          <br />
          Giao dịch an toàn.
        </Typography.Title>
        <Typography.Paragraph>
          Quản lý mượn trả thiết bị bằng Smart Card.
          <br />
          Dành cho cán bộ quản trị nhà trường.
        </Typography.Paragraph>
      </div>
      <Card className="login-card">
        <Typography.Text type="secondary">CỔNG QUẢN TRỊ</Typography.Text>
        <Typography.Title level={2}>Đăng nhập hệ thống</Typography.Title>
        <Typography.Paragraph type="secondary">
          Sử dụng tài khoản Admin đã được cấp.
        </Typography.Paragraph>
        <Form layout="vertical" onFinish={submit} requiredMark={false}>
          <Form.Item
            name="username"
            label="Tên đăng nhập"
            rules={[
              { required: true, message: "Vui lòng nhập tên đăng nhập." },
              { max: 80, message: "Tối đa 80 ký tự." },
            ]}
          >
            <Input autoComplete="username" size="large" />
          </Form.Item>
          <Form.Item
            name="password"
            label="Mật khẩu"
            rules={[{ required: true, message: "Vui lòng nhập mật khẩu." }]}
          >
            <Input.Password
              autoComplete="current-password"
              size="large"
              maxLength={128}
            />
          </Form.Item>
          <Button
            htmlType="submit"
            type="primary"
            block
            size="large"
            loading={busy}
          >
            Đăng nhập
          </Button>
        </Form>
      </Card>
    </main>
  );
}
