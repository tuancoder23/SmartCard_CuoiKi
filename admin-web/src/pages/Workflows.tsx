import {
  Alert,
  Button,
  Checkbox,
  Card,
  Descriptions,
  Drawer,
  Input,
  Space,
  Table,
  Typography,
} from "antd";
import { useState } from "react";
import { useRows } from "../hooks/useRows";
import { ListToolbar } from "../components/ListToolbar";
import {
  date,
  empty,
  Failure,
  money,
  Photo,
  Status,
  StudentName,
} from "../components/common";
import type {
  Audit,
  BorrowRow,
  RecordRow,
  ReturnRow,
  ViolationRow,
} from "../api/types";
import ActionDialog, { type ActionSpec } from "../features/ActionDialog";
import ProofDialog, { type ProofAction } from "../features/ProofDialog";
import BorrowDetail from "../features/BorrowDetail";
const student = (s: { id: string; studentCode: string; fullName: string }) => (
  <Space>
    <Photo studentId={s.id} />
    <StudentName code={s.studentCode} name={s.fullName} />
  </Space>
);
export function BorrowRequests({ handover = false }: { handover?: boolean }) {
  const q = useRows<BorrowRow>(
    "borrow-requests",
    handover ? { status: "APPROVED" } : {},
  );
  const [action, setAction] = useState<ActionSpec>();
  const [proof, setProof] = useState<ProofAction>();
  const [detail, setDetail] = useState<BorrowRow>();
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>
            {handover ? "Bàn giao thiết bị" : "Yêu cầu mượn"}
          </Typography.Title>
          <Typography.Text type="secondary">
            {handover
              ? "Admin kiểm tra sinh viên, thiết bị và xác nhận bàn giao thực tế."
              : "Phê duyệt chỉ giữ chỗ; phiếu mượn được tạo khi xác nhận bàn giao."}
          </Typography.Text>
        </div>
      </div>
      <Card>
        <ListToolbar
          search={q.filters.search}
          status={q.filters.status}
          statuses={
            handover
              ? undefined
              : [
                  "PENDING",
                  "APPROVED",
                  "REJECTED",
                  "FULFILLED",
                  "CANCELLED",
                  "EXPIRED",
                ]
          }
          onChange={q.update}
          onReload={() => q.refetch()}
        />
        {q.error && <Failure error={q.error} />}
        <Table<BorrowRow>
          rowKey={(r) => r.request.id}
          loading={q.isPending}
          dataSource={q.data?.items}
          locale={{ emptyText: empty }}
          scroll={{ x: 1100 }}
          pagination={{
            current: q.page + 1,
            total: q.data?.total,
            pageSize: q.size,
            onChange: (page) => q.update({ page: page - 1 }),
          }}
          columns={[
            { title: "Sinh viên", render: (_, r) => student(r.student) },
            {
              title: "Thiết bị",
              render: (_, r) => (
                <Space orientation="vertical" size={0}>
                  <Typography.Text strong>{r.equipment.name}</Typography.Text>
                  <Typography.Text type="secondary">
                    {r.equipment.equipmentCode}
                  </Typography.Text>
                </Space>
              ),
            },
            { title: "Lý do", render: (_, r) => r.request.reason },
            {
              title: "Dự kiến / hạn trả",
              render: (_, r) => (
                <Space orientation="vertical" size={0}>
                  {date(r.request.expectedBorrowAt)}
                  <Typography.Text type="secondary">
                    {date(r.request.expectedReturnAt)}
                  </Typography.Text>
                </Space>
              ),
            },
            {
              title: "Trạng thái",
              render: (_, r) => <Status value={r.request.status} />,
            },
            {
              title: "Hết giữ chỗ",
              render: (_, r) => date(r.request.reservationExpiresAt),
            },
            {
              title: "Thao tác",
              render: (_, r) => (
                <Space wrap>
                  <Button size="small" onClick={() => setDetail(r)}>
                    Chi tiết
                  </Button>
                  {r.request.status === "PENDING" && (
                    <>
                      <Button
                        size="small"
                        type="primary"
                        onClick={() =>
                          setAction({
                            title: "Phê duyệt và giữ chỗ thiết bị?",
                            path: `/admin/borrow-requests/${r.request.id}/approve`,
                          })
                        }
                      >
                        Phê duyệt
                      </Button>
                      <Button
                        size="small"
                        danger
                        onClick={() =>
                          setAction({
                            title: "Từ chối yêu cầu mượn?",
                            path: `/admin/borrow-requests/${r.request.id}/reject`,
                            reason: true,
                          })
                        }
                      >
                        Từ chối
                      </Button>
                    </>
                  )}
                  {r.request.status === "APPROVED" && (
                    <Button
                      size="small"
                      type="primary"
                      onClick={() =>
                        setProof({
                          kind: "handover",
                          status: r.request.status,
                          id: r.request.id,
                          student: r.student.fullName,
                          equipment: r.equipment.name,
                        })
                      }
                    >
                      Bàn giao
                    </Button>
                  )}
                </Space>
              ),
            },
          ]}
        />
      </Card>
      {action && (
        <ActionDialog action={action} onClose={() => setAction(undefined)} />
      )}{" "}
      {proof && (
        <ProofDialog action={proof} onClose={() => setProof(undefined)} />
      )}{" "}
      {detail && (
        <BorrowDetail
          id={detail.request.id}
          onClose={() => setDetail(undefined)}
        />
      )}
    </>
  );
}
export function Returns() {
  const q = useRows<ReturnRow>("return-requests");
  const [proof, setProof] = useState<ProofAction>();
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>Trả thiết bị</Typography.Title>
          <Typography.Text type="secondary">
            Tiếp nhận thực tế, kiểm tra tình trạng và ghi nhận phí tại Backend
          </Typography.Text>
        </div>
      </div>
      <Card>
        <ListToolbar
          search={q.filters.search}
          status={q.filters.status}
          statuses={["PENDING", "COMPLETED"]}
          onChange={q.update}
          onReload={() => q.refetch()}
        />
        {q.error && <Failure error={q.error} />}
        <Table<ReturnRow>
          rowKey={(r) => r.returned.id}
          loading={q.isPending}
          dataSource={q.data?.items}
          locale={{ emptyText: empty }}
          scroll={{ x: 1200 }}
          pagination={{
            current: q.page + 1,
            total: q.data?.total,
            pageSize: q.size,
            onChange: (page) => q.update({ page: page - 1 }),
          }}
          columns={[
            { title: "Sinh viên", render: (_, r) => student(r.borrow.student) },
            { title: "Thiết bị", render: (_, r) => r.borrow.equipment.name },
            {
              title: "Mượn / hạn trả",
              render: (_, r) => (
                <Space orientation="vertical" size={0}>
                  {date(r.borrow.record.borrowedAt)}
                  <Typography.Text type="secondary">
                    {date(r.borrow.record.dueAt)}
                  </Typography.Text>
                </Space>
              ),
            },
            {
              title: "Gửi yêu cầu",
              render: (_, r) => date(r.returned.requestedAt),
            },
            {
              title: "Tình trạng trước",
              render: (_, r) => (
                <Status value={r.borrow.record.conditionBefore} />
              ),
            },
            {
              title: "Tình trạng trả",
              render: (_, r) => (
                <Status value={r.returned.inspectedCondition} />
              ),
            },
            {
              title: "Trạng thái",
              render: (_, r) => (
                <Space orientation="vertical" size={0}>
                  <Status value={r.returned.status} />
                  {r.returned.exceptional && (
                    <Typography.Text type="warning">
                      Ngoại lệ: {r.returned.exceptionReason}
                    </Typography.Text>
                  )}
                </Space>
              ),
            },
            {
              title: "Quá hạn dự kiến",
              render: (_, r) => (
                <Space orientation="vertical" size={0}>
                  <Typography.Text>
                    Quá hạn: {r.overdueDays} ngày
                  </Typography.Text>
                  <Typography.Text type="secondary">
                    Phí quá hạn dự kiến:{" "}
                    {r.overdueFeeEstimate === null
                      ? "Xem vi phạm"
                      : money(r.overdueFeeEstimate)}
                  </Typography.Text>
                </Space>
              ),
            },
            {
              title: "Thao tác",
              render: (_, r) => (
                <Button
                  size="small"
                  disabled={r.returned.status !== "PENDING"}
                  onClick={() =>
                    setProof({
                      kind: "return",
                      status: r.returned.status,
                      canConfirm: r.borrow.record.returnedAt === null && r.borrow.equipment.status === "BORROWED",
                      id: r.returned.id,
                      student: r.borrow.student.fullName,
                      equipment: r.borrow.equipment.name,
                    })
                  }
                >
                  Kiểm tra và xác nhận trả
                </Button>
              ),
            },
          ]}
        />
      </Card>
      {proof && (
        <ProofDialog action={proof} onClose={() => setProof(undefined)} />
      )}
    </>
  );
}
export function Violations() {
  const q = useRows<ViolationRow>("violations");
  const [action, setAction] = useState<ActionSpec>();
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>Vi phạm và bồi thường</Typography.Title>
          <Typography.Text type="secondary">
            Số tiền chính thức từ Backend. Ghi nhận thanh toán trực tiếp, không
            thanh toán trực tuyến.
          </Typography.Text>
        </div>
      </div>
      <Card>
        <ListToolbar
          search={q.filters.search}
          status={q.filters.status}
          statuses={["UNPAID", "PAID", "RESOLVED"]}
          onChange={q.update}
          onReload={() => q.refetch()}
        />
        {q.error && <Failure error={q.error} />}
        <Table<ViolationRow>
          rowKey={(r) => r.violation.id}
          dataSource={q.data?.items}
          loading={q.isPending}
          locale={{ emptyText: empty }}
          scroll={{ x: 1150 }}
          pagination={{
            current: q.page + 1,
            total: q.data?.total,
            pageSize: q.size,
            onChange: (page) => q.update({ page: page - 1 }),
          }}
          columns={[
            { title: "Sinh viên", render: (_, r) => student(r.borrow.student) },
            { title: "Thiết bị", render: (_, r) => r.borrow.equipment.name },
            {
              title: "Loại",
              render: (_, r) => <Status value={r.violation.type} />,
            },
            {
              title: "Mã vi phạm",
              render: (_, r) => (
                <Typography.Text copyable={{ text: r.violation.id }}>
                  {r.violation.id.slice(0, 8)}
                </Typography.Text>
              ),
            },
            { title: "Ngày ghi nhận", render: (_, r) => date(r.createdAt) },
            { title: "Mô tả", render: (_, r) => r.violation.description },
            {
              title: "Quá hạn (ngày)",
              render: (_, r) => r.violation.overdueDays,
            },
            {
              title: "Bồi thường",
              render: (_, r) => (
                <Typography.Text strong>
                  {money(r.violation.compensationFee)}
                </Typography.Text>
              ),
            },
            {
              title: "Thanh toán",
              render: (_, r) => <Status value={r.violation.paymentStatus} />,
            },
            {
              title: "Thời điểm trả phí",
              render: (_, r) => date(r.violation.paidAt),
            },
            {
              title: "Thao tác",
              render: (_, r) => (
                <Button
                  disabled={r.violation.paymentStatus !== "UNPAID"}
                  size="small"
                  onClick={() =>
                    setAction({
                      title: "Xác nhận đã thu đủ tiền bồi thường?",
                      description: `Sinh viên ${r.borrow.student.fullName} — ${money(r.violation.compensationFee)}. Chỉ xác nhận sau khi kiểm tra chứng từ thực tế.`,
                      path: `/admin/violations/${r.violation.id}/settle`,
                    })
                  }
                >
                  Đã thanh toán
                </Button>
              ),
            },
          ]}
        />
      </Card>
      {action && (
        <ActionDialog action={action} onClose={() => setAction(undefined)} />
      )}
    </>
  );
}
function DateFilters({
  from,
  to,
  onChange,
}: {
  from: string;
  to: string;
  onChange: (v: Record<string, string>) => void;
}) {
  return (
    <Space wrap>
      <Input
        type="date"
        aria-label="Từ ngày"
        value={from.slice(0, 10)}
        onChange={(e) =>
          onChange({
            from: e.target.value ? `${e.target.value}T00:00:00Z` : "",
          })
        }
      />
      <Input
        type="date"
        aria-label="Đến ngày"
        value={to.slice(0, 10)}
        onChange={(e) =>
          onChange({ to: e.target.value ? `${e.target.value}T23:59:59Z` : "" })
        }
      />
    </Space>
  );
}
export function History() {
  const q = useRows<RecordRow>("borrow-records");
  const [detail, setDetail] = useState<RecordRow>();
  const [proof, setProof] = useState<ProofAction>();
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>Lịch sử giao dịch</Typography.Title>
          <Typography.Text type="secondary">
            Tra cứu theo sinh viên, thiết bị và thời gian thực hiện
          </Typography.Text>
        </div>
      </div>
      <Card>
        <ListToolbar
          search={q.filters.search}
          status={q.filters.status}
          statuses={["BORROWED", "RETURNED", "LOST"]}
          onChange={q.update}
          onReload={() => q.refetch()}
        >
          <Checkbox
            checked={q.filters.overdue === "true"}
            onChange={(e) =>
              q.update({ overdue: e.target.checked ? "true" : "" })
            }
          >
            Chỉ phiếu quá hạn
          </Checkbox>
          <DateFilters
            from={q.filters.from}
            to={q.filters.to}
            onChange={q.update}
          />
        </ListToolbar>
        {q.error && <Failure error={q.error} />}
        <Table<RecordRow>
          rowKey={(r) => r.record.id}
          loading={q.isPending}
          dataSource={q.data?.items}
          locale={{ emptyText: empty }}
          scroll={{ x: 1100 }}
          pagination={{
            current: q.page + 1,
            total: q.data?.total,
            pageSize: q.size,
            onChange: (page) => q.update({ page: page - 1 }),
          }}
          columns={[
            { title: "Sinh viên", render: (_, r) => student(r.student) },
            {
              title: "Thiết bị",
              render: (_, r) =>
                `${r.equipment.equipmentCode} · ${r.equipment.name}`,
            },
            { title: "Bàn giao", render: (_, r) => date(r.record.borrowedAt) },
            { title: "Hạn trả", render: (_, r) => date(r.record.dueAt) },
            { title: "Tiếp nhận", render: (_, r) => date(r.record.returnedAt) },
            {
              title: "Trạng thái",
              render: (_, r) => <Status value={r.record.status} />,
            },
            {
              title: "Thao tác",
              render: (_, r) => (
                <Space wrap>
                  <Button size="small" onClick={() => setDetail(r)}>
                    Chi tiết
                  </Button>
                  {!r.record.returnedAt && (
                    <Button
                      size="small"
                      danger
                      onClick={() =>
                        setProof({
                          kind: "exception",
                          status: r.record.status,
                          id: r.record.id,
                          student: r.student.fullName,
                          equipment: r.equipment.name,
                        })
                      }
                    >
                      Trả ngoại lệ
                    </Button>
                  )}
                </Space>
              ),
            },
          ]}
        />
      </Card>
      {detail && (
        <Drawer
          open
          onClose={() => setDetail(undefined)}
          title="Chi tiết phiếu mượn"
        >
          <Descriptions
            column={1}
            bordered
            items={[
              { key: "id", label: "Mã phiếu", children: detail.record.id },
              {
                key: "student",
                label: "Sinh viên",
                children: detail.student.fullName,
              },
              {
                key: "equip",
                label: "Thiết bị",
                children: detail.equipment.name,
              },
              {
                key: "before",
                label: "Trước bàn giao",
                children: <Status value={detail.record.conditionBefore} />,
              },
              {
                key: "after",
                label: "Khi trả",
                children: <Status value={detail.record.conditionAfter} />,
              },
              {
                key: "borrow",
                label: "Bàn giao",
                children: date(detail.record.borrowedAt),
              },
              {
                key: "due",
                label: "Hạn trả",
                children: date(detail.record.dueAt),
              },
              {
                key: "return",
                label: "Tiếp nhận",
                children: date(detail.record.returnedAt),
              },
            ]}
          />
        </Drawer>
      )}
      {proof && (
        <ProofDialog action={proof} onClose={() => setProof(undefined)} />
      )}
    </>
  );
}
export function AuditLogs() {
  const q = useRows<Audit>("audit-logs");
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>Nhật ký hệ thống</Typography.Title>
          <Typography.Text type="secondary">
            Theo dõi thao tác quản trị và kết quả nghiệp vụ
          </Typography.Text>
        </div>
      </div>
      <Card>
        <ListToolbar
          search={q.filters.search}
          status={q.filters.status}
          statuses={["SUCCESS", "FAILURE"]}
          onChange={q.update}
          onReload={() => q.refetch()}
        >
          <DateFilters
            from={q.filters.from}
            to={q.filters.to}
            onChange={q.update}
          />
        </ListToolbar>
        {q.error && <Failure error={q.error} />}
        <Table<Audit>
          rowKey="id"
          expandable={{
            rowExpandable: (r) => !!r.businessRequestId,
            expandedRowRender: (r) => <Descriptions bordered size="small" column={1} items={[
              {key:"student",label:"Student ID",children:r.studentId},
              {key:"equipment",label:"Device ID",children:r.equipmentId},
              {key:"request",label:"Request ID nghiệp vụ",children:r.businessRequestId},
              {key:"before",label:"Trạng thái trước",children:r.beforeState},
              {key:"after",label:"Trạng thái sau",children:r.afterState},
              {key:"note",label:"Ghi chú kiểm tra",children:r.note},
            ]}/>,
          }}
          loading={q.isPending}
          dataSource={q.data?.items}
          locale={{ emptyText: empty }}
          scroll={{ x: 1200 }}
          pagination={{
            current: q.page + 1,
            total: q.data?.total,
            pageSize: q.size,
            onChange: (page) => q.update({ page: page - 1 }),
          }}
          columns={[
            { title: "Thời điểm", render: (_, r) => date(r.createdAt) },
            { title: "Vai trò", dataIndex: "actorType" },
            { title: "Người thực hiện", dataIndex: "actorId" },
            { title: "Hành động", dataIndex: "action" },
            {
              title: "Đối tượng",
              render: (_, r) => (
                <Space orientation="vertical" size={0}>
                  {r.entityType}
                  <Typography.Text type="secondary">
                    {r.entityId}
                  </Typography.Text>
                </Space>
              ),
            },
            { title: "Kết quả", render: (_, r) => <Status value={r.result} /> },
          ]}
        />
      </Card>
    </>
  );
}
