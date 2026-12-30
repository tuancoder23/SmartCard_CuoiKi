import { lazy, Suspense, useEffect, useState } from "react";
import {
  App as AntApp,
  Avatar,
  Badge,
  Breadcrumb,
  Button,
  Drawer,
  Grid,
  Layout,
  Menu,
  Space,
  Spin,
  Typography,
} from "antd";
import {
  AppstoreOutlined,
  AuditOutlined,
  CheckCircleOutlined,
  CreditCardOutlined,
  DashboardOutlined,
  FileSearchOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  PartitionOutlined,
  SettingOutlined,
  SwapOutlined,
  TeamOutlined,
  ToolOutlined,
  WarningOutlined,
  ApiOutlined,
} from "@ant-design/icons";
import {
  Navigate,
  Route,
  Routes,
  useLocation,
  useNavigate,
} from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { api } from "./api/client";
import { session, useSession } from "./security/session";
import Login from "./pages/Login";
import AgentPanel, { useAgents } from "./features/AgentPanel";
const Dashboard = lazy(() => import("./pages/Dashboard"));
const Students = lazy(() => import("./pages/Students"));
const Cards = lazy(() => import("./pages/Cards"));
const Equipment = lazy(() => import("./pages/Equipment"));
const Categories = lazy(() =>
  import("./pages/Equipment").then((m) => ({ default: m.Categories })),
);
const BorrowRequests = lazy(() =>
  import("./pages/Workflows").then((m) => ({ default: m.BorrowRequests })),
);
const Returns = lazy(() =>
  import("./pages/Workflows").then((m) => ({ default: m.Returns })),
);
const Violations = lazy(() =>
  import("./pages/Workflows").then((m) => ({ default: m.Violations })),
);
const History = lazy(() =>
  import("./pages/Workflows").then((m) => ({ default: m.History })),
);
const AuditLogs = lazy(() =>
  import("./pages/Workflows").then((m) => ({ default: m.AuditLogs })),
);
const Settings = lazy(() => import("./pages/Settings"));
const menu = [
  ["/", "Tổng quan", <DashboardOutlined />],
  ["/students", "Quản lý sinh viên", <TeamOutlined />],
  ["/cards", "Quản lý Smart Card", <CreditCardOutlined />],
  ["/categories", "Danh mục thiết bị", <PartitionOutlined />],
  ["/equipment", "Quản lý thiết bị", <ToolOutlined />],
  ["/requests", "Yêu cầu mượn", <FileSearchOutlined />],
  ["/handover", "Bàn giao thiết bị", <CheckCircleOutlined />],
  ["/returns", "Trả thiết bị", <SwapOutlined />],
  ["/violations", "Vi phạm và bồi thường", <WarningOutlined />],
  ["/history", "Lịch sử giao dịch", <AppstoreOutlined />],
  ["/audit", "Nhật ký hệ thống", <AuditOutlined />],
  ["/settings", "Cài đặt", <SettingOutlined />],
] as const;
function AdminLayout() {
  const admin = useSession()!;
  const [collapsed, setCollapsed] = useState(false);
  const [agent, setAgent] = useState(false);
  const [mobileMenu, setMobileMenu] = useState(false);
  const screens = Grid.useBreakpoint();
  const isMobile = screens.md === false;
  const agents = useAgents();
  const location = useLocation();
  const navigate = useNavigate();
  const cache = useQueryClient();
  const { message } = AntApp.useApp();
  const title =
    menu.find(([key]) => key === location.pathname)?.[1] ??
    "Trang không tồn tại";
  const logout = async () => {
    try {
      await api("/auth/logout", { method: "POST" });
    } catch {
      message.info(
        "Phiên cục bộ đã kết thúc. Nếu mất kết nối, phiên máy chủ sẽ hết hạn theo chính sách.",
      );
    } finally {
      session.set(null);
      cache.clear();
      navigate("/login", { replace: true });
    }
  };
  useEffect(() => {
    setMobileMenu(false);
  }, [location.pathname, isMobile]);
  useEffect(() => {
    const verify = () => api("/auth/me").catch(() => {});
    verify();
    window.addEventListener("focus", verify);
    return () => window.removeEventListener("focus", verify);
  }, []);
  const navigation = (
    <Menu
      aria-label="Điều hướng quản trị"
      theme="dark"
      mode="inline"
      selectedKeys={[location.pathname]}
      onClick={({ key }) => {
        navigate(key);
        setMobileMenu(false);
      }}
      items={[
        {
          key: "overview",
          type: "group",
          label: "TỔNG QUAN",
          children: menu.slice(0, 1),
        },
        {
          key: "management",
          type: "group",
          label: "QUẢN LÝ",
          children: menu.slice(1, 5),
        },
        {
          key: "operations",
          type: "group",
          label: "MƯỢN & TRẢ",
          children: menu.slice(5, 10),
        },
        {
          key: "system",
          type: "group",
          label: "HỆ THỐNG",
          children: menu.slice(10),
        },
      ].map((group) => ({
        ...group,
        type: "group" as const,
        children: group.children.map(([key, label, icon]) => ({
          key,
          label,
          icon: <span aria-hidden="true">{icon}</span>,
        })),
      }))}
    />
  );
  const brand = (compact: boolean) => (
    <div className="brand">
      <span className="brand-symbol" aria-hidden="true">
        <CreditCardOutlined />
      </span>
      {!compact && (
        <div>
          <strong>SMART CARD</strong>
          <small>Quản trị thiết bị</small>
        </div>
      )}
    </div>
  );
  return (
    <Layout className="admin-shell">
      <a className="skip-link" href="#main-content">
        Đến nội dung chính
      </a>
      {!isMobile && (
        <Layout.Sider
          width={252}
          collapsed={collapsed}
          collapsible
          trigger={null}
          breakpoint="lg"
          onBreakpoint={(broken) => setCollapsed(broken)}
          theme="dark"
          className="sidebar"
        >
          {brand(collapsed)}
          {navigation}
          {!collapsed && <div className="sidebar-footer">CỔNG QUẢN TRỊ</div>}
        </Layout.Sider>
      )}
      <Drawer
        className="mobile-navigation"
        title={brand(false)}
        placement="left"
        open={isMobile && mobileMenu}
        onClose={() => setMobileMenu(false)}
        size={280}
      >
        {navigation}
      </Drawer>
      <Layout className="main-layout">
        <Layout.Header className="app-header">
          <Space>
            <Button
              type="text"
              aria-label={
                isMobile
                  ? "Mở menu"
                  : collapsed
                    ? "Mở rộng menu"
                    : "Thu gọn menu"
              }
              aria-expanded={isMobile ? mobileMenu : !collapsed}
              icon={collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
              onClick={() =>
                isMobile ? setMobileMenu(true) : setCollapsed(!collapsed)
              }
            />
            <Breadcrumb items={[{ title: "Quản trị" }, { title }]} />
          </Space>
          <Space className="header-actions" size="middle">
            <Button
              className="agent-status-button"
              icon={<ApiOutlined />}
              onClick={() => setAgent(true)}
            >
              <Badge
                status={
                  agents.data?.some((a) => a.connected) ? "success" : "default"
                }
                text={
                  agents.data?.some((a) => a.connected)
                    ? "Agent kết nối"
                    : "Agent ngoại tuyến"
                }
              />
            </Button>
            <Avatar className="admin-avatar">
              {admin.username.slice(0, 1).toUpperCase()}
            </Avatar>
            <Typography.Text className="admin-name">
              {admin.username}
            </Typography.Text>
            <Button
              aria-label="Đăng xuất"
              icon={<LogoutOutlined />}
              onClick={logout}
            >
              <span className="logout-label">Đăng xuất</span>
            </Button>
          </Space>
        </Layout.Header>
        <Layout.Content
          id="main-content"
          role="main"
          tabIndex={-1}
          className="app-content"
        >
          <Suspense
            key={location.pathname}
            fallback={
              <div className="page-loading">
                <Spin description="Đang tải màn hình…" />
              </div>
            }
          >
            <Routes>
              <Route path="/" element={<Dashboard />} />
              <Route path="/students" element={<Students />} />
              <Route path="/cards" element={<Cards />} />
              <Route path="/categories" element={<Categories />} />
              <Route path="/equipment" element={<Equipment />} />
              <Route path="/requests" element={<BorrowRequests />} />
              <Route path="/handover" element={<BorrowRequests handover />} />
              <Route path="/returns" element={<Returns />} />
              <Route path="/violations" element={<Violations />} />
              <Route path="/history" element={<History />} />
              <Route path="/audit" element={<AuditLogs />} />
              <Route path="/settings" element={<Settings />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </Suspense>
        </Layout.Content>
      </Layout>
      <AgentPanel open={agent} onClose={() => setAgent(false)} />
    </Layout>
  );
}
export default function App() {
  const admin = useSession();
  const location = useLocation();
  const cache = useQueryClient();
  useEffect(() => {
    if (!admin) cache.clear();
  }, [admin, cache]);
  if (!admin)
    return location.pathname === "/login" ? (
      <Login />
    ) : (
      <Navigate to="/login" replace />
    );
  if (location.pathname === "/login") return <Navigate to="/" replace />;
  return <AdminLayout />;
}
