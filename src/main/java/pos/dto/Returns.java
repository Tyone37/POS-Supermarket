package pos.dto;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

public final class Returns {
    private Returns() { }

    public enum Status {
        DRAFT("Chờ duyệt"), APPROVED("Đã duyệt"), BANK_PENDING("Chờ hoàn khoản"),
        BANK_PAID("Đã hoàn khoản · chờ hoàn tất"), COMPLETED("Hoàn tất"), CANCELLED("Đã hủy"),
        REJECTED("Đã từ chối");

        private final String label;

        Status(String label) { this.label = label; }

        public String label() { return label; }
    }

    public record Source(long id, String number, long orderId, Timestamp issuedAt,
                         BigDecimal total, BigDecimal bankFunding) { }

    public record OriginalLine(long id, long productId, String code, String name, String unit, int scale,
                               BigDecimal quantity, BigDecimal netAmount) { }

    public record AvailableLine(OriginalLine original, BigDecimal remaining) { }

    public record Lookup(Source invoice, List<AvailableLine> lines) { }

    public record LineInput(Long orderItemId, String quantity, Boolean resale, Boolean sealed, Boolean unexpired) { }

    public record ReplacementInput(String code, String quantity) { }

    public record DraftInput(String requestKey, String invoiceNo, Integer version, String reason,
                             List<LineInput> lines, List<ReplacementInput> replacements) { }

    public record ReturnLine(OriginalLine original, BigDecimal quantity, BigDecimal amount) { }

    public record Replacement(long productId, String code, String name, String barcode, String unit, BigDecimal quantity,
                              BigDecimal price, BigDecimal amount) { }

    public record Used(BigDecimal quantity, BigDecimal amount) { }

    public record Settlement(BigDecimal credit, BigDecimal creditBank, BigDecimal cashDue,
                             BigDecimal cashRefund, BigDecimal bankRefund) { }

    public record Receipt(long id, long invoiceId, String invoiceNo, String number, String cashierName,
                          int version, Status status, String reason, BigDecimal returnAmount, BigDecimal replacementTotal,
                          Settlement settlement, Long replacementInvoiceId, Long approvedBy, String managerName,
                          String bankReference, Timestamp completedAt, String rejectionReason,
                          String rejectedByName, Timestamp rejectedAt) { }

    public record Detail(Receipt receipt, List<ReturnLine> returned, List<Replacement> replacements,
                         boolean canConfirmBank, boolean canInitiateBank) { }
}
