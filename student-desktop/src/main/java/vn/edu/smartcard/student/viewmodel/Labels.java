package vn.edu.smartcard.student.viewmodel;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;
public final class Labels {
 private Labels(){}
 private static final Map<String,String> STATES=Map.ofEntries(Map.entry("ACTIVE","Đang hoạt động"),Map.entry("AVAILABLE","Khả dụng"),Map.entry("RESERVED","Đã giữ chỗ"),Map.entry("BORROWED","Đang mượn"),Map.entry("MAINTENANCE","Bảo trì"),Map.entry("RETIRED","Ngừng sử dụng"),Map.entry("GOOD","Tốt"),Map.entry("DAMAGED","Hư hỏng"),Map.entry("LOST","Bị mất"),Map.entry("PENDING","Chờ duyệt / xử lý"),Map.entry("APPROVED","Đã duyệt, chờ bàn giao"),Map.entry("REJECTED","Bị từ chối"),Map.entry("FULFILLED","Đã bàn giao"),Map.entry("CANCELLED","Đã hủy"),Map.entry("EXPIRED","Hết hạn"),Map.entry("RETURNED","Đã trả"),Map.entry("COMPLETED","Đã tiếp nhận"),Map.entry("UNPAID","Chưa thanh toán"),Map.entry("PAID","Đã thanh toán"),Map.entry("RESOLVED","Đã xử lý"),Map.entry("OVERDUE","Quá hạn"),Map.entry("ISSUED_PENDING_VERIFICATION","Chờ xác thực lần đầu"),Map.entry("LOCKED","Bị khóa"),Map.entry("REVOKED","Đã thu hồi"));
 public static String state(String value){return value==null?"Chưa có":STATES.getOrDefault(value,"Trạng thái cần cập nhật");}
 public static String date(Instant value){return value==null?"—":DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(value);}
 public static String money(BigDecimal value){return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("vi-VN")).format(value==null?BigDecimal.ZERO:value);}
 public static String purpose(String value){return switch(value){case "BORROW_REQUEST"->"Gửi yêu cầu mượn";case "BORROW_HANDOVER"->"Xác thực nhận thiết bị";case "RETURN_REQUEST"->"Gửi yêu cầu trả";case "RETURN_CONFIRMATION"->"Xác thực bàn giao trả";default->"Giao dịch";};}
}
