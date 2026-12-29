import {
  App,
  Button,
  Card,
  Descriptions,
  Drawer,
  Space,
  Table,
  Tabs,
  Typography,
} from "antd";
import { PlusOutlined } from "@ant-design/icons";
import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api, query } from "../api/client";
import type {
  Student,
  StudentRow,
  Page,
  CardRow,
  BorrowRow,
  RecordRow,
  ViolationRow,
} from "../api/types";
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
import StudentEditor from "../features/StudentEditor";
import IssuanceWizard from "../features/IssuanceWizard";
import ActionDialog, { type ActionSpec } from "../features/ActionDialog";
type Related = CardRow | BorrowRow | RecordRow | ViolationRow;
function RelatedRows({
  studentId,
  resource,
  status,
}: {
  studentId: string;
  resource: string;
  status?: string;
}) {
  const [page, setPage] = useState(0);
  const q = useQuery({
    queryKey: ["related", studentId, resource, status, page],
    queryFn: () =>
      api<Page<Related>>(
        `/admin/views/${resource}${query({ studentId, status, page, size: 10 })}`,
      ),
  });
  if (q.error) return <Failure error={q.error} />;
  return (
    <Table
      rowKey={(r) =>
        "card" in r
          ? r.card.id
          : "request" in r
            ? r.request.id
            : "record" in r
              ? r.record.id
              : r.violation.id
      }
      loading={q.isPending}
      dataSource={q.data?.items}
      locale={{ emptyText: empty }}
      pagination={{
        current: page + 1,
        pageSize: 10,
        total: q.data?.total,
        onChange: (n) => setPage(n - 1),
      }}
      columns={[
        {
          title: "Đối tượng",
          render: (_, r) =>
            "card" in r
              ? r.card.cardId
              : "equipment" in r
                ? r.equipment.name
                : r.borrow.equipment.name,
        },
        {
          title: "Trạng thái",
          render: (_, r) => (
            <Status
              value={
                "card" in r
                  ? r.card.status
                  : "request" in r
                    ? r.request.status
                    : "record" in r
                      ? r.record.status
                      : r.violation.paymentStatus
              }
            />
          ),
        },
        {
          title: "Thông tin",
          render: (_, r) =>
            "card" in r
              ? `Đồng bộ v${r.card.syncedProfileVersion}`
              : "request" in r
                ? r.request.reason
                : "record" in r
                  ? `Mượn ${date(r.record.borrowedAt)} · Trả ${date(r.record.returnedAt)}`
                  : money(r.violation.compensationFee),
        },
      ]}
    />
  );
}
export function StudentDetail({
  student,
  onClose,
}: {
  student: Student;
  onClose: () => void;
}) {
  return (
    <Drawer
      open
      onClose={onClose}
      size="large"
      title={`${student.studentCode} · ${student.fullName}`}
    >
      <Tabs
        items={[
          {
            key: "profile",
            label: "Hồ sơ",
            children: (
              <Space orientation="vertical">
                <Photo
                  studentId={student.id}
                  version={student.profileVersion}
                />
                <Descriptions
                  column={1}
                  bordered
                  items={Object.entries({
                    studentCode: "Mã sinh viên",
                    fullName: "Họ và tên",
                    dateOfBirth: "Ngày sinh",
                    gender: "Giới tính",
                    className: "Lớp",
                    faculty: "Khoa",
                    email: "Email",
                    phoneNumber: "Điện thoại",
                    profileVersion: "Phiên bản hồ sơ",
                  }).map(([key, label]) => ({
                    key,
                    label,
                    children:
                      key === "gender"
                        ? ["Nữ", "Nam", "Khác"][Number(student.gender)]
                        : String(student[key as keyof Student] ?? "—"),
                  }))}
                />
              </Space>
            ),
          },
          {
            key: "cards",
            label: "Smart Card",
            children: <RelatedRows resource="cards" studentId={student.id} />,
          },
          {
            key: "requests",
            label: "Yêu cầu mượn",
            children: (
              <RelatedRows resource="borrow-requests" studentId={student.id} />
            ),
          },
          {
            key: "open",
            label: "Đang mượn",
            children: (
              <RelatedRows
                resource="borrow-records"
                status="BORROWED"
                studentId={student.id}
              />
            ),
          },
          {
            key: "history",
            label: "Lịch sử",
            children: (
              <RelatedRows resource="borrow-records" studentId={student.id} />
            ),
          },
          {
            key: "violations",
            label: "Vi phạm",
            children: (
              <RelatedRows resource="violations" studentId={student.id} />
            ),
          },
        ]}
      />
    </Drawer>
  );
}
export default function Students() {
  const q = useRows<StudentRow>("students");
  const [editor, setEditor] = useState<Student | null>();
  const [detail, setDetail] = useState<Student>();
  const [issue, setIssue] = useState<Student>();
  const [action, setAction] = useState<ActionSpec>();
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>Quản lý sinh viên</Typography.Title>
          <Typography.Text type="secondary">
            Hồ sơ, ảnh gốc và danh tính Smart Card
          </Typography.Text>
        </div>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          onClick={() => setEditor(null)}
        >
          Thêm sinh viên
        </Button>
      </div>
      <Card>
        <ListToolbar
          search={q.filters.search}
          status={q.filters.status}
          statuses={["ACTIVE", "BLOCKED"]}
          onChange={q.update}
          onReload={() => q.refetch()}
        />
        {q.error && <Failure error={q.error} />}
        <Table<StudentRow>
          rowKey={(r) => r.student.id}
          loading={q.isPending}
          dataSource={q.data?.items}
          scroll={{ x: 1250 }}
          locale={{ emptyText: empty }}
          pagination={{
            current: q.page + 1,
            total: q.data?.total,
            pageSize: q.size,
            onChange: (page) => q.update({ page: page - 1 }),
          }}
          columns={[
            {
              title: "Sinh viên",
              width: 250,
              render: (_, r) => (
                <Space>
                  <Photo
                    studentId={r.student.id}
                    version={r.student.profileVersion}
                  />
                  <StudentName
                    code={r.student.studentCode}
                    name={r.student.fullName}
                  />
                </Space>
              ),
            },
            { title: "Ngày sinh", render: (_, r) => r.student.dateOfBirth },
            {
              title: "Giới tính",
              render: (_, r) => ["Nữ", "Nam", "Khác"][Number(r.student.gender)],
            },
            {
              title: "Lớp / Khoa",
              render: (_, r) => (
                <Space orientation="vertical" size={0}>
                  {r.student.className}
                  <Typography.Text type="secondary">
                    {r.student.faculty}
                  </Typography.Text>
                </Space>
              ),
            },
            {
              title: "Sinh viên",
              render: (_, r) => <Status value={r.student.status} />,
            },
            {
              title: "Smart Card",
              render: (_, r) => <Status value={r.cards[0]?.status} />,
            },
            {
              title: "Thao tác",
              width: 260,
              render: (_, r) => (
                <Space wrap>
                  <Button size="small" onClick={() => setDetail(r.student)}>
                    Chi tiết
                  </Button>
                  <Button size="small" onClick={() => setEditor(r.student)}>
                    Sửa
                  </Button>
                  <Button
                    size="small"
                    disabled={
                      r.student.status !== "ACTIVE" ||
                      r.cards.some((c) =>
                        [
                          "ISSUING",
                          "ISSUED_PENDING_VERIFICATION",
                          "ACTIVE",
                          "LOCKED",
                        ].includes(c.status),
                      )
                    }
                    onClick={() => setIssue(r.student)}
                  >
                    Phát hành thẻ
                  </Button>
                  <Button
                    size="small"
                    danger={r.student.status === "ACTIVE"}
                    onClick={() =>
                      setAction({
                        title:
                          r.student.status === "ACTIVE"
                            ? "Khóa quyền sinh viên?"
                            : "Mở quyền sinh viên?",
                        path: `/admin/students/${r.student.id}/status`,
                        body: {
                          status:
                            r.student.status === "ACTIVE"
                              ? "BLOCKED"
                              : "ACTIVE",
                        },
                      })
                    }
                  >
                    {r.student.status === "ACTIVE" ? "Khóa quyền" : "Mở quyền"}
                  </Button>
                </Space>
              ),
            },
          ]}
        />
      </Card>
      {editor !== undefined && (
        <StudentEditor
          student={editor ?? undefined}
          onClose={() => setEditor(undefined)}
        />
      )}{" "}
      {detail && (
        <StudentDetail student={detail} onClose={() => setDetail(undefined)} />
      )}{" "}
      {issue && (
        <IssuanceWizard student={issue} onClose={() => setIssue(undefined)} />
      )}{" "}
      {action && (
        <ActionDialog action={action} onClose={() => setAction(undefined)} />
      )}
    </>
  );
}
