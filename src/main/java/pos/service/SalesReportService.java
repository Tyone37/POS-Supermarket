package pos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import pos.config.PosTime;
import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;

@Service
@Transactional(readOnly = true)
public class SalesReportService {
    private static final int PAGE_SIZE = 25;
    private final SalesReportRepository reports;

    public SalesReportService(SalesReportRepository reports) {
        this.reports = reports;
    }

    public SalesReport.Totals totals(LocalDate from, LocalDate to) {
        return totals(reports.aggregate(period(from, to)));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SalesReport.Reconciliation reconcile(LocalDate from, LocalDate to, int requestedPage) {
        var period = period(from, to);
        var aggregate = reports.aggregate(period);
        long lastPage = Math.max(0, aggregate.invoiceCount() - 1) / PAGE_SIZE;
        int page = (int) Math.min(Math.max(0, requestedPage),
                Math.min(lastPage, Integer.MAX_VALUE / PAGE_SIZE));
        List<SalesReport.InvoiceRow> invoices = aggregate.invoiceCount() == 0 ? List.of()
                : reports.invoices(period, page * PAGE_SIZE, PAGE_SIZE);
        return new SalesReport.Reconciliation(totals(aggregate), invoices, page, page < lastPage);
    }

    private SalesReport.Period period(LocalDate from, LocalDate to) {
        return new SalesReport.Period(
                Timestamp.from(from.atStartOfDay(PosTime.BUSINESS_ZONE).toInstant()),
                Timestamp.from(to.plusDays(1).atStartOfDay(PosTime.BUSINESS_ZONE).toInstant()));
    }

    private SalesReport.Totals totals(SalesReportRepository.Aggregate aggregate) {
        long count = aggregate.invoiceCount();
        BigDecimal average = count == 0 ? BigDecimal.ZERO
                : aggregate.revenue().divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
        return new SalesReport.Totals(aggregate.revenue(), count, average);
    }
}
