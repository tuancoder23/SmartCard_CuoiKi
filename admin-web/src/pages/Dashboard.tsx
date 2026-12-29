import { Card, Col, Row, Statistic, Typography } from "antd";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import {
  PieChart,
  Pie,
  Cell,
  ResponsiveContainer,
  Tooltip,
  Legend,
} from "recharts";
import { api } from "../api/client";
import type { Overview } from "../api/types";
import { Failure, money } from "../components/common";
export default function Dashboard() {
  const q = useQuery({
    queryKey: ["overview"],
    queryFn: () => api<Overview>("/admin/overview"),
    refetchInterval: 15000,
  });
  if (q.error) return <Failure error={q.error} retry={() => q.refetch()} />;
  const d = q.data,
    w = d?.workflow;
  const metrics: [string, number | undefined, string][] = [
    ["Tổng sinh viên", w?.students, "students"],
    ["Sinh viên hoạt động", d?.activeStudents, "students?status=ACTIVE"],
    ["Tổng Smart Card", d?.cards, "cards"],
    ["Thẻ hoạt động", w?.activeCards, "cards?status=ACTIVE"],
    [
      "Thẻ chờ xác thực",
      d?.pendingCards,
      "cards?status=ISSUED_PENDING_VERIFICATION",
    ],
    ["Thẻ Backend khóa", d?.lockedCards, "cards?status=LOCKED"],
    ["Tổng thiết bị", d?.equipment, "equipment"],
    ["Thiết bị khả dụng", w?.available, "equipment?status=AVAILABLE"],
    ["Đang mượn", w?.borrowed, "equipment?status=BORROWED"],
    ["Đang bảo trì", d?.maintenance, "equipment?status=MAINTENANCE"],
    ["Yêu cầu mượn chờ", w?.pendingBorrowRequests, "requests?status=PENDING"],
    ["Yêu cầu trả chờ", w?.pendingReturnRequests, "returns?status=PENDING"],
    ["Phiếu mượn quá hạn", w?.overdue, "history?overdue=true"],
    [
      "Vi phạm chưa thanh toán",
      d?.unpaidViolations,
      "violations?status=UNPAID",
    ],
  ];
  const chart = w
    ? [
        { name: "Khả dụng", value: w.available },
        { name: "Giữ chỗ", value: w.reserved },
        { name: "Đang mượn", value: w.borrowed },
        { name: "Bảo trì", value: d!.maintenance },
      ]
    : [];
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>Tổng quan hoạt động</Typography.Title>
          <Typography.Text type="secondary">
            Dữ liệu hiện tại từ hệ thống • tự cập nhật mỗi 15 giây
          </Typography.Text>
        </div>
        <span className="live-label">● Đang đồng bộ</span>
      </div>
      <Row gutter={[16, 16]}>
        {metrics.map(([title, value, path]) => (
          <Col key={title} xs={24} sm={12} lg={6}>
            <Link to={`/${path}`}>
              <Card loading={q.isPending} className="metric-card">
                <Statistic title={title} value={value ?? 0} />
              </Card>
            </Link>
          </Col>
        ))}
      </Row>
      <Row gutter={[20, 20]} style={{ marginTop: 24 }}>
        <Col xs={24} lg={15}>
          <Card title="Phân bố thiết bị" loading={q.isPending}>
            {chart.some((c) => c.value > 0) ? (
              <ResponsiveContainer width="100%" height={300}>
                <PieChart>
                  <Pie
                    isAnimationActive={false}
                    data={chart}
                    dataKey="value"
                    innerRadius={70}
                    outerRadius={105}
                    paddingAngle={3}
                  >
                    {chart.map((_, i) => (
                      <Cell
                        key={i}
                        fill={["#2563EB", "#60A5FA", "#FBBF24", "#A5B4FC"][i]}
                      />
                    ))}
                  </Pie>
                  <Tooltip />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            ) : (
              <Typography.Paragraph>
                Chưa có thiết bị trong các trạng thái khả dụng, giữ chỗ, mượn
                hoặc bảo trì.
              </Typography.Paragraph>
            )}
          </Card>
        </Col>
        <Col xs={24} lg={9}>
          <Card
            title="Bồi thường cần theo dõi"
            className="compensation-card"
            loading={q.isPending}
          >
            <Typography.Text>Tổng phí chưa thanh toán</Typography.Text>
            <Typography.Title level={2}>
              {money(w?.unpaidCompensation ?? 0)}
            </Typography.Title>
            <Typography.Paragraph type="secondary">
              Phí được Backend ghi nhận theo giao dịch tiếp nhận thực tế.
            </Typography.Paragraph>
            <Link to="/violations?status=UNPAID">
              Xem vi phạm và bồi thường →
            </Link>
          </Card>
        </Col>
      </Row>
    </>
  );
}
