import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { it, expect, vi } from "vitest";
import { App as AntApp } from "antd";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter } from "react-router-dom";
import Login from "../src/pages/Login";
import App from "../src/App";
import { session } from "../src/security/session";
const wrap = (child: React.ReactNode) => (
  <AntApp>
    <QueryClientProvider
      client={
        new QueryClient({ defaultOptions: { queries: { retry: false } } })
      }
    >
      <MemoryRouter initialEntries={["/students"]}>{child}</MemoryRouter>
    </QueryClientProvider>
  </AntApp>
);
it("protects administration routes when no session exists", async () => {
  render(wrap(<App />));
  expect(
    await screen.findByRole("heading", { name: "Đăng nhập hệ thống" }),
  ).toBeInTheDocument();
  expect(
    screen.queryByRole("button", { name: "Thêm sinh viên" }),
  ).not.toBeInTheDocument();
});
it("validates login fields before sending HTTP", async () => {
  const fetch = vi.fn();
  vi.stubGlobal("fetch", fetch);
  render(wrap(<Login />));
  await userEvent.click(screen.getByRole("button", { name: "Đăng nhập" }));
  expect(
    await screen.findByText("Vui lòng nhập tên đăng nhập."),
  ).toBeInTheDocument();
  expect(fetch).not.toHaveBeenCalled();
});
async function credentials() {
  await userEvent.type(screen.getByLabelText("Tên đăng nhập"), "operator");
  await userEvent.type(screen.getByLabelText("Mật khẩu"), "test-password-only");
  await userEvent.click(screen.getByRole("button", { name: "Đăng nhập" }));
}
it("accepts a session only after the server confirms administrator identity", async () => {
  vi.stubGlobal(
    "fetch",
    vi
      .fn()
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            token: "opaque",
            role: "ROLE_ADMIN",
            principalId: "operator-id",
            expiresAt: new Date(Date.now() + 60000).toISOString(),
          }),
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            principalType: "ADMIN",
            principalId: "operator-id",
          }),
        ),
      ),
  );
  render(wrap(<Login />));
  await credentials();
  await waitFor(() => expect(session.get()?.username).toBe("operator"));
});
it("rejects a user identity even when the login result claims admin role", async () => {
  vi.stubGlobal(
    "fetch",
    vi
      .fn()
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            token: "opaque",
            role: "ROLE_ADMIN",
            expiresAt: new Date(Date.now() + 60000).toISOString(),
          }),
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({ principalType: "USER", principalId: "student" }),
        ),
      ),
  );
  render(wrap(<Login />));
  await credentials();
  expect(
    await screen.findByText("Bạn không có quyền thực hiện thao tác này."),
  ).toBeInTheDocument();
  expect(session.get()).toBeNull();
});
it("shows invalid credential error in Vietnamese", async () => {
  vi.stubGlobal(
    "fetch",
    vi
      .fn()
      .mockResolvedValue(
        new Response('{"code":"INVALID_CREDENTIALS"}', { status: 401 }),
      ),
  );
  render(wrap(<Login />));
  await credentials();
  expect(
    await screen.findByText("Tên đăng nhập hoặc mật khẩu không đúng."),
  ).toBeInTheDocument();
  expect(session.get()).toBeNull();
});
