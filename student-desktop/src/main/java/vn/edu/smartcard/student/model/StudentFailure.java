package vn.edu.smartcard.student.model;

/** Safe localized failures: never includes request bodies, APDU data or credentials. */
public final class StudentFailure extends RuntimeException {
    private final String code;
    private final int triesRemaining;
    public StudentFailure(String code) { this(code,-1); }
    public StudentFailure(String code,int triesRemaining) { super(message(code,triesRemaining));this.code=code;this.triesRemaining=triesRemaining; }
    public String code(){return code;}
    public int triesRemaining(){return triesRemaining;}
    private static String message(String code,int tries){return switch(code){
        case "PIN_FORMAT" -> "PIN phải gồm đúng 6 chữ số ASCII từ 0 đến 9.";
        case "PIN_MISMATCH" -> "Hai lần nhập PIN mới chưa khớp.";
        case "PIN_UNCHANGED" -> "PIN mới phải khác PIN hiện tại.";
        case "DEFAULT_PIN_FORBIDDEN" -> "Không được đổi PIN về 123456.";
        case "PIN_INCORRECT" -> "PIN không đúng. Thẻ còn "+tries+" lần thử.";
        case "PIN_BLOCKED" -> "PIN đã bị khóa. Liên hệ Admin để cấp lại thẻ; không có chức năng reset PIN.";
        case "NO_READER" -> "Chưa tìm thấy đầu đọc. Hãy kết nối reader rồi tải lại danh sách.";
        case "CARD_ABSENT" -> "Chưa có thẻ trong đầu đọc đã chọn.";
        case "CARD_UNISSUED" -> "Thẻ chưa phát hành hoặc đang ghi dở. Liên hệ Admin.";
        case "CARD_LOCKED" -> "Chip đang bị khóa. Liên hệ Admin.";
        case "WRONG_APPLET" -> "Thẻ chưa cài đúng Applet của hệ thống.";
        case "READER_BUSY" -> "Đầu đọc đang được tiến trình khác sử dụng. Hãy đóng công cụ đang giữ thẻ.";
        case "CARD_REMOVED" -> "Mất kết nối hoặc thẻ đã được rút. Kết nối lại và xác thực lại.";
        case "CARD_MISMATCH" -> "Danh tính thẻ không khớp phiên đăng nhập. Hãy kết nối và đăng nhập lại.";
        case "FIRST_CHANGE_REQUIRED" -> "Cần đổi PIN lần đầu trước khi đọc dữ liệu hoặc thực hiện giao dịch.";
        case "STALE_SESSION" -> "Phiên đã thay đổi. Kết quả cũ được bỏ qua; hãy xác thực lại.";
        case "AUTH_REQUIRED","SESSION_INVALID","AUTHENTICATION_REQUIRED" -> "Phiên không còn hợp lệ. Vui lòng đăng nhập lại bằng thẻ.";
        case "BUSY" -> "Ứng dụng đang xử lý một thao tác. Vui lòng đợi kết quả.";
        case "NETWORK_ERROR" -> "Không kết nối được Backend. Kiểm tra mạng và địa chỉ máy chủ.";
        case "OUTCOME_UNKNOWN" -> "Chưa xác định được kết quả giao dịch. Không gửi lại; hãy đăng nhập lại và tra cứu trạng thái từ Backend.";
        case "CHANGE_OUTCOME_UNKNOWN" -> "Đổi PIN bị gián đoạn. Không tự gửi lại hoặc thử lần lượt hai PIN; kết nối lại và xác thực có kiểm soát.";
        case "FORBIDDEN" -> "Phiên này không có quyền truy cập dữ liệu yêu cầu.";
        case "NOT_FOUND" -> "Không tìm thấy dữ liệu. Thẻ có thể chưa được đăng ký tại Backend.";
        case "CARD_NOT_ACTIVE","CARD_EXPIRED" -> "Thẻ không còn hoạt động hoặc đã hết hạn tại Backend. Liên hệ Admin.";
        case "STUDENT_NOT_ACTIVE" -> "Quyền sử dụng của sinh viên đang bị khóa.";
        case "BORROW_LIMIT_EXCEEDED" -> "Đã đạt giới hạn thiết bị mượn hoặc giữ chỗ.";
        case "OVERDUE_EQUIPMENT" -> "Có thiết bị chưa trả đã quá hạn; chưa thể mượn thêm.";
        case "UNPAID_COMPENSATION" -> "Có khoản bồi thường chưa thanh toán; chưa thể mượn thêm.";
        case "EQUIPMENT_UNAVAILABLE" -> "Thiết bị không còn khả dụng. Hãy tải lại danh sách.";
        case "INVALID_BORROW_PERIOD","INVALID_BORROW_REQUEST" -> "Lý do hoặc thời hạn mượn chưa hợp lệ theo chính sách Backend.";
        case "CHALLENGE_EXPIRED" -> "Bằng chứng đã hết hạn. Hãy tạo challenge mới và nhập lại PIN.";
        case "CHALLENGE_ALREADY_USED","CHALLENGE_PURPOSE_MISMATCH","CHALLENGE_PURPOSE_OR_TARGET_MISMATCH","CHALLENGE_CONTEXT_INVALID","TRANSACTION_CONTEXT_MISMATCH" -> "Bằng chứng giao dịch không còn phù hợp. Hãy tải lại trạng thái và xác thực lại.";
        case "INVALID_PROFILE" -> "Hồ sơ TLV hoặc ảnh trên thẻ không hợp lệ. Dừng đọc và liên hệ Admin.";
        case "BACKEND_ERROR" -> "Backend chưa xử lý được yêu cầu. Vui lòng tải lại sau.";
        case "VALIDATION" -> "Vui lòng kiểm tra các trường bắt buộc và thời hạn giao dịch.";
        case "APDU_DENIED" -> "Thẻ từ chối thao tác. Cần xác thực lại và kiểm tra trạng thái thẻ.";
        default -> "Điều kiện hoặc trạng thái đã thay đổi. Hãy tải lại dữ liệu trước khi tiếp tục.";
    };}
}
