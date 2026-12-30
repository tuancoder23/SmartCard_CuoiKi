import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { it, expect, vi } from "vitest";
import { App as AntApp } from "antd";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter } from "react-router-dom";
import { AuditLogs, BorrowRequests, Violations } from "../src/pages/Workflows";
import EquipmentEditor from "../src/features/EquipmentEditor";
import type { BorrowRow, ViolationRow } from "../src/api/types";
const student = {
  id: "student",
  studentCode: "SV0001",
  fullName: "Nguyễn An",
  dateOfBirth: "2004-02-29",
  gender: "1",
  className: "CNTT01",
  faculty: "CNTT",
  email: "sv@example.edu.vn",
  phoneNumber: "0901234567",
  status: "ACTIVE",
  profileVersion: 2,
  photoContentType: null,
};
const equipment = {
  id: "equipment",
  equipmentCode: "EQ001",
  categoryId: "category",
  name: "Máy chiếu",
  description: "Phòng học",
  serialNumber: "SER001",
  replacementValue: 2000000,
  physicalCondition: "GOOD",
  status: "AVAILABLE",
};
const row: BorrowRow = {
  student,
  equipment,
  request: {
    id: "request",
    studentId: student.id,
    cardId: "card",
    equipmentId: equipment.id,
    reason: "Học nhóm",
    expectedBorrowAt: "2026-12-28T03:00:00Z",
    expectedReturnAt: "2026-12-30T03:00:00Z",
    status: "PENDING",
    reservationExpiresAt: null,
    rejectionReason: null,
  },
};
it("shows physical inspection audit context and notes when the row is expanded", async () => {
  listMock([{id:"audit",actorType:"ADMIN",actorId:"admin",action:"EQUIPMENT_HANDED_OVER",entityType:"BorrowRecord",entityId:"borrow",result:"SUCCESS",requestId:"http-trace",createdAt:"2026-12-30T04:00:00Z",studentId:"student-audit",equipmentId:"device-audit",businessRequestId:"request-audit",beforeState:"request=APPROVED;equipment=RESERVED",afterState:"request=FULFILLED;equipment=BORROWED",note:"Admin đã kiểm tra thiết bị và danh tính"}]);
  render(wrap(<AuditLogs/>));
  const auditRow=(await screen.findByText("EQUIPMENT_HANDED_OVER")).closest("tr");
  expect(auditRow).not.toBeNull();await userEvent.click(within(auditRow!).getByRole("button"));
  expect(await screen.findByText("Admin đã kiểm tra thiết bị và danh tính")).toBeInTheDocument();
  expect(screen.getByText("request-audit")).toBeInTheDocument();expect(screen.getByText("device-audit")).toBeInTheDocument();expect(screen.getByText("request=APPROVED;equipment=RESERVED")).toBeInTheDocument();
});
const wrap = (child: React.ReactNode) => (
  <AntApp>
    <QueryClientProvider
      client={
        new QueryClient({ defaultOptions: { queries: { retry: false } } })
      }
    >
      <MemoryRouter>{child}</MemoryRouter>
    </QueryClientProvider>
  </AntApp>
);
function listMock(items: unknown[]) {
  const requests: { path: string; options: RequestInit }[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(async (path: string, options: RequestInit) => {
      requests.push({ path, options });
      if (path.endsWith("/photo")) return new Response(null, { status: 404 });
      if (options.method === "POST") return new Response("{}");
      return new Response(
        JSON.stringify({ items, page: 0, size: 20, total: items.length }),
      );
    }),
  );
  return requests;
}
it("approves only through the confirmed Backend mutation", async () => {
  const calls = listMock([row]);
  render(wrap(<BorrowRequests />));
  await userEvent.click(
    await screen.findByRole("button", { name: "Phê duyệt" }),
  );
  expect(calls.some((c) => c.path.endsWith("/approve"))).toBe(false);
  await userEvent.click(screen.getByRole("button", { name: "Xác nhận" }));
  await waitFor(() =>
    expect(
      calls.some(
        (c) =>
          c.path === "/api/v1/admin/borrow-requests/request/approve" &&
          c.options.method === "POST",
      ),
    ).toBe(true),
  );
});
it("requires a rejection reason and sends the actual reason to Backend", async () => {
  const calls = listMock([row]);
  render(wrap(<BorrowRequests />));
  await userEvent.click(await screen.findByRole("button", { name: "Từ chối" }));
  await userEvent.click(screen.getByRole("button", { name: "Xác nhận" }));
  expect(await screen.findByText("Vui lòng nhập lý do.")).toBeInTheDocument();
  expect(calls.some((c) => c.path.endsWith("/reject"))).toBe(false);
  await userEvent.type(
    screen.getByLabelText("Lý do"),
    "Thiết bị cần kiểm tra trước khi cho mượn",
  );
  await userEvent.click(screen.getByRole("button", { name: "Xác nhận" }));
  await waitFor(() =>
    expect(calls.find((c) => c.path.endsWith("/reject"))?.options.body).toBe(
      JSON.stringify({ reason: "Thiết bị cần kiểm tra trước khi cho mượn" }),
    ),
  );
});
it("shows the empty request state with no approval controls", async () => {
  listMock([]);
  render(wrap(<BorrowRequests />));
  expect(await screen.findByText("Chưa có dữ liệu")).toBeInTheDocument();
  expect(
    screen.queryByRole("button", { name: "Phê duyệt" }),
  ).not.toBeInTheDocument();
});
it("displays Backend compensation and payment state", async () => {
  const violation: ViolationRow = {
    createdAt: "2026-12-30T04:00:00Z",
    borrow: {
      record: {
        id: "borrow",
        requestId: "request",
        studentId: student.id,
        equipmentId: equipment.id,
        borrowedAt: "2026-12-28T03:00:00Z",
        dueAt: "2026-12-30T03:00:00Z",
        returnedAt: "2026-12-30T04:00:00Z",
        conditionBefore: "GOOD",
        conditionAfter: "DAMAGED",
        status: "RETURNED",
      },
      student,
      equipment,
    },
    violation: {
      id: "violation",
      borrowId: "borrow",
      type: "DAMAGED",
      description: "Kiểm tra màn hình",
      overdueDays: 0,
      compensationFee: 150000,
      appliedRate: 150000,
      paymentStatus: "UNPAID",
      paidAt: null,
    },
  };
  listMock([violation]);
  render(wrap(<Violations />));
  expect(await screen.findByText("Chưa thanh toán")).toBeInTheDocument();
  expect(screen.getByText(/150\.000/)).toBeInTheDocument();
});
it("validates required equipment fields before creating anything", async () => {
  const calls = listMock([]);
  render(wrap(<EquipmentEditor onClose={() => {}} />));
  await userEvent.click(screen.getByRole("button", { name: "Lưu thiết bị" }));
  expect(
    await screen.findByText("Vui lòng nhập Mã thiết bị."),
  ).toBeInTheDocument();
  expect(calls.some((c) => c.options.method === "POST")).toBe(false);
});
