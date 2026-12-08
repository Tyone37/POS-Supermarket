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
    @CsvSource({"51,-1,0,true", "51,1,1,true", "51,2147483647,2,false", "25,1,0,false",
            "26,0,0,true", "26,1,1,false", "50,1,1,false", "51,2,2,false"})
    void pagesTheCompleteRankingInTheSelectedBusinessPeriod(
            long productCount, int requestedPage, int page, boolean hasNext) {
        var row = new SalesReport.ProductRow(91L, "Gạo thơm", new BigDecimal("3.500"),
                new BigDecimal("12345.67"));
        int offset = page * 25;
        when(repository.countProducts(PERIOD)).thenReturn(productCount);
        when(repository.topProducts(PERIOD, offset, 25)).thenReturn(List.of(row));

        var ranking = service.products(FROM, TO, requestedPage);

        assertThat(ranking).isEqualTo(new SalesReport.ProductRanking(List.of(row), page, offset + 1, hasNext));
        verify(repository).countProducts(PERIOD);
        verify(repository).topProducts(PERIOD, offset, 25);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void returnsAnEmptyFirstPageWhenThePeriodHasNoCompletedProductLines() {
        when(repository.countProducts(PERIOD)).thenReturn(0L);

        var ranking = service.products(FROM, TO, 5);

        assertThat(ranking).isEqualTo(new SalesReport.ProductRanking(List.of(), 0, 1, false));
        verify(repository).countProducts(PERIOD);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void successivePagesKeepContinuousRanksAndDoNotLoseOrRepeatProducts() {
        when(repository.countProducts(PERIOD)).thenReturn(51L);
        var expected = java.util.stream.LongStream.rangeClosed(1, 51).mapToObj(id ->
                new SalesReport.ProductRow(id, "SP-" + id, BigDecimal.ONE, BigDecimal.TEN)).toList();
        when(repository.topProducts(PERIOD, 0, 25)).thenReturn(expected.subList(0, 25));
        when(repository.topProducts(PERIOD, 25, 25)).thenReturn(expected.subList(25, 50));
        when(repository.topProducts(PERIOD, 50, 25)).thenReturn(expected.subList(50, 51));

        var pages = java.util.stream.IntStream.range(0, 3)
                .mapToObj(page -> service.products(FROM, TO, page)).toList();

        assertThat(pages).extracting(SalesReport.ProductRanking::firstRank).containsExactly(1L, 26L, 51L);
        assertThat(pages.stream().flatMap(page -> page.rows().stream()).toList()).containsExactlyElementsOf(expected);
    }

    @Test
    void singleDayRankingUsesVietnamMidnightsIncludingTheWholeFinalDay() {
        var expected = new SalesReport.Period(Timestamp.from(Instant.parse("2026-12-07T17:00:00Z")),
                Timestamp.from(Instant.parse("2026-12-08T17:00:00Z")));
        when(repository.countProducts(expected)).thenReturn(0L);

        service.products(FROM, FROM, 0);

        verify(repository).countProducts(expected);
        verifyNoMoreInteractions(repository);
    }
}
