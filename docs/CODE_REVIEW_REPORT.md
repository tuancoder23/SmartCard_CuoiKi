# Code review Giai đoạn 1–4 và kết quả xử lý Giai đoạn 5

Skill: `.agents/skills/code-review/SKILL.md`. Phạm vi theo yêu cầu người dùng: toàn bộ dự án, gồm phần đã commit và working tree Giai đoạn4. Mốc HEAD `a6a578f19e8cdf534f6d4370f5794026f56d846b`; hai hướng Standards/Spec được rà soát độc lập. Đây là findings trước sửa; trạng thái mới xem PHASE5_BUG_REPORT.md. Không tuyên bố đã chứng minh không còn lỗi khác.

## Standards

1. **P2 — token LOGIN đến sau close không được thu hồi.** StudentCoordinator.close shutdown revoke trước business cleanup. Vi phạm contract PHASE4_ARCHITECTURE: “Nếu token đăng nhập về sau logout, client không cài phiên và gửi thu hồi token vừa nhận”. Đã sửa B07 và thêm test close trong lúc verify đang chờ.
2. **P3 — possible Repeated Switches ở bộ lọc JavaFX.** MainController.statuses cho chọn RETURNED/LOST trong borrows nhưng loadPage luôn épBORROWED. Đây là heuristic Fowler, không phải vi phạm convention được công cụ áp đặt. Đã sửa lựa chọn sai B12; chưa refactor toàn bộ switches vì feature freeze.
3. **P2 — Agent đợi PIN trong exclusive.** CardWorker.SYNC_PROFILE giữ lease giữa prompt/HTTP; Windows có thể reset sau5s idle theo STUDENT_CARD_CONNECTION. Đã sửa B10; kết quả trên seam mô phỏng, native chưa chạy.
4. **P2 — response401 cũ xóa phiên Admin mới.** api/client.ts tự xóa session không kiểm tra token request. Possible Feature Envy là heuristic về vòng đời state; hành vi sai đã tái hiện bằng fetch mock. Đã sửa B06.
5. **P2 — giới hạn proof toàn purpose trước khi lọc target.** AdminReadModels.proofs không đáp ứng contract targetId của CARD_AGENT_API_SPECIFICATION. Đã sửa B11 và xác minh trên MySQL với101 proof target khác.

Không có CODING_STANDARDS/CONTRIBUTING riêng. Heuristic được phân biệt với vi phạm contract; không suy thiếu file convention thành lỗi dự án.

## Spec

1. **P2 — mutation5xx bị kết luận thất bại chắc chắn.** BackendApi và Coordinator giữ authenticated/clearPending theo BACKEND_ERROR, trái yêu cầu “Nếu request nghiệp vụ đã gửi và chưa rõ kết quả, không tự kết luận thất bại hoặc gửi lại”. Đã sửa B08. Unique constraint vẫn ngăn duplicate live request; không quy lỗi này thành bằng chứng duplicate record đã xảy ra.
2. **P2 — interval monitor hợp lệ nhưng phá heartbeat.** StudentConfig nhận interval lớn, CardConnectionManager đợi toàn interval trước keepalive, không phù hợp timeout/monitoring theo spec. Đã sửa B09; test mô phỏng idle deadline PASS, chưa nghiệm thu từng driver.
3. **P2 — search/filter thay trong lúc busy bị bỏ qua.** MainController.loadPage return trong khi input còn dùng được; UI có thể hiển thị dữ liệu không khớp lựa chọn. Trái yêu cầu search/category/filter/pagination. Đã sửa B12, TestFX controls PASS.
4. **P3 — list/detail thiếu submission time, reason và thông tin borrow/return.** RequestRow có dữ liệu nhưng DisplayRow thay reason bằng proof; borrow thiếu thời gian tương đối/current return. Trái yêu cầu hiển thị các trường này. Đã sửa B13; thời gian tương đối là ước tính, phí chính thức vẫn Backend.

Tổng review: **Standards5 findings, cao nhấtP2 về cleanup token; Spec4 findings, cao nhấtP2 về kết quả mutation chưa xác định**. Các lỗi mới về loader và artifact evidence ở Giai đoạn5 được ghi riêng trong bug report, không cộng trùng vào hai trục review ban đầu.
