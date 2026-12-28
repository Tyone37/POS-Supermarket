# Automation Sprint 2 của Tú — Selenium + MySQL

Nhánh `sprint2-automation-Tu`. Gom đúng 17 file `Sprint2*Test.java` cũ của Tú thành **5 file chứa test**. Không lấy test từ `sprint2_autotest_toan` hay sửa automation của thành viên khác. `Sprint2Support.java` là helper, không phải file chứa test.

## Chức năng và số lượt chạy

| Chức năng | File | Lượt chạy khai báo |
|---|---|---:|
| Xóa sản phẩm đã ngừng bán | `Sprint2DeleteProductTest.java` | 11 |
| Tạo chương trình khuyến mãi | `Sprint2CreatePromotionTest.java` | 16 |
| Chỉnh sửa / Hủy khuyến mãi | `Sprint2EditCancelPromotionTest.java` | 17 |
| Tự động áp dụng khuyến mãi khi bán hàng | `Sprint2AutomaticPromotionTest.java` | 18 |
| Áp dụng khuyến mãi, giảm giá đơn hàng | `Sprint2OrderDiscountTest.java` | 30 |
| **Tổng** | **5 file** | **92** |

Một dòng dữ liệu của `@ParameterizedTest` là một lượt chạy độc lập, có reset fixture, thao tác Selenium và assertion. Không đếm số assertion thành số test. Số khai báo không phải số PASS; xem báo cáo của lượt thực chạy.

## Đối chiếu 17 file cũ → 5 nhóm mới

| File cũ (bỏ đuôi .java) | Nhóm mới / phương thức |
|---|---|
| Sprint2DeleteStoppedProductTest | DeleteProduct / deletesStoppedProduct |
| Sprint2DeleteReferencedProductTest | DeleteProduct / protectsSalesReferences — xem thay đổi PR46 bên dưới |
| Sprint2CreatePromotionTest | CreatePromotion / createsAndPersistsPromotion |
| Sprint2OverlappingPromotionTest | CreatePromotion / rejectsInvalidPromotion |
| Sprint2PromotionAccessTest | CreatePromotion / protectsCreateScreen |
| Sprint2EditPromotionTest | EditCancelPromotion / editsUpcomingPromotion |
| Sprint2PromotionCancelTest | EditCancelPromotion / cancelsPromotionForNewCarts |
| Sprint2AutoPromotionTest | AutomaticPromotion / recalculatesAutomaticPromotionInCart |
| Sprint2PromotionExpiredTest | AutomaticPromotion / rejectsStaleCheckoutThenPaysUpdatedTotal |
| Sprint2PromotionCanceledTest | AutomaticPromotion / rejectsStaleCheckoutThenPaysUpdatedTotal |
| Sprint2CouponPaymentTest | OrderDiscount / paysUsingValidPromotionCode |
| Sprint2CouponExpiredTest | OrderDiscount / rejectsStaleCheckoutPrice |
| Sprint2CouponDisabledTest | OrderDiscount / rejectsStaleCheckoutPrice |
| Sprint2DirectDiscountTest | OrderDiscount / appliesDirectDiscountWithinCashierLimit |
| Sprint2ManagerApprovalTest | OrderDiscount / appliesDirectDiscountWithManagerApproval |
| Sprint2ApprovalRequiredTest | OrderDiscount / rejectsDirectDiscountWithoutValidApproval |
| Sprint2ApprovalWrongPasswordTest | OrderDiscount / rejectsDirectDiscountWithoutValidApproval |

PR46 bỏ coupon riêng. Các ca mã ưu đãi nay tạo khuyến mãi `ORDER`, nhập `promotionCode`, Quản lý hủy khuyến mãi trên phiên riêng. Giữ kiểm tra tổng tiền, khoản giảm, hóa đơn, thanh toán và tồn kho. Ca cũ TU-31-23 về coupon tham chiếu không còn điều kiện thực hiện; nhóm mới kiểm tra chặn xóa khi có đơn hàng/hóa đơn tham chiếu. Đây là **ca thay thế theo schema mới**, không coi là tái chạy và PASS của điều kiện coupon cũ.

Các dữ liệu mở rộng gồm mức giảm biên, lịch trùng/liền kề, sản phẩm khác, trạng thái vòng đời, quyền truy cập, số lượng tối thiểu, mã sai, hạn mức 10%, thiếu/sai phê duyệt, tiền khách đưa và tiền thừa. Các assertion kiểm tra UI cùng dữ liệu MySQL, không mock repository hay dùng H2.

## Chạy

Yêu cầu MySQL 8.0.16+, JDK 21+, Maven, Chrome, PowerShell 7 và `npm.cmd ci` tại gốc dự án nếu chưa có `node_modules`.

```powershell
$env:POS_AUTOMATION_DB_USERNAME = 'root'
$env:POS_AUTOMATION_DB_PASSWORD = Read-Host 'Mật khẩu MySQL' -MaskInput
# Mặc định 127.0.0.1:3306; tùy chọn POS_AUTOMATION_DB_HOST / PORT
./src/test/java/pos/automation/Run-Sprint2Automation.ps1
# Hiện cửa sổ Chrome:
./src/test/java/pos/automation/Run-Sprint2Automation.ps1 -ShowBrowser
```

Runner gọi setup, build vào thư mục mới `target/sprint2-<timestamp>` để không dùng lớp coupon biên dịch cũ, rồi chỉ chạy `-Dtest=Sprint2*Test`. Báo cáo XML và `results.json` nằm trong thư mục build đó. Ảnh/HTML lỗi ở `target/automation-evidence/<timestamp>/<class>/<invocation>/` nên các bộ dữ liệu không ghi đè bằng chứng của nhau. Mã thoát khác 0 khi FAIL hoặc ERROR. Có thể chạy cùng automation cũ qua profile `automation` với bộ lọc `-Dtest` tương ứng; runner này chỉ chọn test của Tú. Không chạy song song các suite dùng chung database.

Database cố định **pos_sprint2_automation**, độc lập với `pos`. Setup tạo schema 20 bảng khi rỗng; với bản cũ, chỉ bỏ các đối tượng coupon đã lỗi thời trong đúng database thử nghiệm này. Mỗi ca reset dữ liệu riêng, driver phải là MySQL và catalog phải đúng tên trước khi TRUNCATE. Không chứa mật khẩu trong code. Hibernate chỉ validate schema, không tự create/drop. Dữ liệu trong database thử nghiệm là dữ liệu dùng một lần.

Ca hết hạn được mô phỏng bằng cập nhật `ends_at` của fixture sau khi mở thanh toán; không thay đồng hồ máy. Lịch liền kề được kiểm tra qua UI; chưa phải kiểm tra đồng hồ chính xác tại từng mili giây. Không tự sửa Docs/Jira hay code nghiệp vụ khi test FAIL.
## Lịch sử kiểm chứng bộ 84 ca trước khi bổ sung

5 file, 27 hàm test, **84 lượt chạy: 84 PASS, 0 FAIL, 0 ERROR, 0 SKIPPED** trên MySQL 8.0.46. Bốn nhóm PASS trong lượt chạy toàn bộ; nhóm CreatePromotion chạy lại 16/16 PASS sau sửa thao tác combobox trong harness. Không sửa assertion hay code nghiệp vụ để đổi kết quả. Lượt toàn bộ đầu tiên có 14 ERROR của harness; log gốc vẫn được giữ, không ghi lại thành PASS.

Kết quả cuối theo nhóm: DeleteProduct 10/10; CreatePromotion 16/16; EditCancelPromotion 16/16; AutomaticPromotion 16/16; OrderDiscount 26/26. Báo cáo tổng hợp tại `../database-sprint-2/five-functions-final/results.json` trong workspace hiện tại; đây là bằng chứng của lần kiểm chứng, không phải kết quả tự động của các lần chạy sau.

## Tám ca bổ sung từ tài liệu Test case ID

Nguồn: https://docs.google.com/document/d/1qJWfgrRDb68N3ILPlg7fHf2uGLGGftoBq-OlDjaU5xg/edit

| Test case | Phương thức | Số lượt chạy mới |
|---|---|---:|
| TU-31-21 | DeleteProduct / rejectsDeletionAfterAnotherSessionReactivatesProduct | 1 |
| TU-33-06 | EditCancelPromotion / replacesProductInUpcomingPromotion | 1 |
| TU-34-05 | AutomaticPromotion / removesDiscountWithDeletedCartLine | 1 |
| TU-34-21 | AutomaticPromotion / preservesInvoiceAfterCatalogPriceChange | 1 |
| TU-38-13, TU-38-14; đồng thời đối chiếu hóa đơn TU-38-22 | OrderDiscount / paysWithDirectItemDiscount | 2 |
| TU-38-23, TU-38-24 (luồng promotionCode hiện tại) | OrderDiscount / replacesOrderPromotionOnlyWhenConfirmed | 2 |
| Tổng bổ sung | | 8 |

Giữ 5 file; tổng 33 hàm test khai báo 92 lượt chạy. Không tính TU-38-22 thành ca thứ chín vì kiểm tra hóa đơn nằm trong hai lượt giảm riêng dòng. Chưa thêm các ca còn chờ xác nhận AC: TU-34-25, TU-38-26/31, TU-31-25, TU-33-26.
## Kết quả bộ 92 ca sau bổ sung — 04/12/2026

**92 PASS / 92 ca, 0 FAIL, 0 ERROR, 0 SKIPPED** trong một lượt chạy toàn bộ trên MySQL 8.0.46; Maven BUILD SUCCESS, thời gian 09:10. Có 5 file và 33 hàm test.

| Nhóm | Ca chạy | PASS |
|---|---:|---:|
| Xóa sản phẩm đã ngừng bán | 11 | 11 |
| Tạo chương trình khuyến mãi | 16 | 16 |
| Chỉnh sửa / Hủy khuyến mãi | 17 | 17 |
| Tự động áp dụng khuyến mãi | 18 | 18 |
| Áp dụng mã, giảm giá đơn hàng | 30 | 30 |
| Tổng | 92 | 92 |

Báo cáo gốc: `target/sprint2-20261204-202151/results.json` và `surefire-reports/`. Bản lưu chứng cứ trong workspace: `../database-sprint-2/ninety-two-functions-final/results.json`, XML của cả 5 lớp và log Maven. Không sửa Docs/Jira hoặc automation thành viên khác. Đây là số lượt chạy với dữ liệu, không phải khẳng định đã tự động hóa 92 ID thủ công khác nhau.
