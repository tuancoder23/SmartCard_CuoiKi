import { Select, Typography } from "antd";
import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { api, query } from "../api/client";
import type { Category, Page } from "../api/types";
export function CategoryName({ id }: { id: string }) {
  const q = useQuery({
    queryKey: ["category", id],
    queryFn: () => api<Category>(`/admin/equipment-categories/${id}`),
  });
  return (
    <Typography.Text>
      {q.data?.name ?? (q.error ? "Không tải được danh mục" : "Đang tải…")}
    </Typography.Text>
  );
}
export default function CategorySelect({
  value,
  onChange,
  id,
  placeholder = "Chọn danh mục",
  label = "Danh mục",
  allowClear = false,
}: {
  value?: string;
  onChange?: (value: string | undefined) => void;
  id?: string;
  placeholder?: string;
  label?: string;
  allowClear?: boolean;
}) {
  const [search, setSearch] = useState("");
  const q = useQuery({
    queryKey: ["category-options", search],
    queryFn: () =>
      api<Page<Category>>(
        `/admin/views/categories${query({ search, status: "ACTIVE", size: 30 })}`,
      ),
  });
  const selected = useQuery({
    queryKey: ["category", value],
    queryFn: () => api<Category>(`/admin/equipment-categories/${value}`),
    enabled: !!value,
  });
  const categories = [...(q.data?.items ?? [])];
  if (selected.data && !categories.some((c) => c.id === selected.data!.id))
    categories.unshift(selected.data);
  return (
    <Select
      id={id}
      aria-label={label}
      style={{ minWidth: 210 }}
      value={value || undefined}
      allowClear={allowClear}
      placeholder={placeholder}
      loading={q.isPending}
      showSearch={{ filterOption: false, onSearch: setSearch }}
      options={categories.map((c) => ({ value: c.id, label: c.name }))}
      onChange={onChange}
      notFoundContent={
        q.error ? "Không tải được danh mục" : "Không có danh mục phù hợp"
      }
    />
  );
}
