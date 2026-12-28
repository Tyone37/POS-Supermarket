package pos.service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pos.config.PosTime;
import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Scrum57DailyRevenueTest {
    private static final LocalDate FROM = LocalDate.of(2024, 2, 28);
    private final SalesReportRepository repository = mock(SalesReportRepository.class);
    private final SalesReportService service = new SalesReportService(repository);

    @Test
    void ac1ListsEachDayOnceInAscendingOrder() {
        var end = FROM.plusDays(3);
        var sales = IntStream.range(0, 4).mapToObj(i -> sale(FROM.plusDays(i), "10.25", i + 1)).toList();
        data(FROM, end, sales);
        assertThat(service.summary(FROM, end).daily().rows()).containsExactlyElementsOf(sales);
    }

    @Test
    void ac2FillsMissingDaysBeforeBetweenAndAfterSalesWithZero() {
        var end = FROM.plusDays(4);
        data(FROM, end, List.of(sale(FROM.plusDays(1), "10.50", 1), sale(FROM.plusDays(3), "20.25", 2)));
        assertThat(service.summary(FROM, end).daily().rows()).containsExactly(
                sale(FROM, "0", 0), sale(FROM.plusDays(1), "10.50", 1), sale(FROM.plusDays(2), "0", 0),
                sale(FROM.plusDays(3), "20.25", 2), sale(end, "0", 0));
    }

    @Test
    void ac2EntireEmptyPeriodStillListsEveryDay() {
        var end = FROM.plusDays(4);
        data(FROM, end, List.of());
        var summary = service.summary(FROM, end);
        assertThat(summary.daily().rows()).containsExactlyElementsOf(
                FROM.datesUntil(end.plusDays(1)).map(day -> sale(day, "0", 0)).toList());
        assertThat(summary.totals().revenue()).isZero();
    }

    @Test
    void ac3DailyAmountsAndInvoiceCountsReconcileAcrossAllPages() {
        var end = FROM.plusDays(51);
        data(FROM, end, List.of(sale(FROM, "30000.50", 2), sale(FROM.plusDays(24), "10000.00", 1),
                sale(FROM.plusDays(25), "899.50", 1), sale(FROM.plusDays(49), "10.00", 1), sale(end, "90.00", 1)));
        var pages = IntStream.range(0, 3).mapToObj(page -> service.summary(FROM, end, page)).toList();
        var rows = pages.stream().flatMap(summary -> summary.daily().rows().stream()).toList();
        assertThat(rows.stream().map(SalesReport.DailySales::revenue).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("41000.00");
        assertThat(rows.stream().mapToLong(SalesReport.DailySales::invoiceCount).sum()).isEqualTo(6);
        assertThat(pages).allSatisfy(summary -> {
            assertThat(summary.totals().revenue()).isEqualByComparingTo("41000.00");
            assertThat(summary.totals().invoiceCount()).isEqualTo(6);
        });
    }

    @Test
    void ac4SingleDayWithSalesShowsOnlyThatDay() {
        var row = sale(FROM, "15000.75", 2);
        data(FROM, FROM, List.of(row));
        var summary = service.summary(FROM, FROM);
        assertThat(summary.daily().rows()).containsExactly(row);
        assertThat(summary.daily().pageCount()).isEqualTo(1);
        assertThat(summary.totals().revenue()).isEqualByComparingTo("15000.75");
    }

    @Test
    void ac4SingleDayWithoutSalesShowsOneZeroRow() {
        data(FROM, FROM, List.of());
        var summary = service.summary(FROM, FROM);
        assertThat(summary.daily().rows()).containsExactly(sale(FROM, "0", 0));
        assertThat(summary.daily().pageCount()).isEqualTo(1);
        assertThat(summary.totals().invoiceCount()).isZero();
    }

    @ParameterizedTest(name = "calendar {0} to {1}")
    @CsvSource({"2024-02-28,2024-03-01,3", "2025-02-28,2025-03-01,2", "2026-12-31,2027-01-01,2"})
    void calendarBoundariesDoNotSkipOrInventDates(LocalDate from, LocalDate end, int expectedDays) {
        data(from, end, List.of());
        var rows = service.summary(from, end).daily().rows();
        assertThat(rows).hasSize(expectedDays);
        assertThat(rows).extracting(SalesReport.DailySales::day)
                .containsExactlyElementsOf(from.datesUntil(end.plusDays(1)).toList());
    }

    @ParameterizedTest(name = "{0} days -> {1} pages, last page {2} rows")
    @CsvSource({"25,1,25", "26,2,1", "50,2,25", "51,3,1"})
    void paginationHasNoMissingOrRepeatedDayAtPageBoundaries(int days, int pageCount, int lastSize) {
        var end = FROM.plusDays(days - 1);
        var sales = FROM.datesUntil(end.plusDays(1)).map(day -> sale(day, "1.01", 1)).toList();
        data(FROM, end, sales);
        var pages = IntStream.range(0, pageCount).mapToObj(page -> service.summary(FROM, end, page).daily()).toList();
        assertThat(pages).allSatisfy(page -> assertThat(page.pageCount()).isEqualTo(pageCount));
        assertThat(pages.getLast().rows()).hasSize(lastSize);
        assertThat(pages.stream().flatMap(page -> page.rows().stream()).toList()).containsExactlyElementsOf(sales);
    }

    @Test
    void negativePageUsesFirstPage() {
        data(FROM, FROM.plusDays(25), List.of());
        var page = service.summary(FROM, FROM.plusDays(25), -1).daily();
        assertThat(page.page()).isZero();
        assertThat(page.rows()).hasSize(25);
        assertThat(page.rows().getFirst().day()).isEqualTo(FROM);
    }

    @Test
    void pageAboveRangeUsesLastPage() {
        var end = FROM.plusDays(25);
        data(FROM, end, List.of(sale(end, "12.34", 1)));
        var page = service.summary(FROM, end, Integer.MAX_VALUE).daily();
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.rows()).containsExactly(sale(end, "12.34", 1));
    }

    @Test
    void periodUsesVietnamMidnightsAndIncludesTheWholeFinalDay() {
        var end = LocalDate.of(2027, 1, 1);
        var from = end.minusDays(1);
        data(from, end, List.of());
        service.summary(from, end);
        verify(repository).dailySales(new SalesReport.Period(
                Timestamp.from(java.time.Instant.parse("2026-12-30T17:00:00Z")),
                Timestamp.from(java.time.Instant.parse("2027-01-01T17:00:00Z"))));
    }

    private void data(LocalDate from, LocalDate end, List<SalesReport.DailySales> rows) {
        when(repository.dailySales(new SalesReport.Period(
                Timestamp.from(from.atStartOfDay(PosTime.BUSINESS_ZONE).toInstant()),
                Timestamp.from(end.plusDays(1).atStartOfDay(PosTime.BUSINESS_ZONE).toInstant())))).thenReturn(rows);
    }

    private static SalesReport.DailySales sale(LocalDate day, String revenue, long count) {
        return new SalesReport.DailySales(day, new BigDecimal(revenue), count);
    }
}
