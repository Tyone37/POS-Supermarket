package pos.Sprint3_Toan_Unittest;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;
import pos.service.SalesReportService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Scrum55InvoiceMetricsTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 8);
    private static final SalesReport.Period PERIOD = new SalesReport.Period(
            Timestamp.from(Instant.parse("2026-12-07T17:00:00Z")),
            Timestamp.from(Instant.parse("2026-12-08T17:00:00Z")));

    @ParameterizedTest
    @MethodSource("metrics")
    void calculatesSynchronizedRevenueCountAndAverage(BigDecimal revenue, long count, BigDecimal average) {
        var repository = mock(SalesReportRepository.class);
        when(repository.aggregate(PERIOD)).thenReturn(new SalesReportRepository.Aggregate(revenue, count));

        var totals = new SalesReportService(repository).totals(DAY, DAY);

        assertThat(totals.revenue()).isEqualByComparingTo(revenue);
        assertThat(totals.invoiceCount()).isEqualTo(count);
        assertThat(totals.averageInvoiceValue()).isEqualByComparingTo(average);
        verify(repository).aggregate(PERIOD);
        verifyNoMoreInteractions(repository);
    }

    static Stream<Arguments> metrics() {
        return Stream.concat(Stream.of(Arguments.of(BigDecimal.ZERO, 0L, BigDecimal.ZERO)),
                Stream.of("0.00", "0.01", "0.02", "0.99", "1.00", "999.99", "15000.00",
                        "5000000000.01", "9999999999999999.99")
                        .map(BigDecimal::new).flatMap(base -> Stream.of(2L, 3L, 4L, 25L, 100L, 1000L)
                                .flatMap(count -> Stream.of(
                                        Arguments.of(base.multiply(BigDecimal.valueOf(count)), count, base),
                                        roundedBoundary(base, count)))));
    }

    private static Arguments roundedBoundary(BigDecimal base, long count) {
        long extraCents = (count + 1) / 2;
        var revenue = base.multiply(BigDecimal.valueOf(count)).add(BigDecimal.valueOf(extraCents, 2));
        return Arguments.of(revenue, count, base.add(new BigDecimal("0.01")));
    }
}
