# POS trên Railway Free

POS chạy Spring Boot và kết nối tới service MySQL qua mạng riêng Railway. MySQL lưu dữ liệu trên volume gắn tại `/var/lib/mysql`. Giữ nguyên service MySQL và volume khi triển khai lại POS. Không chạy lại seed hay đặt lại mật khẩu khi khởi động.

## Cấu hình POS

- `SPRING_DATASOURCE_URL` trỏ tới `jdbc:mysql://mysql.railway.internal:3306/railway?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&sslMode=REQUIRED&connectTimeout=10000`.
- `SPRING_DATASOURCE_USERNAME` và `SPRING_DATASOURCE_PASSWORD` dùng tài khoản ứng dụng chỉ có quyền SELECT, INSERT, UPDATE và DELETE trên database này.
- Các biến trên đang tham chiếu lần lượt tới `POS_DB_URL`, `POS_DB_USERNAME` và `POS_DB_PASSWORD` của POS. Chỉ lưu mật khẩu trong Railway.
- Đặt `SERVER_FORWARD_HEADERS_STRATEGY=native` để giữ HTTPS qua proxy.

## Vận hành

Trên Railway, script bật `POS_WAIT_FOR_MYSQL=true`. Khi khởi động, Java thử mở kết nối MySQL trước khi chạy Spring Boot. Nếu mạng chưa sẵn sàng hoặc MySQL hết kết nối, các lần thử cách nhau 1, 2 rồi 3 giây với ngân sách chờ 60 giây. Lỗi xác thực hoặc thiếu database sẽ dừng ngay. Bước này không chạy lại giao dịch bán hàng và không giữ dịch vụ thức khi không có người dùng.

Hibernate kiểm tra schema khi khởi động. Trước khi đổi schema, sao lưu MySQL và áp dụng migration phù hợp bằng tài khoản quản trị. Chỉ dùng database/schema.sql và database/seed.sql cho database mới trống. Không chạy dev-sample-data.sql trên dữ liệu hiện có.

Kiểm tra /login và đăng nhập sau mỗi lần triển khai. Theo dõi dung lượng volume và tín dụng Free. Volume không thay thế bản sao lưu độc lập.
