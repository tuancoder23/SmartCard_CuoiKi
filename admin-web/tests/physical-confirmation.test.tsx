import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { App as AntApp } from "antd";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { expect, it, vi } from "vitest";
import ProofDialog, { type ProofAction } from "../src/features/ProofDialog";

function setup(
  kind: ProofAction["kind"],
  status = kind === "handover" ? "APPROVED" : "PENDING",
  eligible = true,
) {
  const calls: { path: string; options: RequestInit }[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (path: string, options: RequestInit) => {
      calls.push({ path, options });
      return new Response(
        JSON.stringify(
          options.method === "POST"
            ? {}
            : { borrow: { request: { status } }, eligibility: { eligible } },
        ),
      );
    }),
  );
  render(
    <AntApp>
      <QueryClientProvider
        client={
          new QueryClient({ defaultOptions: { queries: { retry: false } } })
        }
      >
        <ProofDialog
          action={{
            kind,
            status,
            id: "request",
            student: "Nguyễn An",
            equipment: "Máy chiếu",
          }}
          onClose={vi.fn()}
        />
      </QueryClientProvider>
    </AntApp>,
  );
  return calls;
}

it("requires actual inspection checkbox and notes, without proof polling or student signature", async () => {
  const calls = setup("handover"),
    user = userEvent.setup();
  const submit = screen.getByRole("button", {
    name: "Xác nhận đã kiểm tra thực tế",
  });
  expect(submit).toBeDisabled();
  expect(
    screen.queryByLabelText("Bằng chứng giao dịch còn hạn"),
  ).not.toBeInTheDocument();
  await user.click(screen.getByRole("checkbox"));
  await user.click(submit);
  expect(
    await screen.findByText("Vui lòng ghi chú kết quả kiểm tra thực tế."),
  ).toBeInTheDocument();
  expect(calls.filter((c) => c.options.method === "POST")).toHaveLength(0);
  await user.type(
    screen.getByLabelText("Ghi chú kiểm tra tình trạng thiết bị"),
    "Đã kiểm tra thiết bị hoạt động tốt",
  );
  await user.click(submit);
  await waitFor(() =>
    expect(calls.filter((c) => c.options.method === "POST")).toHaveLength(1),
  );
  const mutation = calls.find((c) => c.options.method === "POST")!;
  expect(mutation.path).toBe("/api/v1/admin/borrow-requests/request/handover");
  expect(calls.some((c) => c.path.includes("transaction-proofs"))).toBe(false);
  expect(JSON.parse(mutation.options.body as string)).toEqual({
    physicallyChecked: true,
    note: "Đã kiểm tra thiết bị hoạt động tốt",
  });
});

it("sends a return inspection without challengeId or evidenceId", async () => {
  const calls = setup("return"),
    user = userEvent.setup();
  await user.type(
    screen.getByLabelText("Ghi chú kiểm tra tình trạng thiết bị"),
    "Thiết bị đã nhận lại nguyên vẹn",
  );
  await user.click(screen.getByRole("checkbox"));
  await user.click(
    screen.getByRole("button", { name: "Xác nhận đã kiểm tra thực tế" }),
  );
  await waitFor(() => expect(calls).toHaveLength(1));
  expect(calls[0].path).toBe("/api/v1/admin/return-requests/request/confirm");
  expect(JSON.parse(calls[0].options.body as string)).toEqual({
    physicallyChecked: true,
    note: "Thiết bị đã nhận lại nguyên vẹn",
    condition: "GOOD",
    repairFee: null,
    exceptionReason: null,
  });
});

it("keeps unapproved handovers disabled after checking the checkbox", async () => {
  const calls = setup("handover", "PENDING"),
    user = userEvent.setup();
  await user.click(screen.getByRole("checkbox"));
  expect(
    screen.getByRole("button", { name: "Xác nhận đã kiểm tra thực tế" }),
  ).toBeDisabled();
  expect(calls.filter((c) => c.options.method === "POST")).toHaveLength(0);
});

it("keeps handover disabled when Backend reports a failed reservation or eligibility check", async () => {
  const calls = setup("handover", "APPROVED", false),
    user = userEvent.setup();
  await user.click(screen.getByRole("checkbox"));
  expect(
    screen.getByRole("button", { name: "Xác nhận đã kiểm tra thực tế" }),
  ).toBeDisabled();
  expect(calls.filter((c) => c.options.method === "POST")).toHaveLength(0);
});
