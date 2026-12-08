package pos.service;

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

    public boolean isEmpty(LocalDate from, LocalDate to) {
        return reports.count(period(from, to)) == 0;
    }

    private SalesReport.Period period(LocalDate from, LocalDate to) {
        return new SalesReport.Period(
                Timestamp.from(from.atStartOfDay(PosTime.BUSINESS_ZONE).toInstant()),
                Timestamp.from(to.plusDays(1).atStartOfDay(PosTime.BUSINESS_ZONE).toInstant()));
    }

}
