import { Alert, Avatar, Button, Empty, Space, Tag, Typography } from "antd";
import { useEffect, useState } from "react";
import { api } from "../api/client";
export const labels: Record<string, string> = {
  ACTIVE: "Đang hoạt động",
  BLOCKED: "Bị khóa quyền",
  LOCKED: "Backend đã khóa",
  ISSUING: "Đang phát hành",
  ISSUED_PENDING_VERIFICATION: "Chờ xác thực lần đầu",
  REVOKED: "Đã thu hồi",
  EXPIRED: "Hết hạn",
  ISSUE_FAILED: "Phát hành thất bại",
  AVAILABLE: "Khả dụng",
  RESERVED: "Đã giữ chỗ",
  BORROWED: "Đang mượn",
  MAINTENANCE: "Bảo trì",
  RETIRED: "Ngừng sử dụng",
  LOST: "Bị mất",
  GOOD: "Tốt",
  DAMAGED: "Hư hỏng",
  PENDING: "Chờ xử lý",
  APPROVED: "Đã duyệt / chờ bàn giao",
  REJECTED: "Từ chối",
  FULFILLED: "Đã bàn giao",
  CANCELLED: "Đã hủy",
  RETURNED: "Đã trả",
  COMPLETED: "Hoàn tất",
  CONFIRMED: "Đã xác nhận",
  UNPAID: "Chưa thanh toán",
  PAID: "Đã thanh toán",
  RESOLVED: "Đã xử lý",
  OVERDUE: "Quá hạn",
  SUCCESS: "Thành công",
  FAILURE: "Thất bại",
  QUEUED: "Chờ Agent",
  RUNNING: "Đang xử lý",
  SUCCEEDED: "Thành công",
  FAILED: "Thất bại",
  CLAIMED: "Agent đã nhận",
  INITIALIZED: "Đã khởi tạo thẻ",
  PROFILE_WRITTEN: "Đã ghi hồ sơ",
  PHOTO_WRITTEN: "Đã ghi ảnh",
  WAITING_FOR_HOLDER_PIN: "Chờ sinh viên nhập PIN tại Agent",
  PARTIAL_ISSUANCE: "Thẻ ghi dở — cần kiểm tra trực tiếp",
  CARD_ALREADY_ISSUED: "Thẻ đã được phát hành",
  CARD_ABSENT: "Chưa đặt thẻ vào reader",
  NO_READER: "Không tìm thấy reader",
  WRONG_APPLET: "Không đúng Applet",
  CARD_MISMATCH: "Thẻ không khớp tác vụ",
  APDU_FAILED: "Lệnh thẻ thất bại",
  CARD_REMOVED: "Mất kết nối thẻ",
  IO_FAILURE: "Lỗi kết nối hoặc tệp cục bộ",
  AGENT_FAILURE: "Agent không hoàn thành tác vụ",
  HOLDER_PIN_REJECTED: "PIN không được chấp nhận",
  FIRST_PIN_CHANGE_REQUIRED: "Cần đổi PIN lần đầu",
};
export function Status({ value }: { value: string | null | undefined }) {
  return (
    <Tag
      color={
        [
          "ACTIVE",
          "AVAILABLE",
          "SUCCEEDED",
          "PAID",
          "COMPLETED",
          "CONFIRMED",
          "RETURNED",
        ].includes(value ?? "")
          ? "green"
          : [
                "FAILED",
                "REVOKED",
                "UNPAID",
                "LOCKED",
                "BLOCKED",
                "LOST",
              ].includes(value ?? "")
            ? "red"
            : "blue"
      }
    >
      {labels[value ?? ""] ?? value ?? "Chưa có"}
    </Tag>
  );
}
export function Failure({
  error,
  retry,
}: {
  error: unknown;
  retry?: () => void;
}) {
  return (
    <Alert
      title="Không tải được dữ liệu"
      description={error instanceof Error ? error.message : "Vui lòng thử lại."}
      type="error"
      showIcon
      action={retry ? <Button onClick={retry}>Thử lại</Button> : undefined}
    />
  );
}
export function Photo({
  studentId,
  version,
}: {
  studentId: string;
  version?: number;
}) {
  const [url, setUrl] = useState<string>();
  useEffect(() => {
    let active = true,
      objectUrl: string | undefined;
    api<Blob>(`/admin/students/${studentId}/photo`, { blob: true })
      .then((blob) => {
        objectUrl = URL.createObjectURL(blob);
        if (active) setUrl(objectUrl);
      })
      .catch(() => {});
    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [studentId, version]);
  return (
    <Avatar shape="square" src={url} size={44}>
      SV
    </Avatar>
  );
}
export function StudentName({ code, name }: { code: string; name: string }) {
  return (
    <Space orientation="vertical" size={0}>
      <Typography.Text strong>{name}</Typography.Text>
      <Typography.Text type="secondary">{code}</Typography.Text>
    </Space>
  );
}
export const date = (value: string | null | undefined) =>
  value
    ? new Intl.DateTimeFormat("vi-VN", {
        dateStyle: "short",
        timeStyle: "short",
      }).format(new Date(value))
    : "—";
export const money = (value: number) =>
  new Intl.NumberFormat("vi-VN", {
    style: "currency",
    currency: "VND",
    maximumFractionDigits: 0,
  }).format(value);
export const empty = <Empty description="Chưa có dữ liệu" />;
