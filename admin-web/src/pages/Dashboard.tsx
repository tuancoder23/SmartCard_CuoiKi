import { Badge, Card, Col, Row, Statistic, Typography } from "antd";
import {
  ArrowRightOutlined,
  CreditCardOutlined,
  SwapOutlined,
  TeamOutlined,
  ToolOutlined,
} from "@ant-design/icons";
import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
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
  const primaryMetrics = [
    {
      title: "Tổng sinh viên",
      value: w?.students,
      path: "students",
      icon: <TeamOutlined />,
    },
    {
      title: "Thẻ hoạt động",
      value: w?.activeCards,
      path: "cards?status=ACTIVE",
      icon: <CreditCardOutlined />,
    },
    {
      title: "Thiết bị khả dụng",
      value: w?.available,
      path: "equipment?status=AVAILABLE",
      icon: <ToolOutlined />,
    },
    {
      title: "Đang mượn",
      value: w?.borrowed,
      path: "equipment?status=BORROWED",
      icon: <SwapOutlined />,
    },
  ];
  const primaryTitles = new Set(primaryMetrics.map((m) => m.title));
  const queue = [
    {
      title: "Yêu cầu mượn chờ",
      value: w?.pendingBorrowRequests,
      path: "requests?status=PENDING",
    },
    {
      title: "Yêu cầu trả chờ",
      value: w?.pendingReturnRequests,
      path: "returns?status=PENDING",
    },
    {
      title: "Phiếu mượn quá hạn",
      value: w?.overdue,
      path: "history?overdue=true",
    },
  ];
  const chartColors = ["#2563EB", "#7C3AED", "#C17B13", "#64748B"];
  const chartTotal = chart.reduce((sum, item) => sum + item.value, 0);
  return (
    <>
      <div className="page-intro">
        <div>
          <span className="page-eyebrow">KHÔNG GIAN QUẢN TRỊ</span>
          <Typography.Title level={1}>Tổng quan hoạt động</Typography.Title>
          <Typography.Text type="secondary">
            Sinh viên, thiết bị và các giao dịch đang diễn ra.
          </Typography.Text>
        </div>
        <Badge
          className="overview-status"
          status={q.isPending ? "processing" : "success"}
          text={
            q.isPending
              ? "Đang tải dữ liệu"
              : `Cập nhật ${new Date(q.dataUpdatedAt).toLocaleTimeString("vi-VN", { hour: "2-digit", minute: "2-digit" })}`
          }
        />
      </div>
      <Row gutter={[16, 16]}>
        {primaryMetrics.map(({ title, value, path, icon }) => (
          <Col key={title} xs={12} sm={12} lg={6}>
            <Link to={`/${path}`} className="metric-link">
              <Card loading={q.isPending} className="metric-card">
                <div className="metric-top">
                  <span className="metric-icon" aria-hidden="true">
                    {icon}
                  </span>
                  <ArrowRightOutlined aria-hidden="true" />
                </div>
                <Statistic title={title} value={value ?? 0} />
              </Card>
            </Link>
          </Col>
        ))}
      </Row>
      <Row gutter={[20, 20]} style={{ marginTop: 24 }}>
        <Col xs={24} xl={15}>
          <Card title="Phân bố thiết bị" loading={q.isPending}>
            {chartTotal > 0 ? (
              <ul
                className="equipment-distribution"
                aria-label="Phân bố theo trạng thái thiết bị"
              >
                {chart.map((item, index) => (
                  <li key={item.name}>
                    <div className="distribution-label">
                      <span>{item.name}</span>
                      <strong>
                        {item.value} <small>thiết bị</small>
                      </strong>
                    </div>
                    <div className="distribution-track" aria-hidden="true">
                      <span
                        style={{
                          width: `${(item.value / chartTotal) * 100}%`,
                          background: chartColors[index],
                        }}
                      />
                    </div>
                  </li>
                ))}
              </ul>
            ) : (
              <Typography.Paragraph>
                Chưa có thiết bị trong các trạng thái khả dụng, giữ chỗ, mượn
                hoặc bảo trì.
              </Typography.Paragraph>
            )}
            <dl
              className="chart-summary"
              aria-label="Số lượng theo trạng thái thiết bị"
            >
              {chart.map((item) => (
                <div key={item.name}>
                  <dt>{item.name}</dt>
                  <dd>{item.value}</dd>
                </div>
              ))}
            </dl>
          </Card>
        </Col>
        <Col xs={24} xl={9}>
          <Card title="Cần xử lý" className="queue-card" loading={q.isPending}>
            <div className="work-queue">
              {queue.map((item) => (
                <Link key={item.path} to={`/${item.path}`}>
                  <span>{item.title}</span>
                  <strong>{item.value ?? 0}</strong>
                  <ArrowRightOutlined aria-hidden="true" />
                </Link>
              ))}
            </div>
          </Card>
          <Card
            title="Bồi thường cần theo dõi"
            className="compensation-card"
            loading={q.isPending}
          >
            <Typography.Text>Tổng phí chưa thanh toán</Typography.Text>
            <Typography.Title level={2}>
              {money(w?.unpaidCompensation ?? 0)}
            </Typography.Title>
            <Link to="/violations?status=UNPAID">
              Xem vi phạm và bồi thường →
            </Link>
          </Card>
        </Col>
      </Row>
      <Card
        className="snapshot-card"
        title="Số liệu chi tiết"
        loading={q.isPending}
      >
        <div className="snapshot-grid">
          {metrics
            .filter(
              ([title]) =>
                !primaryTitles.has(title) &&
                !queue.some((item) => item.title === title),
            )
            .map(([title, value, path]) => (
              <Link to={`/${path}`} key={title}>
                <span>{title}</span>
                <strong>{value ?? 0}</strong>
              </Link>
            ))}
        </div>
      </Card>
    </>
  );
}
