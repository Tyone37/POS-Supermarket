package pos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Iterator;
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
    private static final int MAX_CHART_POINTS = 31;
    private final SalesReportRepository reports;

    public SalesReportService(SalesReportRepository reports) {
        this.reports = reports;
    }

    public SalesReport.Totals totals(LocalDate from, LocalDate to) {
        return totals(reports.aggregate(period(from, to)));
    }

    public SalesReport.Summary summary(LocalDate from, LocalDate to) {
        return summary(from, to, 0);
    }

    public SalesReport.Summary summary(LocalDate from, LocalDate to, int dailyPage) {
        var daily = reports.dailySales(period(from, to));
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        long bucketSize = (days + MAX_CHART_POINTS - 1) / MAX_CHART_POINTS;
        var buckets = new ArrayList<SalesReport.ChartPoint>();
        Iterator<SalesReport.DailySales> dates = daily.iterator();
        var next = dates.hasNext() ? dates.next() : null;
        var revenue = BigDecimal.ZERO;
        var peak = BigDecimal.ZERO;
        long count = 0;
        for (long offset = 0; offset < days; offset += bucketSize) {
            var start = from.plusDays(offset);
            var end = from.plusDays(Math.min(days, offset + bucketSize) - 1);
            var bucketRevenue = BigDecimal.ZERO;
            long bucketCount = 0;
            while (next != null && !next.day().isAfter(end)) {
                bucketRevenue = bucketRevenue.add(next.revenue());
                bucketCount += next.invoiceCount();
                next = dates.hasNext() ? dates.next() : null;
            }
            buckets.add(new SalesReport.ChartPoint(start, end, bucketRevenue, bucketCount, 0));
            peak = peak.max(bucketRevenue);
            revenue = revenue.add(bucketRevenue);
            count += bucketCount;
        }
        var scale = peak;
        var points = buckets.stream().map(point -> new SalesReport.ChartPoint(point.from(), point.to(),
                point.revenue(), point.invoiceCount(), scale.signum() == 0 ? 0 :
                point.revenue().movePointRight(2).divide(scale, 0, RoundingMode.HALF_UP).intValueExact())).toList();
        return new SalesReport.Summary(totals(new SalesReportRepository.Aggregate(revenue, count)),
                points, peak, bucketSize > 1, dailyBreakdown(from, days, dailyPage, daily));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SalesReport.Reconciliation reconcile(LocalDate from, LocalDate to, int requestedPage) {
        var period = period(from, to);
        var aggregate = reports.aggregate(period);
        long lastPage = Math.max(0, aggregate.invoiceCount() - 1) / PAGE_SIZE;
        int page = pageIndex(requestedPage, lastPage);
        List<SalesReport.InvoiceRow> invoices = aggregate.invoiceCount() == 0 ? List.of()
                : reports.invoices(period, page * PAGE_SIZE, PAGE_SIZE);
        return new SalesReport.Reconciliation(totals(aggregate), invoices, page, page < lastPage);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SalesReport.ProductRanking products(LocalDate from, LocalDate to, int requestedPage) {
        var period = period(from, to);
        long productCount = reports.countProducts(period);
        long lastPage = Math.max(0, productCount - 1) / PAGE_SIZE;
        int page = pageIndex(requestedPage, lastPage);
        int offset = page * PAGE_SIZE;
        List<SalesReport.ProductRow> rows = productCount == 0 ? List.of()
                : reports.topProducts(period, offset, PAGE_SIZE);
        return new SalesReport.ProductRanking(rows, page, (long) offset + 1, page < lastPage);
    }

    private SalesReport.DailyBreakdown dailyBreakdown(LocalDate from, long days, int requestedPage,
                                                     List<SalesReport.DailySales> daily) {
        int pageCount = Math.toIntExact((days - 1) / PAGE_SIZE + 1);
        int page = Math.clamp(requestedPage, 0, pageCount - 1);
        long offset = (long) page * PAGE_SIZE;
        LocalDate first = from.plusDays(offset);
        int rowCount = (int) Math.min(PAGE_SIZE, days - offset);
        var rows = new ArrayList<SalesReport.DailySales>(rowCount);
        for (int index = 0; index < rowCount; index++) {
            rows.add(new SalesReport.DailySales(first.plusDays(index), BigDecimal.ZERO, 0));
        }
        for (var sale : daily) {
            long index = ChronoUnit.DAYS.between(first, sale.day());
            if (index >= rowCount) {
                break;
            }
            if (index >= 0) {
                rows.set((int) index, sale);
            }
        }
        return new SalesReport.DailyBreakdown(List.copyOf(rows), page, pageCount);
    }

    private int pageIndex(int requestedPage, long lastPage) {
        return (int) Math.min(Math.max(0, requestedPage), Math.min(lastPage, Integer.MAX_VALUE / PAGE_SIZE));
    }

    private SalesReport.Period period(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to) || from.getYear() < 1000 || to.getYear() > 9998) {
            throw new pos.exception.BusinessException("Khoảng thời gian báo cáo không hợp lệ.");
        }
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
