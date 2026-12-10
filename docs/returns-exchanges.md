# Trả và đổi hàng tại quầy

## Lập phiếu và duyệt

1. Thu ngân mở ca rồi quét mã hoặc nhập đúng mã hóa đơn trong mục **Trả / đổi hàng**. Có thể tìm hóa đơn của ca đã khóa theo mã, kể cả hóa đơn do thu ngân khác phát hành.
2. Chọn số lượng trả từng dòng, nhập lý do và xác nhận hàng đủ điều kiện bán lại, bao bì nguyên vẹn và còn hạn sử dụng. Mỗi lần chỉ trả tối đa số lượng còn lại của dòng trên hóa đơn gốc.
3. Với phiếu đổi, nhập mã sản phẩm hoặc mã vạch và số lượng cho từng mặt hàng thay thế. Hàng đổi áp dụng giá niêm yết tại lúc lập phiếu. Quản lý duyệt đúng giá và số lượng đã ghi trên phiên bản đó.
4. Quản lý mở **Duyệt trả / đổi hàng** để duyệt hoặc từ chối phiên bản đang chờ duyệt. Khi từ chối, quản lý nhập lý do để thu ngân xem lại trong chi tiết phiếu. Phiếu đã từ chối kết thúc mà không ghi nhận hoàn tiền hoặc biến động tồn kho. Chỉnh sửa phiếu đã duyệt làm mất hiệu lực duyệt. Nếu giá, tồn hoặc số tiền theo phương thức hoàn thay đổi, hệ thống yêu cầu kiểm tra lại trước khi hoàn tất.

Hệ thống dùng thời điểm phát hành của hóa đơn đã thanh toán và áp dụng đúng 168 giờ, tính cả thời điểm kết thúc. Số tiền từng dòng dùng giá trị sau phân bổ giảm giá tại giao dịch gốc. Phần hoàn được làm tròn đến hai chữ số thập phân theo số lượng trả lũy kế, nên lần trả cuối nhận đúng phần còn lại.

## Hoàn tiền và đổi hàng

- Khoản trả tiền mặt được ghi vào ca đang mở của thu ngân lập phiếu. Số dư khả dụng tính từ tiền đầu ca, tiền mặt thu từ bán hàng, các khoản hoàn đã ghi nhận và các khoản tiền mặt đang được giữ. Ca cần đủ số dư khả dụng trước khi ghi hoàn tiền mặt hoặc giữ chỗ cho phiếu có cả hoàn khoản và tiền mặt.
- Với hoàn khoản, duyệt phiếu giữ số lượng trả, hàng đổi và phần hoàn tiền mặt nếu có. Quản lý đã duyệt đối chiếu giao dịch gốc và lịch sử ngân hàng rồi thực hiện đúng số tiền trên ứng dụng ngân hàng. Quản lý đang hoạt động có thể ghi nhận mã giao dịch hoàn đã thực hiện hoặc gỡ giữ chỗ sau khi xác minh chưa chuyển. Hệ thống lưu người duyệt, người xác nhận hoặc người gỡ giữ chỗ.
- Khi đã chuyển, dùng lại mã giao dịch đó nếu trang báo lỗi hoặc cần gửi lại xác nhận. Ghi nhận chuyển khoản và hoàn tất phiếu là hai thao tác. Sau khi ghi nhận mã, thu ngân hoàn tất phần còn lại và nhập lại hàng. Phiếu giữ chỗ trong thời hạn có thể hoàn tất sau mốc 168 giờ. Ca cần xử lý xong phiếu đang giữ chỗ trước khi kết thúc.
- Hàng đổi có hóa đơn bán hàng mới theo toàn bộ giá trị hàng đổi. Phiếu dùng tối đa giá trị hàng trả để thanh toán một phần hoặc toàn bộ hóa đơn mới. Thu ngân thu phần thiếu bằng tiền mặt hoặc hoàn phần thừa theo nguồn tiền gốc. Nếu hóa đơn mới sau này được trả lại, giá trị đã thanh toán được phân bổ lũy kế theo phần tiền mặt và phần chuyển khoản thực tế đã tài trợ hóa đơn.
- Báo cáo doanh thu hiện đếm theo hóa đơn bán hàng đã phát hành. Hóa đơn mới được tính toàn bộ giá trị bán hàng. Đối soát tiền mặt chỉ tính phần khách trả thêm thực tế và phần hoàn tiền mặt của ca xử lý. Hóa đơn gốc và số liệu đã khóa của ca cũ được giữ nguyên.

## Cập nhật cơ sở dữ liệu

Với cơ sở dữ liệu đang dùng Sprint 3, sao lưu dữ liệu và dừng ứng dụng. Chạy `database/migrations/002-scrum-41-returns.sql` nếu chưa cập nhật trả/đổi hàng. Sau đó chạy một lần `database/migrations/003-return-rejection.sql` để hỗ trợ từ chối phiếu. Với cơ sở dữ liệu mới, dùng `database/schema.sql`. Phiếu trả cũ được giữ lại. Hóa đơn có phiếu hoàn tất từ dữ liệu cũ mà thiếu chi tiết theo dòng cần đối soát trước khi trả tiếp.

Khóa theo hóa đơn gốc trước khi đọc lũy kế và khóa ca trước khi ghi tiền. Phiếu hoàn khoản giữ chỗ trong một giao dịch riêng, rồi xác nhận hoàn khoản và hoàn tất phiếu trong các giao dịch ngắn. Việc ghi kho, hoàn tiền mặt, phát hành hóa đơn đổi và hoàn tất phiếu dùng cùng một giao dịch. Khóa duy nhất theo yêu cầu, theo dòng kho và theo cấu phần hoàn tiền bảo vệ các thao tác gửi lại.
