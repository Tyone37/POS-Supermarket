package pos.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;

public final class ManagerOrders {
    private ManagerOrders() {}

    public static class Filter {
        @Size(max = 30, message = "Mã đơn hàng tối đa 30 ký tự.")
        private String code = "";
        @Positive(message = "Thu ngân không hợp lệ.")
        private Long cashierId;
        @Pattern(regexp = "|DRAFT|PENDING|PAID|CANCELLED", message = "Trạng thái đơn hàng không hợp lệ.")
        private String status = "";
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate fromDate;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate toDate;

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code.strip(); }
        public Long getCashierId() { return cashierId; }
        public void setCashierId(Long cashierId) { this.cashierId = cashierId; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public LocalDate getFromDate() { return fromDate; }
        public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }
        public LocalDate getToDate() { return toDate; }
        public void setToDate(LocalDate toDate) { this.toDate = toDate; }
    }

    public record Row(Long id, String code, Timestamp createdAt, String status, BigDecimal total,
                      String cashier, String shift) {}

    public record Detail(Row order, BigDecimal subtotal, BigDecimal discount, Timestamp paidAt,
                         Timestamp cancelledAt, String cancellationReason, List<Map<String, Object>> items) {}
}
