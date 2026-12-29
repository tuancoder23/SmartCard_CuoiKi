import {
  App,
  Alert,
  Button,
  Form,
  Input,
  Modal,
  Select,
  Space,
  Upload,
  Image,
} from "antd";
import { UploadOutlined } from "@ant-design/icons";
import { useEffect, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { api } from "../api/client";
import type { Student, StudentInput } from "../api/types";
export function validatePhoto(file: File) {
  if (!["image/jpeg", "image/png"].includes(file.type))
    return "Chỉ chấp nhận ảnh JPEG hoặc PNG.";
  if (file.size > 8 * 1024 * 1024) return "Ảnh gốc tối đa 8 MiB.";
  return null;
}
const fields: [keyof StudentInput, string, number][] = [
  ["studentCode", "Mã sinh viên", 40],
  ["fullName", "Họ và tên", 160],
  ["className", "Lớp", 80],
  ["faculty", "Khoa", 160],
  ["email", "Email", 160],
  ["phoneNumber", "Số điện thoại", 40],
];
export default function StudentEditor({
  student,
  onClose,
  onSaved,
}: {
  student?: Student;
  onClose: () => void;
  onSaved?: () => void;
}) {
  const [form] = Form.useForm<StudentInput>();
  const [busy, setBusy] = useState(false);
  const [file, setFile] = useState<File>();
  const [preview, setPreview] = useState<string>();
  const [saved, setSaved] = useState<Student>();
  const { message } = App.useApp();
  const cache = useQueryClient();
  useEffect(() => {
    if (file) {
      const url = URL.createObjectURL(file);
      setPreview(url);
      return () => URL.revokeObjectURL(url);
    }
  }, [file]);
  const submit = async (values: StudentInput) => {
    setBusy(true);
    try {
      const existing = saved ?? student;
      const row = await api<Student>(
        `/admin/students${existing ? "/" + existing.id : ""}`,
        { method: existing ? "PUT" : "POST", body: values },
      );
      setSaved(row);
      if (file) {
        const data = new FormData();
        data.append("file", file);
        await api(`/admin/students/${row.id}/photo`, {
          method: "POST",
          body: data,
        });
      }
      await cache.invalidateQueries();
      message.success("Đã lưu hồ sơ sinh viên.");
      onSaved?.();
      onClose();
    } catch (e) {
      message.error(e instanceof Error ? e.message : "Không lưu được hồ sơ.");
    } finally {
      setBusy(false);
    }
  };
  return (
    <Modal
      open
      title={student ? "Cập nhật sinh viên" : "Thêm sinh viên"}
      width={760}
      onCancel={onClose}
      footer={null}
      maskClosable={!busy}
      destroyOnHidden
    >
      <Form
        form={form}
        initialValues={student}
        layout="vertical"
        onFinish={submit}
      >
        <div className="form-grid">
          {fields.map(([key, label, max]) => (
            <Form.Item
              key={key}
              name={key}
              label={label}
              rules={[
                {
                  required: true,
                  message: `Vui lòng nhập ${label.toLowerCase()}.`,
                },
                { max, message: `Tối đa ${max} ký tự.` },
                ...(key === "email"
                  ? [{ type: "email" as const, message: "Email không hợp lệ." }]
                  : []),
                ...(key === "studentCode"
                  ? [
                      {
                        pattern: /^[A-Za-z0-9_-]+$/,
                        message: "Chỉ dùng chữ ASCII, số, _ và -.",
                      },
                    ]
                  : []),
              ]}
            >
              <Input maxLength={max} />
            </Form.Item>
          ))}
          <Form.Item
            name="dateOfBirth"
            label="Ngày sinh"
            rules={[
              { required: true, message: "Vui lòng chọn ngày sinh." },
              {
                validator: (_, value) =>
                  value && value >= new Date().toISOString().slice(0, 10)
                    ? Promise.reject(new Error("Ngày sinh phải trước hôm nay."))
                    : Promise.resolve(),
              },
            ]}
          >
            <Input type="date" />
          </Form.Item>
          <Form.Item
            name="gender"
            label="Giới tính"
            rules={[{ required: true, message: "Vui lòng chọn giới tính." }]}
          >
            <Select
              options={[
                { value: "0", label: "Nữ" },
                { value: "1", label: "Nam" },
                { value: "2", label: "Khác" },
              ]}
            />
          </Form.Item>
        </div>
        <Space orientation="vertical">
          <Upload
            accept="image/jpeg,image/png"
            maxCount={1}
            beforeUpload={(candidate) => {
              const error = validatePhoto(candidate);
              if (error) {
                message.error(error);
                return Upload.LIST_IGNORE;
              }
              setFile(candidate);
              return false;
            }}
            onRemove={() => {
              setFile(undefined);
              setPreview(undefined);
            }}
          >
            <Button icon={<UploadOutlined />}>Chọn ảnh gốc JPEG / PNG</Button>
          </Upload>
          {preview && (
            <Image src={preview} width={100} alt="Ảnh sinh viên xem trước" />
          )}
          <Alert
            type="info"
            showIcon
            title="Ảnh gốc: tối đa 8 MiB, 16 triệu pixel"
            description="Ảnh được lưu nguyên bản tại Backend. Card Agent chỉ nén bản ghi xuống chip tối đa 4096 byte khi phát hành hoặc đồng bộ."
          />
          {saved && (
            <Alert
              type="warning"
              title="Hồ sơ đã được tạo. Nếu tải ảnh lỗi, bấm lưu để cập nhật đúng hồ sơ này."
            />
          )}
        </Space>
        <div className="modal-actions">
          <Button onClick={onClose}>Hủy</Button>
          <Button htmlType="submit" type="primary" loading={busy}>
            Lưu hồ sơ
          </Button>
        </div>
      </Form>
    </Modal>
  );
}
