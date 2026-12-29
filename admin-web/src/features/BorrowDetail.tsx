import {
  Alert,
  Descriptions,
  Drawer,
  Space,
  Spin,
  Table,
  Typography,
} from "antd";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { api } from "../api/client";
import type { BorrowDetail as Detail } from "../api/types";
import { date, Failure, money, Photo, Status } from "../components/common";
const reasons: Record<string, string> = {
  STUDENT_NOT_ACTIVE: "Sinh viên đang bị khóa quyền.",
  BORROW_LIMIT_EXCEEDED: "Đã đạt giới hạn số thiết bị mượn / giữ chỗ.",
  OVERDUE_EQUIPMENT: "Có thiết bị chưa trả đã quá hạn.",
  UNPAID_COMPENSATION: "Có khoản bồi thường chưa thanh toán.",
  EQUIPMENT_UNAVAILABLE: "Thiết bị không còn khả dụng cho yêu cầu này.",
  INVALID_BORROW_PERIOD: "Thời hạn mượn không còn hợp lệ.",
  CARD_NOT_ACTIVE: "Thẻ không còn hoạt động hoặc đã hết hạn.",
  RESERVATION_EXPIRED: "Thời hạn giữ chỗ đã hết.",
};
export default function BorrowDetail({
  id,
  onClose,
}: {
  id: string;
  onClose: () => void;
}) {
  const q = useQuery({
    queryKey: ["borrow-detail", id],
    queryFn: () => api<Detail>(`/admin/views/borrow-requests/${id}`),
    refetchInterval: 10000,
  });
  const d = q.data,
    r = d?.borrow;
  return (
    <Drawer open title="Chi tiết yêu cầu mượn" size="large" onClose={onClose}>
      {q.isPending && <Spin />}
      {q.error && <Failure error={q.error} retry={() => q.refetch()} />}{" "}
      {d && r && (
        <Space orientation="vertical" style={{ width: "100%" }} size="large">
          <Space>
            <Photo studentId={r.student.id} />
            <Typography.Text strong>
              {r.student.studentCode} · {r.student.fullName}
            </Typography.Text>
          </Space>
          <Descriptions
            bordered
            column={1}
            items={[
              { key: "request", label: "Mã yêu cầu", children: r.request.id },
              { key: "card", label: "Card ID", children: d.card.cardId },
              {
                key: "cardstate",
                label: "Trạng thái thẻ Backend",
                children: <Status value={d.card.status} />,
              },
              {
                key: "equip",
                label: "Thiết bị",
                children: `${r.equipment.equipmentCode} · ${r.equipment.name}`,
              },
              {
                key: "state",
                label: "Trạng thái thiết bị",
                children: <Status value={r.equipment.status} />,
              },
              {
                key: "condition",
                label: "Tình trạng trước bàn giao",
                children: <Status value={r.equipment.physicalCondition} />,
              },
              { key: "reason", label: "Lý do", children: r.request.reason },
              {
                key: "from",
                label: "Dự kiến mượn",
                children: date(r.request.expectedBorrowAt),
              },
              {
                key: "due",
                label: "Hạn trả",
                children: date(r.request.expectedReturnAt),
              },
              {
                key: "ttl",
                label: "Hết giữ chỗ",
                children: date(r.request.reservationExpiresAt),
              },
              {
                key: "reject",
                label: "Lý do từ chối",
                children: r.request.rejectionReason ?? "—",
              },
            ]}
          />
          <Alert
            type={d.eligibility.eligible ? "success" : "warning"}
            showIcon
            title={
              d.eligibility.eligible
                ? "Đáp ứng điều kiện hiện tại"
                : "Chưa đáp ứng điều kiện hiện tại"
            }
            description={
              <Space orientation="vertical">
                <Typography.Text>
                  Đang mượn {d.eligibility.currentlyBorrowed} · giữ chỗ khác{" "}
                  {d.eligibility.reserved} · giới hạn {d.eligibility.maximum}
                </Typography.Text>
                {d.eligibility.reasons.map((reason) => (
                  <Typography.Text key={reason}>
                    {reasons[reason] ?? "Cần kiểm tra lại điều kiện nghiệp vụ."}
                  </Typography.Text>
                ))}
                <Typography.Text>
                  Backend vẫn kiểm tra lại toàn bộ điều kiện và proof mới lúc
                  bàn giao.
                </Typography.Text>
              </Space>
            }
          />
          <Typography.Title level={5}>
            Bồi thường chưa thanh toán ({d.unpaidViolations.total})
          </Typography.Title>
          <Table
            rowKey="id"
            size="small"
            pagination={false}
            dataSource={d.unpaidViolations.items}
            columns={[
              { title: "Loại", render: (_, v) => <Status value={v.type} /> },
              { title: "Mô tả", dataIndex: "description" },
              { title: "Phí", render: (_, v) => money(v.compensationFee) },
            ]}
          />
          <Link to={`/violations?studentId=${r.student.id}`} onClick={onClose}>
            Xem toàn bộ vi phạm của sinh viên →
          </Link>
        </Space>
      )}
    </Drawer>
  );
}
