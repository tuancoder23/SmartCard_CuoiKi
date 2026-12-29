import { App, Button, Form, Input, InputNumber, Modal, Select } from "antd";
import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api } from "../api/client";
import type { Category, Equipment, EquipmentInput } from "../api/types";
import { Failure } from "../components/common";
import CategorySelect from "../components/CategorySelect";
export default function EquipmentEditor({
  equipment,
  onClose,
}: {
  equipment?: Equipment;
  onClose: () => void;
}) {
  const [busy, setBusy] = useState(false);
  const cache = useQueryClient();
  const { message } = App.useApp();
  const save = async (values: EquipmentInput) => {
    setBusy(true);
    try {
      await api(`/admin/equipment${equipment ? "/" + equipment.id : ""}`, {
        method: equipment ? "PUT" : "POST",
        body: { ...values, description: values.description ?? "" },
      });
      await cache.invalidateQueries();
      message.success("Đã lưu thiết bị.");
      onClose();
    } catch (e) {
      message.error((e as Error).message);
    } finally {
      setBusy(false);
    }
  };
  return (
    <Modal
      open
      title={equipment ? "Cập nhật thiết bị" : "Thêm thiết bị"}
      onCancel={onClose}
      footer={null}
      width={720}
      destroyOnHidden
    >
      <Form
        layout="vertical"
        initialValues={
          equipment ?? { physicalCondition: "GOOD", replacementValue: 0 }
        }
        onFinish={save}
      >
        <div className="form-grid">
          {[
            ["equipmentCode", "Mã thiết bị", 60],
            ["name", "Tên thiết bị", 160],
            ["serialNumber", "Số serial", 120],
          ].map(([name, label, max]) => (
            <Form.Item
              key={name}
              name={name}
              label={label}
              rules={[
                { required: true, message: `Vui lòng nhập ${label}.` },
                { max: Number(max), message: `Tối đa ${max} ký tự.` },
              ]}
            >
              <Input maxLength={Number(max)} />
            </Form.Item>
          ))}
          <Form.Item
            name="categoryId"
            label="Danh mục"
            rules={[{ required: true, message: "Vui lòng chọn danh mục." }]}
          >
            <CategorySelect />
          </Form.Item>
          <Form.Item
            name="replacementValue"
            label="Giá trị thay thế (VND)"
            rules={[{ required: true, message: "Vui lòng nhập giá trị." }]}
          >
            <InputNumber
              min={0}
              max={999999999999.99}
              precision={2}
              style={{ width: "100%" }}
            />
          </Form.Item>
          <Form.Item
            name="physicalCondition"
            label="Tình trạng vật lý"
            rules={[{ required: true }]}
          >
            <Select
              options={[
                { value: "GOOD", label: "Tốt" },
                { value: "DAMAGED", label: "Hư hỏng" },
              ]}
            />
          </Form.Item>
        </div>
        <Form.Item
          name="description"
          label="Mô tả"
          rules={[{ max: 2000, message: "Tối đa 2000 ký tự." }]}
        >
          <Input.TextArea rows={3} maxLength={2000} />
        </Form.Item>
        <div className="modal-actions">
          <Button onClick={onClose}>Hủy</Button>
          <Button htmlType="submit" type="primary" loading={busy}>
            Lưu thiết bị
          </Button>
        </div>
      </Form>
    </Modal>
  );
}
