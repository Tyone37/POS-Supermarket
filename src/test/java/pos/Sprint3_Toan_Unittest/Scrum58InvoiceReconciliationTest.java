package pos.Sprint3_Toan_Unittest;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;
import pos.service.SalesReportService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class Scrum58InvoiceReconciliationTest {
    private static final LocalDate FROM = LocalDate.of(2026, 12, 8);
    private static final LocalDate TO = FROM.plusDays(5);
    private static final SalesReport.Period PERIOD = new SalesReport.Period(
            Timestamp.from(Instant.parse("2026-12-07T17:00:00Z")),
            Timestamp.from(Instant.parse("2026-12-13T17:00:00Z")));

    @ParameterizedTest
    @MethodSource("pagination")
    void usesTheSamePeriodAndKeepsWholePeriodTotals(long count, int requested, int expectedPage, boolean hasNext) {
        var repository = mock(SalesReportRepository.class);
        var amount = BigDecimal.valueOf(count).multiply(new BigDecimal("225.50"));
        when(repository.aggregate(PERIOD)).thenReturn(new SalesReportRepository.Aggregate(amount, count));
        var row = new SalesReport.InvoiceRow(7L, "HD-07", PERIOD.startInclusive(), "Thu ngân", "CA-03",
                new BigDecimal("225.50"));
        if (count > 0) {
            when(repository.invoices(PERIOD, expectedPage * 25, 25)).thenReturn(List.of(row));
        }

        var result = new SalesReportService(repository).reconcile(FROM, TO, requested);

        assertThat(result.page()).isEqualTo(expectedPage);
        assertThat(result.hasNext()).isEqualTo(hasNext);
        assertThat(result.totals().revenue()).isEqualByComparingTo(amount);
        assertThat(result.totals().invoiceCount()).isEqualTo(count);
        assertThat(result.invoices()).containsExactlyElementsOf(count == 0 ? List.of() : List.of(row));
        verify(repository).aggregate(PERIOD);
        if (count > 0) {
            verify(repository).invoices(PERIOD, expectedPage * 25, 25);
        }
        verifyNoMoreInteractions(repository);
    }

    static Stream<Arguments> pagination() {
        var regular = Stream.of(0L, 1L, 24L, 25L, 26L, 49L, 50L, 51L, 99L, Long.MAX_VALUE)
                .flatMap(count -> Stream.of(Integer.MIN_VALUE, -1, 0, 1, 2, 3, Integer.MAX_VALUE)
                        .map(requested -> {
                            long lastPage = count == 0 ? 0 : (count - 1) / 25;
                            int expectedPage = requested < 0 ? 0 : (int) Math.min(requested,
                                    Math.min(lastPage, 85_899_345));
                            return Arguments.of(count, requested, expectedPage, expectedPage < lastPage);
                        }));
        return Stream.concat(regular, Stream.of(
                Arguments.of(51L, 24, 2, false),
                Arguments.of(99L, 4, 3, false),
                Arguments.of(Long.MAX_VALUE, 85_899_344, 85_899_344, true),
                Arguments.of(Long.MAX_VALUE, 85_899_345, 85_899_345, true),
                Arguments.of(Long.MAX_VALUE, 85_899_346, 85_899_345, true)));
    }
}
