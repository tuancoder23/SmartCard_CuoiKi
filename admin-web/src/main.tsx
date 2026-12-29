import React from "react";
import ReactDOM from "react-dom/client";
import { App as AntApp, ConfigProvider } from "antd";
import viVN from "antd/locale/vi_VN";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter } from "react-router-dom";
import App from "./App";
import "./theme/app.css";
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
          borderRadius: 10,
          fontFamily: "Inter, Segoe UI, Arial, sans-serif",
          controlHeight: 38,
        },
        components: {
          Layout: { headerBg: "#FFFFFF", siderBg: "#FFFFFF" },
          Menu: {
            itemSelectedBg: "#EFF6FF",
            itemSelectedColor: "#2563EB",
            itemHeight: 43,
          },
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
