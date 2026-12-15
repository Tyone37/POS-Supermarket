# Unit test hồi quy SCRUM-170 và SCRUM-171

Nhánh: `test/scrum-170-171-regression-data`.

Nền code: `develop` tại `e90bfe6`, cùng bản fix 170 (`180c55c`) và 171 (`573c2cc`).
Hai bản fix chưa có trên develop khi tạo nhánh. Nhánh test chứa cả hai để chạy
hồi quy chung; không thêm thay đổi nghiệp vụ ngoài các bản fix này.

## Cách chạy

```powershell
mvn.cmd '-Dtest=Scrum170CatalogRefreshTest,Scrum171ExchangeMoneyTest' test
```

Maven biên dịch TypeScript trước khi chạy JUnit. JUnit gọi Node có sẵn để chạy
JavaScript đã biên dịch trong VM cô lập, với DOM, fetch, đồng hồ và sự kiện giả.
Không có Selenium, trình duyệt thật, HTTP thật, database hoặc dependency mới.

## SCRUM-170: 23 lượt JUnit

| Nhóm | Bộ dữ liệu / tình huống | Số lượt |
|---|---|---:|
| Giá và tín hiệu cập nhật | Giá giảm/tăng, phần lẻ, hàng triệu, giá trị lớn; focus, visibility, cart và timer | 5 |
| Giữ bộ lọc | Tên thường, tiếng Việt, mã SKU, từ khóa rỗng, tên chứa `&`; danh mục và trang khác nhau | 5 |
| Vòng đời yêu cầu | Tab ẩn, giỏ đang bận, đang sửa từ khóa/danh mục, chống chồng yêu cầu | 5 |
| Lỗi và phục hồi | HTTP lỗi, mất mạng, thiếu HTML kết quả; giữ giá cũ rồi thử lại thành công | 3 |
| Phản hồi và focus | Chuyển đăng nhập, bỏ phản hồi cũ khi tìm mới, trả focus về nút sản phẩm | 3 |
| Kết nối với giỏ | POST thành công và mất phản hồi POST rồi đọc lại; yêu cầu làm mới sau khi nhả trạng thái bận, không phát lại POST | 2 |

Giá trị được truyền như chuỗi, tránh để test làm tròn số lớn bằng JavaScript Number.
Test bộ lọc kiểm tra q/category/page; không chỉ kiểm tra có phát yêu cầu.

## SCRUM-171: 46 lượt JUnit

| Nhóm | Bộ dữ liệu / tình huống | Số lượt |
|---|---|---:|
| Hợp lệ | Các mốc 999/1.000, 20.000/200.000/2.000.000, số 0 đầu, paste dấu nhóm, khoảng trắng ngoài, 0,01, phần lẻ một/hai chữ số, ,00, giới hạn lớn | 16 |
| Không hợp lệ | Rỗng, khoảng trắng, âm/dấu cộng, chữ, nhóm sai, quá hai số lẻ, dấu phẩy lặp, số mũ, NaN/Infinity, khoảng trắng trong, ký hiệu tiền, vượt giới hạn và chuỗi dài | 16 |
| Giá trị 0 | `0`, `000`, `0,00` được parse nhưng không được coi là tiền nhận hợp lệ | 3 |
| Blur | Chỉ bỏ phần lẻ bằng 0; giữ `,50` và `0,01` | 4 |
| Sửa số | Gõ thêm, xóa lùi/xóa tới qua dấu nhóm, sửa phần lẻ và giới hạn vị trí con trỏ | 4 |
| Chuỗi thao tác | Gõ liên tục tiền nguyên, gõ liên tục phần lẻ, sửa từ dữ liệu lỗi sang đúng rồi xóa hết | 3 |

Các ca hợp lệ đối chiếu cả giá trị hiển thị và FormData gửi máy chủ, dùng chuỗi
chính xác thay vì Number. Các ca lỗi kiểm tra custom validity và không gửi số
đã parse sai. Test render số nguyên/phần lẻ của phiếu vẫn được giữ trong
`ReturnControllerBindingTest` từ nhánh fix 171, không cộng vào bảng trên.

## Phạm vi và cách đếm

Tổng riêng hai lớp mới: **69 lượt JUnit** (23 + 46), thay hai lượt test gộp ban đầu.
Mỗi dòng dữ liệu parameterized được tính là một lượt chạy, không phải một yêu cầu
nghiệp vụ mới. Không cộng các lượt này vào số cũ của SCRUM-41/56/57.

Unit test không chứng minh tương tác DOM thật hoặc giá đồng bộ giữa hai phiên
đăng nhập trên app thực tế. Tester vẫn cần kiểm tra chấp nhận trên bản triển khai.
