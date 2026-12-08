package pos.dto;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

public final class SalesReport {
    private SalesReport() {}

    public record Period(Timestamp startInclusive, Timestamp endExclusive) {}

    public record Totals(BigDecimal revenue, long invoiceCount, BigDecimal averageInvoiceValue) {}

    public record InvoiceRow(Long id, String invoiceNo, Timestamp issuedAt, String cashierName,
                             String shiftNo, BigDecimal totalAmount) {}

    public record Reconciliation(Totals totals, List<InvoiceRow> invoices, int page, boolean hasNext) {}
}
