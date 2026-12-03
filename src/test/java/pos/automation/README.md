# Automation Selenium Sprint 2 trên MySQL

Nhánh `test/sprint2-automation`. Có 17 kịch bản, mỗi file `Sprint2*Test.java` chứa một test.
`Sprint2Support.java` dùng chung fixture và thao tác UI. Các automation của thành viên khác giữ nguyên.

## Môi trường

- MySQL 8.0.16 trở lên, JDK 21 trở lên, Maven, Node.js, Chrome và PowerShell 7.
- Database cố định: **pos_sprint2_automation**, cùng server MySQL với app nếu dùng cấu hình mặc định.
- File `mysql-schema.sql` có cấu trúc 21 bảng xuất từ `pos` đã đồng bộ ngày 04/12/2026:
  cột, kiểu dữ liệu, InnoDB, khóa ngoại, index và CHECK thật; không chứa dữ liệu từ `pos`.
- Hibernate dùng `ddl-auto=validate`, không tạo/drop bảng hoặc tự đổi schema.
- Đã bỏ H2 và dependency H2. Không có fallback sang database trong bộ nhớ.

## Chuẩn bị một lần

Tại thư mục gốc `POS-Supermarket`:

```powershell
# Mật khẩu chỉ ở môi trường tiến trình, không ghi vào source code
$env:POS_AUTOMATION_DB_USERNAME = 'root'
$env:POS_AUTOMATION_DB_PASSWORD = Read-Host 'Mật khẩu MySQL' -MaskInput

# Không cần đặt nếu dùng localhost:3306
$env:POS_AUTOMATION_DB_HOST = '127.0.0.1'
$env:POS_AUTOMATION_DB_PORT = '3306'

./src/test/java/pos/automation/Setup-Sprint2MySql.ps1
# Nếu mysql.exe ở vị trí khác:
# ./src/test/java/pos/automation/Setup-Sprint2MySql.ps1 -MySqlPath 'C:/path/to/mysql.exe'

# Chỉ cần nếu chưa có node_modules
npm.cmd ci
```

Script chỉ tạo `pos_sprint2_automation` và nhập schema khi database rỗng. Nếu đã có bảng,
script giữ nguyên schema; Hibernate sẽ kiểm tra khi khởi động test. Khi cấu trúc app thay đổi,
cần cập nhật schema database kiểm thử tương ứng; script không ghi đè schema đang có.
Tài khoản setup cần quyền tạo database/bảng; tài khoản chạy test cần đọc/ghi và TRUNCATE
trong đúng database kiểm thử.

## Chạy đúng 17 test của Tú

```powershell
# Hiện Chrome
mvn.cmd -B -Pautomation "-Dtest=Sprint2*Test" test-compile resources:resources surefire:test

# Chạy trong nền
mvn.cmd -B -Pautomation "-Dtest=Sprint2*Test" "-Dautomation.headless=true" test-compile resources:resources surefire:test

# Một test; có thể thêm delay để xem trình diễn
mvn.cmd -B -Pautomation "-Dtest=Sprint2PromotionCanceledTest" "-Dautomation.delay.ms=1000" test-compile resources:resources surefire:test
```

Lệnh nạp lại resources sau compile để bảo đảm HTML có trong thư mục build.
Maven profile `automation` vẫn dùng được với test cũ. Muốn chạy chung mọi thành viên:
`mvn.cmd -Pautomation test` (test cũ dùng cấu hình database/tài khoản riêng của chúng).
Các lượt kiểm tra của Tú chỉ dùng bộ lọc `Sprint2*Test`.

## Cách chuẩn bị dữ liệu

Trước mỗi test, helper kiểm tra driver thực tế là MySQL và catalog kết nối chính xác
`pos_sprint2_automation`. Sai tên database thì dừng trước khi xóa dữ liệu mẫu.
URL mặc định cố định tên database này; không dùng `POS_DB_URL` / `POS_DB_PASSWORD` của app.

Test xóa toàn bộ dữ liệu trong database kiểm thử, đặt lại ID và tạo tài khoản, ca, P1/P2 riêng.
Không lưu dữ liệu cần giữ trong `pos_sprint2_automation`. `pos` không được reset.
`FOREIGN_KEY_CHECKS` chỉ tắt trong lúc TRUNCATE, trên cùng một connection, rồi bật lại
trước khi tạo fixture và thao tác UI. Các CHECK vẫn hoạt động. Không chạy song song
vì các kịch bản dùng chung database và reset fixture; profile đã tắt JUnit parallel.

Selenium thao tác Chrome qua login/controller/service/JPA và MySQL thật. SQL chỉ tạo
fixture, đối chiếu dữ liệu và mô phỏng hai ca hết hạn bằng cách đưa `ends_at` về quá khứ
sau khi mở thanh toán. Không đổi đồng hồ hệ thống; chưa kiểm chứng biên chính xác từng giây.

## Danh sách 17 kịch bản

| File (đuôi .java) | Phạm vi |
|---|---|
| Sprint2CreatePromotionTest | TU-32-01: tạo lịch tương lai |
| Sprint2EditPromotionTest | TU-33-01: sửa phần trăm chương trình tương lai |
| Sprint2OverlappingPromotionTest | TU-32-26: từ chối lịch trùng hoàn toàn |
| Sprint2PromotionCancelTest | TU-33-08/09: hủy và đơn mới lấy giá gốc |
| Sprint2AutoPromotionTest | TU-34-01/02: tự giảm khi quét, tăng số lượng |
| Sprint2PromotionExpiredTest | TU-34-22: hết hạn khi mở thanh toán |
| Sprint2PromotionCanceledTest | TU-34-23: Quản lý hủy ở phiên riêng |
| Sprint2CouponPaymentTest | TU-38-01/21: coupon, thanh toán, hóa đơn, trừ tồn |
| Sprint2DirectDiscountTest | TU-38-12: giảm bằng tiền trong hạn mức |
| Sprint2ApprovalRequiredTest | TU-38-17: vượt hạn mức thiếu người duyệt |
| Sprint2ManagerApprovalTest | TU-38-18: Quản lý hợp lệ phê duyệt |
| Sprint2ApprovalWrongPasswordTest | TU-38-19: sai mật khẩu duyệt |
| Sprint2CouponExpiredTest | TU-38-27: coupon hết hạn |
| Sprint2CouponDisabledTest | TU-38-28: coupon bị tắt ở phiên riêng |
| Sprint2DeleteStoppedProductTest | TU-31-06: xóa sản phẩm đủ điều kiện |
| Sprint2DeleteReferencedProductTest | TU-31-23: chặn xóa khi coupon tham chiếu |
| Sprint2PromotionAccessTest | TU-32-24: Thu ngân không có quyền quản lý khuyến mãi |

Giữ nguyên tiêu chí PASS/FAIL, không đảo assertion hoặc đánh dấu PASS theo duyệt.
Đây là 17 kịch bản tự động, chưa phải toàn bộ 135 ca thủ công.

## Báo cáo

- `target/surefire-reports/`: JUnit XML và chi tiết từng lớp.
- `target/automation-evidence/<Tên lớp>/failure.png` và `failure.html`: ảnh/HTML lỗi.
  Test PASS sẽ xóa ảnh lỗi cũ của chính nó.
- Maven trả mã thoát khác 0 khi có FAIL hoặc ERROR; không bỏ qua lỗi.
- Không sửa Google Doc khi chạy.

Kết quả trước khi chuyển MySQL (chỉ để đối chiếu): ngày 30/11 trên H2 là 12 PASS/5 FAIL;
ngày 04/12 sau merge develop 591b9ec trên H2 là 15 PASS/2 FAIL (TU-38-27, TU-38-28).
Các kết quả H2 này không được coi là kết quả MySQL.

## Kết quả MySQL ngày 04/12/2026

Đã chạy đủ 17 kịch bản trên MySQL 8.0.46: **15 PASS, 2 FAIL, 0 ERROR, 0 SKIPPED**.
Hai FAIL là TU-38-27 và TU-38-28: coupon hết hạn/bị tắt nhưng giỏ vẫn giảm 15.000đ,
tổng 135.000đ; kỳ vọng bỏ giảm và cập nhật 150.000đ. Không sửa kỳ vọng để đổi kết quả.
TU-34-22, TU-34-23, TU-38-18 đã PASS trên MySQL.

Đối chiếu schema test: 21 bảng và 65 ràng buộc FK/CHECK như pos; đối chiếu số bản ghi
21 bảng pos không đổi sau lượt chạy. Script setup chạy lại tái sử dụng schema hiện có.
