import { useQuery } from "@tanstack/react-query";
import { useSearchParams } from "react-router-dom";
import { api, query } from "../api/client";
import type { Page } from "../api/types";
export function useRows<T>(
  resource: string,
  fixed: Record<string, string> = {},
) {
  const [params, setParams] = useSearchParams();
  const page = Math.max(0, Number(params.get("page") ?? 0) || 0);
  const size = 20;
  const filters = {
    search: params.get("search") ?? "",
    status: params.get("status") ?? "",
    studentId: params.get("studentId") ?? "",
    equipmentId: params.get("equipmentId") ?? "",
    categoryId: params.get("categoryId") ?? "",
    from: params.get("from") ?? "",
    to: params.get("to") ?? "",
    overdue: params.get("overdue") ?? "",
    ...fixed,
  };
  const path = `/admin/views/${resource}${query({ ...filters, page, size })}`;
  const result = useQuery({
    queryKey: ["rows", path],
    queryFn: () => api<Page<T>>(path),
    refetchInterval: 15000,
  });
  const update = (changes: Record<string, string | number>) => {
    const next = new URLSearchParams(params);
    for (const [key, value] of Object.entries(changes)) {
      if (value === "") next.delete(key);
      else next.set(key, String(value));
    }
    if (changes.page === undefined) next.delete("page");
    setParams(next);
  };
  return { ...result, page, size, filters, update };
}
