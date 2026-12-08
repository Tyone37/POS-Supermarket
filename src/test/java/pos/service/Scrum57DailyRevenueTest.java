package pos.service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class Scrum57DailyRevenueTest {
    private static final LocalDate FROM = LocalDate.of(2024, 2, 28);
    private final SalesReportRepository repository = mock(SalesReportRepository.class);
    private final SalesReportService service = new SalesReportService(repository);

    @Test
    void includesEveryCalendarDayAcrossPagesAndMatchesThePeriodTotal() {
        var to = FROM.plusDays(51);
        var period = period("2024-02-27T17:00:00Z", "2024-04-19T17:00:00Z");
        var activeDays = List.of(sale(0, "30000.50", 2), sale(24, "10000.00", 1),
                sale(25, "899.50", 1), sale(49, "10.00", 1), sale(51, "90.00", 1));
        when(repository.dailySales(period)).thenReturn(activeDays);

        var first = service.summary(FROM, to, -1);
        var second = service.summary(FROM, to, 1);
        var last = service.summary(FROM, to, Integer.MAX_VALUE);
        var pages = List.of(first, second, last);
        var rows = pages.stream().flatMap(summary -> summary.daily().rows().stream()).toList();

        assertThat(pages).extracting(summary -> summary.daily().page()).containsExactly(0, 1, 2);
        assertThat(pages).extracting(summary -> summary.daily().rows().size()).containsExactly(25, 25, 2);
        assertThat(rows).extracting(SalesReport.DailySales::day)
                .containsExactlyElementsOf(FROM.datesUntil(to.plusDays(1)).toList());
        assertThat(rows.get(1)).isEqualTo(new SalesReport.DailySales(LocalDate.of(2024, 2, 29), BigDecimal.ZERO, 0));
        assertThat(rows.stream().filter(row -> row.invoiceCount() != 0)).containsExactlyElementsOf(activeDays);
        assertThat(rows.stream().map(SalesReport.DailySales::revenue).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("41000.00");
        assertThat(pages).allSatisfy(summary -> {
            assertThat(summary.daily().pageCount()).isEqualTo(3);
            assertThat(summary.grouped()).isTrue();
            assertThat(summary.totals().revenue()).isEqualByComparingTo("41000.00");
            assertThat(summary.totals().invoiceCount()).isEqualTo(6);
        });
        verify(repository, times(3)).dailySales(period);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsOneZeroRowForAnEmptySingleDay() {
        var period = period("2024-02-27T17:00:00Z", "2024-02-28T17:00:00Z");
        when(repository.dailySales(period)).thenReturn(List.of());

        var summary = service.summary(FROM, FROM, 10);

        assertThat(summary.daily().page()).isZero();
        assertThat(summary.daily().pageCount()).isEqualTo(1);
        assertThat(summary.daily().rows()).containsExactly(new SalesReport.DailySales(FROM, BigDecimal.ZERO, 0));
        assertThat(summary.totals().revenue()).isZero();
        assertThat(summary.totals().invoiceCount()).isZero();
    }

    private static SalesReport.DailySales sale(int offset, String revenue, long count) {
        return new SalesReport.DailySales(FROM.plusDays(offset), new BigDecimal(revenue), count);
    }

    private static SalesReport.Period period(String start, String end) {
        return new SalesReport.Period(Timestamp.from(Instant.parse(start)), Timestamp.from(Instant.parse(end)));
    }
}
