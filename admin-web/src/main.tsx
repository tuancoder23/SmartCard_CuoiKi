import React from "react";
import ReactDOM from "react-dom/client";
import { App as AntApp, ConfigProvider } from "antd";
import viVN from "antd/locale/vi_VN";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter } from "react-router-dom";
import App from "./App";
import "./theme/app.css";
import "./theme/admin.css";
const cache = new QueryClient({
  defaultOptions: {
    queries: { retry: false, staleTime: 10000 },
    mutations: { retry: false },
  },
});
ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <ConfigProvider
      locale={viVN}
      theme={{
        token: {
          colorPrimary: "#2563EB",
          colorInfo: "#2563EB",
          colorBgLayout: "#F5F7FB",
          colorText: "#172B4D",
          colorTextSecondary: "#52647D",
          colorBorder: "#D6DFEB",
          borderRadius: 10,
          fontFamily: '"Segoe UI", Arial, sans-serif',
          controlHeight: 40,
        },
        components: {
          Layout: { headerBg: "#FFFFFF", siderBg: "#FFFFFF" },
          Menu: {
            darkItemBg: "#101F35",
            darkSubMenuItemBg: "#101F35",
            darkItemColor: "#C1CDDD",
            darkGroupTitleColor: "#94A6BE",
            darkItemSelectedBg: "#244D86",
            darkItemSelectedColor: "#FFFFFF",
            itemHeight: 44,
          },
          Table: {
            headerBg: "#F5F7FB",
            rowHoverBg: "#F0F5FD",
            cellPaddingBlock: 16,
          },
          Card: { headerFontSize: 16 },
        },
      }}
    >
      <AntApp>
        <QueryClientProvider client={cache}>
          <BrowserRouter>
            <App />
          </BrowserRouter>
        </QueryClientProvider>
      </AntApp>
    </ConfigProvider>
  </React.StrictMode>,
);
