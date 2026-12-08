package pos.dto;

import java.math.BigDecimal;
import java.sql.Timestamp;

public final class SalesReport {
    private SalesReport() {}

    public record Period(Timestamp startInclusive, Timestamp endExclusive) {}

    public record Totals(BigDecimal revenue, long invoiceCount, BigDecimal averageInvoiceValue) {}

}
