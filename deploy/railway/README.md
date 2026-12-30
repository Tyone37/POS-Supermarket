# POS trên Railway Free

Chỉ dùng cho demo. MySQL chỉ lắng nghe trên loopback và nạp lại dữ liệu mẫu mỗi lần container khởi động. Không nhập dữ liệu thật. Cấu hình này không kết nối MySQL trên máy lập trình.

Railway đọc railway.toml ở gốc repo. Đặt SERVER_FORWARD_HEADERS_STRATEGY=native cho HTTPS qua proxy Railway. Đặt POS_DEMO_HASH_HEX bằng chuỗi hex của 60 byte ASCII của một mã băm BCrypt tạo từ mật khẩu ngẫu nhiên riêng. Không đưa mật khẩu hoặc mã băm vào Git. Ba tài khoản mẫu cashier, manager và admin cùng dùng mật khẩu này.

Sau khi triển khai, kiểm tra /login và đăng nhập lần lượt vào /shifts, /dashboard và /accounts. Khi thay đổi nguồn triển khai, dữ liệu của phiên demo trước sẽ mất.
