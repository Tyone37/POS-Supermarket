package pos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pos.config.PosTime;
import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;

@Service
@Transactional(readOnly = true)
public class SalesReportService {
    private final SalesReportRepository reports;

    public SalesReportService(SalesReportRepository reports) {
        this.reports = reports;
    }

    public SalesReport.Totals totals(LocalDate from, LocalDate to) {
        return totals(reports.aggregate(period(from, to)));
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
