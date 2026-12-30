import { session } from "../security/session";
const base = (import.meta.env.VITE_API_BASE_URL ?? "/api/v1").replace(
  /\/$/,
  "",
);
const messages: Record<string, string> = {
  INVALID_CREDENTIALS: "Tên đăng nhập hoặc mật khẩu không đúng.",
  LOGIN_RATE_LIMITED:
    "Bạn đã thử quá nhiều lần. Vui lòng đợi rồi đăng nhập lại.",
  SESSION_INVALID: "Phiên làm việc đã hết hạn. Vui lòng đăng nhập lại.",
  STUDENT_ALREADY_HAS_LIVE_CARD:
    "Sinh viên đã có thẻ hoặc phiên phát hành đang hoạt động.",
  STUDENT_PHOTO_REQUIRED: "Hãy bổ sung ảnh sinh viên trước khi phát hành.",
  CARD_PROFILE_FIELD_TOO_LONG:
    "Dữ liệu hồ sơ vượt giới hạn byte trên thẻ. Vui lòng kiểm tra lại.",
  TRANSACTION_PROOF_REQUIRED: "Cần bằng chứng xác thực mới từ sinh viên.",
  AGENT_BUSY: "Agent đang xử lý một tác vụ khác.",
  ISSUANCE_RECONCILIATION_REQUIRED:
    "Phiên này đã từng ghi thẻ. Hãy đối soát thay vì phát hành lại.",
  ISSUANCE_RECEIPT_UNAVAILABLE:
    "Chưa có fingerprint đã ghi nhận. Cần kiểm tra biên nhận cục bộ, không được ghi đè thẻ.",
  EXCEPTION_REQUIRES_UNAVAILABLE_CARD:
    "Chỉ trả ngoại lệ khi thẻ hoặc quyền sinh viên không còn khả dụng.",
  EQUIPMENT_IN_WORKFLOW:
    "Thiết bị đang trong quy trình mượn/trả, không thể sửa trạng thái.",
  AGENT_OFFLINE: "Agent chưa kết nối hoặc phiên pairing đã hết hạn.",
  CARD_NOT_READY: "Reader chưa có thẻ sẵn sàng. Kiểm tra kết nối và đọc trạng thái Applet.",
  AGENT_REVOKED: "Thiết bị đã bị thu hồi. Cần Admin phê duyệt đăng ký lại.",
  DEVICE_CREDENTIAL_EXPIRED: "Đăng ký thiết bị đã hết hạn. Chạy RegisterTrustedAgent.ps1 và dùng mã ghép đôi mới.",
  CARD_CONTEXT_MISMATCH: "Thẻ kết nối không khớp ngữ cảnh tác vụ.",
  PUBLIC_KEY_IMMUTABLE: "Khóa công khai đã đăng ký không thể thay thế.",
};
const statuses: Record<number, string> = {
  400: "Dữ liệu chưa hợp lệ. Vui lòng kiểm tra các trường.",
  401: "Phiên làm việc không hợp lệ. Vui lòng đăng nhập lại.",
  403: "Bạn không có quyền thực hiện thao tác này.",
  404: "Không tìm thấy dữ liệu yêu cầu.",
  409: "Trạng thái đã thay đổi hoặc điều kiện nghiệp vụ chưa đáp ứng. Hãy tải lại dữ liệu.",
  413: "Tệp tải lên vượt dung lượng cho phép.",
  429: "Quá nhiều yêu cầu. Vui lòng thử lại sau.",
  500: "Máy chủ gặp lỗi. Vui lòng thử lại sau.",
};
export class ApiError extends Error {
  constructor(
    public status: number,
    public code: string,
  ) {
    super(
      messages[code] ??
        statuses[status] ??
        "Không thể kết nối máy chủ. Vui lòng thử lại.",
    );
  }
}
export async function api<T>(
  path: string,
  options: {
    method?: string;
    body?: unknown;
    token?: string;
    blob?: boolean;
  } = {},
): Promise<T> {
  const headers: Record<string, string> = {};
  const token = options.token ?? session.get()?.token;
  if (token) headers.Authorization = `Bearer ${token}`;
  const body =
    options.body instanceof FormData
      ? options.body
      : options.body === undefined
        ? undefined
        : JSON.stringify(options.body);
  if (body !== undefined && !(body instanceof FormData))
    headers["Content-Type"] = "application/json";
  let response: Response;
  try {
    response = await fetch(`${base}${path}`, {
      method: options.method ?? "GET",
      headers,
      body,
      signal: AbortSignal.timeout(15000),
      credentials: "omit",
      cache: "no-store",
      redirect: "error",
    });
  } catch {
    throw new ApiError(0, "NETWORK_ERROR");
  }
  if (!response.ok) {
    let code = "";
    try {
      code = (await response.json()).code ?? "";
    } catch {
      /* Never show HTML, stack traces or arbitrary server messages. */
    }
    if (response.status === 401 && token && session.get()?.token === token)
      session.set(null);
    throw new ApiError(response.status, code);
  }
  if (options.blob) return (await response.blob()) as T;
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}
export function query(params: Record<string, string | number | undefined>) {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params))
    if (value !== undefined && value !== "") search.set(key, String(value));
  return `?${search}`;
}
