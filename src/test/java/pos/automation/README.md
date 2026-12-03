# Automation Selenium

Nhánh: `test/sprint2-automation`. Mỗi file `Sprint2*Test.java` chứa một kịch bản độc lập;
`Sprint2Support.java` chỉ chứa fixture và thao tác dùng chung. Các automation cũ được giữ nguyên.

## Chạy

Cần JDK 21 trở lên, Maven, Node.js và Chrome. Tại thư mục gốc `POS-Supermarket`,
chạy `npm.cmd ci` một lần để cài TypeScript nếu chưa có `node_modules`.
Thiết lập `JAVA_HOME` đến JDK nếu Java chưa có trong PATH.
Selenium Manager tự tìm/tải ChromeDriver; lần đầu cần kết nối Internet.

```powershell
# Chỉ bộ Sprint 2 mới, hiện cửa sổ Chrome
mvn.cmd -B -Pautomation "-Dtest=Sprint2*Test" test

# Chạy nhanh trong nền
mvn.cmd -B -Pautomation "-Dtest=Sprint2*Test" "-Dautomation.headless=true" test

# Một kịch bản; làm chậm các bước để xem trình diễn
mvn.cmd -B -Pautomation "-Dtest=Sprint2PromotionCanceledTest" "-Dautomation.delay.ms=1000" test

# Chạy cùng tất cả automation cũ
mvn.cmd -B -Pautomation test

# Unit/controller test thông thường, không tự mở trình duyệt
mvn.cmd -B test
```

Lệnh chạy chung vẫn cần cấu hình `application-local.properties` / các biến `POS_DB_*`
và tài khoản `POS_TEST_*` mà automation cũ sử dụng. Các test cũ tiếp tục chạy trên
database local của chúng và có thể tạo/thay đổi dữ liệu. Bộ Sprint 2 mới tự khởi động
ứng dụng trên cổng ngẫu nhiên, dùng H2 trong bộ nhớ, tạo tài khoản/ca/sản phẩm riêng,
không sử dụng tài khoản thật hay database `pos`. Không chạy các kịch bản Sprint 2 song song:
chúng dùng chung database và đặt lại fixture trước mỗi ca.

## Kịch bản

| File (thêm đuôi `.java`) | Phạm vi |
|---|---|
| Sprint2CreatePromotionTest | TU-32-01: tạo lịch tương lai |
| Sprint2EditPromotionTest | TU-33-01: sửa phần trăm chương trình tương lai |
| Sprint2OverlappingPromotionTest | TU-32-26: từ chối lịch trùng hoàn toàn |
| Sprint2PromotionCancelTest | TU-33-08/09: hủy và kiểm tra đơn mới lấy giá gốc |
| Sprint2AutoPromotionTest | TU-34-01/02: tự giảm khi quét, quét lại tăng số lượng |
| Sprint2PromotionExpiredTest | TU-34-22: hết hạn khi đang mở thanh toán |
| Sprint2PromotionCanceledTest | TU-34-23: Quản lý hủy trong phiên Chrome riêng |
| Sprint2CouponPaymentTest | TU-38-01/21: áp coupon, thanh toán, hóa đơn và trừ tồn |
| Sprint2DirectDiscountTest | TU-38-12: giảm bằng tiền trong hạn mức |
| Sprint2ApprovalRequiredTest | TU-38-17: vượt hạn mức thiếu người duyệt |
| Sprint2ManagerApprovalTest | TU-38-18: đăng nhập Quản lý thật trước khi kiểm tra duyệt |
| Sprint2ApprovalWrongPasswordTest | TU-38-19: sai mật khẩu duyệt |
| Sprint2CouponExpiredTest | TU-38-27: coupon hết hạn trước xác nhận |
| Sprint2CouponDisabledTest | TU-38-28: Quản lý tắt coupon trong phiên Chrome riêng |
| Sprint2DeleteStoppedProductTest | TU-31-06: xóa sản phẩm ngừng bán chưa có tham chiếu |
| Sprint2DeleteReferencedProductTest | TU-31-23: chặn xóa khi coupon tham chiếu |
| Sprint2PromotionAccessTest | TU-32-24: từ chối Thu ngân vào quản lý khuyến mãi |

Đây là 17 kịch bản tự động, không phải chuyển toàn bộ 135 ca trong Google Doc.
Mỗi test kiểm tra kết quả mong đợi; không đánh dấu PASS theo duyệt hoặc đảo assertion
để che lỗi. Năm ca hồi quy có thể FAIL cho đến khi sửa ứng dụng.

## Dữ liệu và giới hạn

Thao tác nghiệp vụ được chạy qua giao diện Chrome thật, Security, controller,
service và JPA thật. SQL chỉ dùng để tạo dữ liệu, mô phỏng fixture hết hạn và đối chiếu
kết quả đã lưu. Với hai ca hết hạn, thay `ends_at` của fixture sang quá khứ sau khi
mở thanh toán; không chờ đồng hồ thực và không kiểm chứng biên chính xác từng giây.
Các mốc fixture được ghi dưới dạng UTC để khớp cấu hình Hibernate.

H2 chế độ MySQL không thay thế kiểm tra constraint, khóa và cạnh tranh giao dịch trên
MySQL thật. Bộ mới không gọi API/mock để thay cho các bước bán hàng và phê duyệt.
Test từ chối thanh toán kiểm tra cả trạng thái nháp, không có payment/hóa đơn và tồn
kho chưa bị trừ, rồi kiểm tra tổng/giảm trên giỏ và database.

## Báo cáo

- JUnit XML và chi tiết từng file: `target/surefire-reports/`.
- Khi lỗi: ảnh `failure.png` và HTML `failure.html` trong
  `target/automation-evidence/<Tên lớp>/` (ghi đè ở lần chạy tiếp theo).
- Maven trả mã thoát khác 0 khi assertion FAIL hoặc lỗi hạ tầng; không coi đó là PASS.
- Các file trong `target` không được commit. Không sửa kết quả Google Doc khi chạy test.

## Kết quả kiểm tra ngày 30/11/2026

Đã chạy chung `-Pautomation "-Dtest=Sprint2*Test,login" "-Dautomation.headless=true"`:
18 ca chạy, 13 PASS (12 ca mới và đăng nhập cũ), 5 FAIL, 0 lỗi hạ tầng, 0 bỏ qua.
Năm FAIL là TU-34-22, TU-34-23, TU-38-18, TU-38-27, TU-38-28.
Giữ assertion theo kỳ vọng nghiệp vụ; không sửa source ứng dụng trong nhánh này.
Đây là kiểm chứng tương thích với test `login` cũ; chưa chạy toàn bộ các automation
cũ có thao tác ghi lên MySQL. Kết quả này không cập nhật Google Doc.
Kiểm tra `mvn.cmd -B test`: 665 ca PASS, không mở Selenium. Chạy lại
`Sprint2AutoPromotionTest` sau cập nhật helper: PASS; ảnh lỗi từ lượt cũ được xóa.

## Chạy lại riêng phần Tú ngày 04/12/2026

Đã merge `origin/develop` tại `591b9ec` vào nhánh `test/sprint2-automation`
(merge commit `ee2880d`). Chỉ chạy 17 file `Sprint2*Test.java`: **15 PASS, 2 FAIL,
0 ERROR, 0 SKIPPED**; không cộng các test của thành viên khác.

- TU-34-22, TU-34-23 và TU-38-18 đã PASS.
- TU-38-27 và TU-38-28 còn FAIL: giỏ vẫn giảm 15.000đ, phải trả 135.000đ sau khi
  coupon hết hạn/bị tắt; kỳ vọng bỏ giảm và cập nhật 150.000đ. Chưa sinh payment/hóa đơn.

Fixture khuyến mãi bổ sung `apply_scope=PRODUCT`, `min_quantity=0` theo entity mới.
Helper chờ document hiện tại để tránh lỗi Chrome làm mất ID phần tử khi chuyển trang.
Không thay đổi assertion nghiệp vụ hoặc source ứng dụng.

Lệnh đã chạy nạp lại resources sau compile để bảo đảm HTML có trong thư mục build:

```powershell
mvn.cmd -B -Pautomation "-Dtest=Sprint2*Test" "-Dautomation.headless=true" "-Dautomation.delay.ms=0" test-compile resources:resources surefire:test
```

Kết quả dùng H2; không đồng nghĩa đã chạy lại 135 ca thủ công trên MySQL.
