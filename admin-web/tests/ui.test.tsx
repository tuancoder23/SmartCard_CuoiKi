import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { it, expect, vi } from "vitest";
import { App as AntApp } from "antd";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import StudentEditor, { validatePhoto } from "../src/features/StudentEditor";
import { Failure, Status } from "../src/components/common";
import { ListToolbar } from "../src/components/ListToolbar";
import { JobStatus } from "../src/features/AgentPanel";
it("accepts an original photo larger than the card limit and rejects unsupported files", () => {
  expect(
    validatePhoto(
      new File([new Uint8Array(5000)], "photo.png", { type: "image/png" }),
    ),
  ).toBeNull();
  expect(
    validatePhoto(new File(["text"], "image.svg", { type: "image/svg+xml" })),
  ).toContain("JPEG");
  expect(
    validatePhoto(
      new File([new Uint8Array(8 * 1024 * 1024 + 1)], "large.jpg", {
        type: "image/jpeg",
      }),
    ),
  ).toContain("8 MiB");
});
it("shows a recoverable error without raw server internals", async () => {
  const retry = vi.fn();
  render(
    <Failure error={new Error("Không kết nối được máy chủ.")} retry={retry} />,
  );
  await userEvent.click(screen.getByRole("button", { name: "Thử lại" }));
  expect(retry).toHaveBeenCalledOnce();
});
it("submits search text as a filter event", async () => {
  const change = vi.fn();
  render(
    <ListToolbar search="" status="" onChange={change} onReload={() => {}} />,
  );
  await userEvent.type(screen.getByLabelText("Tìm kiếm"), "Nguyễn{Enter}");
  expect(change).toHaveBeenCalledWith({ search: "Nguyễn" });
});
it("keeps pending verification distinct from active", () => {
  render(<Status value="ISSUED_PENDING_VERIFICATION" />);
  expect(screen.getByText("Chờ xác thực lần đầu")).toBeInTheDocument();
  expect(screen.queryByText("Đang hoạt động")).not.toBeInTheDocument();
});
it("does not invent chip state before a direct result arrives", () => {
  render(
    <JobStatus
      job={{
        id: "job",
        operation: "ISSUE",
        targetId: "session",
        reader: "reader",
        status: "RUNNING",
        stage: "CLAIMED",
        expiresAt: "2026-12-28T12:00:00Z",
        cardLabel: null,
        fingerprint: null,
        resultJson: null,
      }}
    />,
  );
  expect(screen.queryByText(/Chip:/)).not.toBeInTheDocument();
  expect(screen.getByText("Agent đã nhận")).toBeInTheDocument();
});
it("validates student form instead of sending an incomplete record", async () => {
  const fetch = vi.fn();
  vi.stubGlobal("fetch", fetch);
  render(
    <AntApp>
      <QueryClientProvider client={new QueryClient()}>
        <StudentEditor onClose={() => {}} />
      </QueryClientProvider>
    </AntApp>,
  );
  await userEvent.click(screen.getByRole("button", { name: "Lưu hồ sơ" }));
  expect(
    await screen.findByText("Vui lòng nhập mã sinh viên."),
  ).toBeInTheDocument();
  expect(fetch).not.toHaveBeenCalled();
});
