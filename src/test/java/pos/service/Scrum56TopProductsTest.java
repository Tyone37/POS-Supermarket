package pos.service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class Scrum56TopProductsTest {
    private static final LocalDate FROM = LocalDate.of(2026, 12, 8);
    private static final LocalDate TO = FROM.plusDays(1);
    private static final SalesReport.Period PERIOD = new SalesReport.Period(
            Timestamp.from(Instant.parse("2026-12-07T17:00:00Z")),
            Timestamp.from(Instant.parse("2026-12-09T17:00:00Z")));

    private final SalesReportRepository repository = mock(SalesReportRepository.class);
    private final SalesReportService service = new SalesReportService(repository);

    @ParameterizedTest
    @CsvSource({"51,-1,0,true", "51,1,1,true", "51,2147483647,2,false", "25,1,0,false"})
    void pagesTheCompleteRankingUsingTheSamePeriodAsTheSummary(
            long productCount, int requestedPage, int page, boolean hasNext) {
        var row = new SalesReport.ProductRow(91L, "Gạo thơm", new BigDecimal("3.500"),
                new BigDecimal("12345.67"));
        int offset = page * 25;
        when(repository.dailySales(PERIOD)).thenReturn(List.of(
                new SalesReport.DailySales(FROM, new BigDecimal("30000.00"), 1),
                new SalesReport.DailySales(TO, new BigDecimal("40000.00"), 2)));
        when(repository.countProducts(PERIOD)).thenReturn(productCount);
        when(repository.topProducts(PERIOD, offset, 25)).thenReturn(List.of(row));

        var summary = service.summary(FROM, TO, requestedPage);

        assertThat(summary.products()).isEqualTo(new SalesReport.ProductRanking(List.of(row), page, offset + 1, hasNext));
        assertThat(summary.totals().invoiceCount()).isEqualTo(3);
        assertThat(summary.totals().revenue()).isEqualByComparingTo("70000.00");
        verify(repository).dailySales(PERIOD);
        verify(repository).countProducts(PERIOD);
        verify(repository).topProducts(PERIOD, offset, 25);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsAnEmptyFirstPageWhenThereAreNoCompletedInvoices() {
        when(repository.dailySales(PERIOD)).thenReturn(List.of());

        var summary = service.summary(FROM, TO, 5);

        assertThat(summary.products()).isEqualTo(new SalesReport.ProductRanking(List.of(), 0, 1, false));
        verify(repository).dailySales(PERIOD);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsAnEmptyFirstPageWhenCompletedInvoicesHaveNoProductLines() {
        when(repository.dailySales(PERIOD)).thenReturn(List.of(
                new SalesReport.DailySales(FROM, BigDecimal.ZERO, 1)));
        when(repository.countProducts(PERIOD)).thenReturn(0L);

        var summary = service.summary(FROM, TO, 5);

        assertThat(summary.products()).isEqualTo(new SalesReport.ProductRanking(List.of(), 0, 1, false));
        verify(repository).dailySales(PERIOD);
        verify(repository).countProducts(PERIOD);
        verifyNoMoreInteractions(repository);
    }
}
