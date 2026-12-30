import { Button, Input, Select, Space } from "antd";
import { ReloadOutlined, SearchOutlined } from "@ant-design/icons";
import { labels } from "./common";
export function ListToolbar({
  search,
  status,
  statuses,
  onChange,
  onReload,
  children,
}: {
  search: string;
  status: string;
  statuses?: string[];
  onChange: (changes: Record<string, string>) => void;
  onReload: () => void;
  children?: React.ReactNode;
}) {
  return (
    <div className="list-toolbar">
      <Space wrap className="toolbar-filters">
        <Input.Search
          key={search}
          defaultValue={search}
          placeholder="Tìm theo mã, tên…"
          aria-label="Tìm kiếm"
          allowClear
          prefix={<SearchOutlined />}
          onSearch={(value) => onChange({ search: value })}
          className="toolbar-search"
        />
        {statuses && (
          <Select
            aria-label="Lọc trạng thái"
            value={status || undefined}
            placeholder="Tất cả trạng thái"
            allowClear
            style={{ minWidth: 210 }}
            options={statuses.map((value) => ({
              value,
              label: labels[value] ?? value,
            }))}
            onChange={(value) => onChange({ status: value ?? "" })}
          />
        )}
        <Button icon={<ReloadOutlined />} onClick={onReload}>
          Tải lại
        </Button>
      </Space>
      <Space wrap className="toolbar-actions">
        {children}
      </Space>
    </div>
  );
}
