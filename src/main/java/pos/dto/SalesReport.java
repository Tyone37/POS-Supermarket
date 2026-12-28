package pos.dto;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;

public final class SalesReport {
    private SalesReport() {}

    public record Period(Timestamp startInclusive, Timestamp endExclusive) {}

    public record Totals(BigDecimal revenue, long invoiceCount, BigDecimal averageInvoiceValue) {}

    public record DailySales(LocalDate day, BigDecimal revenue, long invoiceCount) {}

    public record ChartPoint(LocalDate from, LocalDate to, BigDecimal revenue, long invoiceCount, int height) {}

    public record DailyBreakdown(List<DailySales> rows, int page, int pageCount) {}

    public record Summary(Totals totals, List<ChartPoint> points, BigDecimal peak, boolean grouped,
                          DailyBreakdown daily) {
        // SalesReportService supplies the complete daily breakdown for report requests.
        public Summary(Totals totals, List<ChartPoint> points, BigDecimal peak, boolean grouped) {
            this(totals, points, peak, grouped, new DailyBreakdown(List.of(), 0, 0));
        }
    }

    public record ProductRow(Long productId, String productName, BigDecimal quantity, BigDecimal revenue) {}

    public record ProductRanking(List<ProductRow> rows, int page, long firstRank, boolean hasNext) {}

    public record InvoiceRow(Long id, String invoiceNo, Timestamp issuedAt, String cashierName,
                             String shiftNo, BigDecimal totalAmount) {}

    public record Reconciliation(Totals totals, List<InvoiceRow> invoices, int page, boolean hasNext) {}
}
