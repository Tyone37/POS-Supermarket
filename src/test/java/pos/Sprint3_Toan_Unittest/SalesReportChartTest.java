package pos.Sprint3_Toan_Unittest;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;
import pos.service.SalesReportService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SalesReportChartTest {
    private static final LocalDate START = LocalDate.of(2026, 12, 8);
    private final SalesReportRepository repository = mock(SalesReportRepository.class);
    private final SalesReportService service = new SalesReportService(repository);

    @Test
    void plotsMissingDaysAsZeroAndKeepsSummaryAndChartInSync() {
        var period = period("2026-12-07T17:00:00Z", "2026-12-10T17:00:00Z");
        when(repository.dailySales(period)).thenReturn(List.of(
                new SalesReport.DailySales(START, new BigDecimal("30000.50"), 1),
                new SalesReport.DailySales(START.plusDays(2), new BigDecimal("60001.00"), 2)));

        var summary = service.summary(START, START.plusDays(2), 0);

        assertThat(summary.points()).extracting(SalesReport.ChartPoint::from)
                .containsExactly(START, START.plusDays(1), START.plusDays(2));
        assertThat(summary.points()).extracting(SalesReport.ChartPoint::height).containsExactly(50, 0, 100);
        assertThat(summary.points().get(1).invoiceCount()).isZero();
        assertThat(summary.points().get(1).revenue()).isZero();
        assertThat(summary.totals().revenue()).isEqualByComparingTo("90001.50");
        assertThat(summary.totals().invoiceCount()).isEqualTo(3);
        assertThat(summary.totals().averageInvoiceValue()).isEqualByComparingTo("30000.50");
        assertThat(summary.grouped()).isFalse();
    }

    @Test
    void groupsLongPeriodsAndKeepsFirstAndLastDates() {
        var end = START.plusDays(32);
        when(repository.dailySales(period("2026-12-07T17:00:00Z", "2027-01-09T17:00:00Z")))
                .thenReturn(List.of(new SalesReport.DailySales(START, BigDecimal.ONE, 1),
                        new SalesReport.DailySales(end, BigDecimal.TEN, 2)));

        var summary = service.summary(START, end, 0);

        assertThat(summary.grouped()).isTrue();
        assertThat(summary.points()).hasSize(17);
        assertThat(summary.points().getFirst().to()).isEqualTo(START.plusDays(1));
        assertThat(summary.points().getLast().from()).isEqualTo(end);
        assertThat(summary.points().getLast().to()).isEqualTo(end);
        assertThat(summary.points().getLast().revenue()).isEqualByComparingTo(BigDecimal.TEN);
        assertThat(summary.totals().revenue()).isEqualByComparingTo("11");
    }

    @Test
    void zeroRevenueDoesNotDivideByZero() {
        when(repository.dailySales(period("2026-12-07T17:00:00Z", "2026-12-08T17:00:00Z")))
                .thenReturn(List.of(new SalesReport.DailySales(START, BigDecimal.ZERO, 1)));

        var summary = service.summary(START, START, 0);

        assertThat(summary.points()).singleElement().extracting(SalesReport.ChartPoint::height).isEqualTo(0);
        assertThat(summary.totals().invoiceCount()).isEqualTo(1);
        assertThat(summary.totals().revenue()).isZero();
    }

    private SalesReport.Period period(String start, String end) {
        return new SalesReport.Period(Timestamp.from(Instant.parse(start)), Timestamp.from(Instant.parse(end)));
    }
}
