import {
  App,
  Button,
  Card,
  Descriptions,
  Drawer,
  Form,
  Input,
  Modal,
  Select,
  Space,
  Table,
  Typography,
} from "antd";
import { PlusOutlined } from "@ant-design/icons";
import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { api } from "../api/client";
import type { Category, Equipment as EquipmentRow } from "../api/types";
import { useRows } from "../hooks/useRows";
import { ListToolbar } from "../components/ListToolbar";
import { empty, Failure, money, Status } from "../components/common";
import EquipmentEditor from "../features/EquipmentEditor";
import ActionDialog, { type ActionSpec } from "../features/ActionDialog";
import CategorySelect, { CategoryName } from "../components/CategorySelect";
export function Categories() {
  const q = useRows<Category>("categories");
  const [editor, setEditor] = useState<Category | null>();
  const [busy, setBusy] = useState(false);
  const { message } = App.useApp();
  const cache = useQueryClient();
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>Danh mục thiết bị</Typography.Title>
          <Typography.Text type="secondary">
            Phân nhóm phục vụ quản lý và tra cứu
          </Typography.Text>
        </div>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          onClick={() => setEditor(null)}
        >
          Thêm danh mục
        </Button>
      </div>
      <Card>
        <ListToolbar
          search={q.filters.search}
          status={q.filters.status}
          statuses={["ACTIVE"]}
          onChange={q.update}
          onReload={() => q.refetch()}
        />
        {q.error && <Failure error={q.error} retry={() => q.refetch()} />}
        <Table<Category>
          rowKey="id"
          loading={q.isPending}
          dataSource={q.data?.items}
          locale={{ emptyText: empty }}
          pagination={{
            current: q.page + 1,
            pageSize: q.size,
            total: q.data?.total,
            onChange: (page) => q.update({ page: page - 1 }),
          }}
          columns={[
            { title: "Tên danh mục", dataIndex: "name" },
            { title: "Mô tả", dataIndex: "description" },
            {
              title: "Trạng thái",
              render: (_, r) => <Status value={r.status} />,
            },
            {
              title: "Thiết bị",
              render: (_, r) => (
                <Link to={`/equipment?categoryId=${r.id}`}>Xem thiết bị →</Link>
              ),
            },
            {
              title: "Thao tác",
              render: (_, r) => (
                <Button size="small" onClick={() => setEditor(r)}>
                  Sửa
                </Button>
              ),
            },
          ]}
        />
      </Card>
      {editor !== undefined && (
        <Modal
          open
          title={
            editor ? "Cập nhật danh mục thiết bị" : "Thêm danh mục thiết bị"
          }
          onCancel={() => setEditor(undefined)}
          footer={null}
        >
          <Form
            initialValues={editor ?? undefined}
            layout="vertical"
            onFinish={async (values) => {
              setBusy(true);
              try {
                await api(
                  `/admin/equipment-categories${editor ? "/" + editor.id : ""}`,
                  {
                    method: editor ? "PUT" : "POST",
                    body: {
                      name: values.name,
                      description: values.description ?? "",
                    },
                  },
                );
                cache.invalidateQueries();
                message.success("Đã lưu danh mục.");
                setEditor(undefined);
              } catch (e) {
                message.error((e as Error).message);
              } finally {
                setBusy(false);
              }
            }}
          >
            <Form.Item
              name="name"
              label="Tên danh mục"
              rules={[
                { required: true, message: "Vui lòng nhập tên danh mục." },
                { max: 120, message: "Tối đa 120 ký tự." },
              ]}
            >
              <Input maxLength={120} />
            </Form.Item>
            <Form.Item name="description" label="Mô tả" rules={[{ max: 1000 }]}>
              <Input.TextArea maxLength={1000} />
            </Form.Item>
            <Button htmlType="submit" type="primary" loading={busy}>
              Lưu danh mục
            </Button>
          </Form>
        </Modal>
      )}
    </>
  );
}
export default function Equipment() {
  const q = useRows<EquipmentRow>("equipment");
  const [editor, setEditor] = useState<EquipmentRow | null>();
  const [detail, setDetail] = useState<EquipmentRow>();
  const [action, setAction] = useState<ActionSpec>();
  return (
    <>
      <div className="page-intro">
        <div>
          <Typography.Title level={2}>Quản lý thiết bị</Typography.Title>
          <Typography.Text type="secondary">
            Theo dõi khả dụng, tình trạng và vòng đời thiết bị
          </Typography.Text>
        </div>
        <Button
          type="primary"
          icon={<PlusOutlined />}
          onClick={() => setEditor(null)}
        >
          Thêm thiết bị
        </Button>
      </div>
      <Card>
        <ListToolbar
          search={q.filters.search}
          status={q.filters.status}
          statuses={[
            "AVAILABLE",
            "RESERVED",
            "BORROWED",
            "MAINTENANCE",
            "RETIRED",
            "LOST",
          ]}
          onChange={q.update}
          onReload={() => q.refetch()}
        >
          <CategorySelect
            label="Lọc danh mục"
            allowClear
            placeholder="Tất cả danh mục"
            value={q.filters.categoryId || undefined}
            onChange={(value) => q.update({ categoryId: value ?? "" })}
          />
        </ListToolbar>
        {q.error && <Failure error={q.error} />}
        <Table<EquipmentRow>
          rowKey="id"
          dataSource={q.data?.items}
          loading={q.isPending}
          locale={{ emptyText: empty }}
          scroll={{ x: 1000 }}
          pagination={{
            current: q.page + 1,
            total: q.data?.total,
            pageSize: q.size,
            onChange: (page) => q.update({ page: page - 1 }),
          }}
          columns={[
            { title: "Mã thiết bị", dataIndex: "equipmentCode" },
            { title: "Tên thiết bị", dataIndex: "name" },
            {
              title: "Danh mục",
              render: (_, r) => <CategoryName id={r.categoryId} />,
            },
            { title: "Serial", dataIndex: "serialNumber" },
            { title: "Giá trị", render: (_, r) => money(r.replacementValue) },
            {
              title: "Vật lý",
              render: (_, r) => <Status value={r.physicalCondition} />,
            },
            {
              title: "Nghiệp vụ",
              render: (_, r) => <Status value={r.status} />,
            },
            {
              title: "Thao tác",
              render: (_, r) => (
                <Space wrap>
                  <Button size="small" onClick={() => setDetail(r)}>
                    Chi tiết
                  </Button>
                  <Button
                    size="small"
                    disabled={["BORROWED", "RESERVED", "INSPECTION"].includes(
                      r.status,
                    )}
                    onClick={() => setEditor(r)}
                  >
                    Sửa
                  </Button>
                  <Button
                    size="small"
                    disabled={["BORROWED", "RESERVED", "INSPECTION"].includes(
                      r.status,
                    )}
                    onClick={() =>
                      setAction({
                        title: "Chuyển trạng thái thiết bị?",
                        path: `/admin/equipment/${r.id}/status`,
                        state: true,
                      })
                    }
                  >
                    Trạng thái
                  </Button>
                </Space>
              ),
            },
          ]}
        />
      </Card>
      {editor !== undefined && (
        <EquipmentEditor
          equipment={editor ?? undefined}
          onClose={() => setEditor(undefined)}
        />
      )}{" "}
      {action && (
        <ActionDialog action={action} onClose={() => setAction(undefined)} />
      )}{" "}
      {detail && (
        <Drawer open onClose={() => setDetail(undefined)} title={detail.name}>
          <Descriptions
            bordered
            column={1}
            items={[
              { key: "code", label: "Mã", children: detail.equipmentCode },
              { key: "serial", label: "Serial", children: detail.serialNumber },
              {
                key: "description",
                label: "Mô tả",
                children: detail.description,
              },
              {
                key: "value",
                label: "Giá trị",
                children: money(detail.replacementValue),
              },
              {
                key: "status",
                label: "Trạng thái",
                children: <Status value={detail.status} />,
              },
            ]}
          />
          <p>
            <Link
              to={`/history?equipmentId=${detail.id}`}
              onClick={() => setDetail(undefined)}
            >
              Xem lịch sử sử dụng →
            </Link>
          </p>
        </Drawer>
      )}
    </>
  );
}
