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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class SalesReportServiceTest {
    private static final LocalDate START = LocalDate.of(2026, 12, 8);
    private static final Timestamp START_UTC = timestamp("2026-12-07T17:00:00Z");
    private static final Timestamp NEXT_DAY_UTC = timestamp("2026-12-08T17:00:00Z");
    private static final SalesReport.Period SINGLE_DAY = new SalesReport.Period(START_UTC, NEXT_DAY_UTC);

    private final SalesReportRepository repository = mock(SalesReportRepository.class);
    private final SalesReportService service = new SalesReportService(repository);

    @Test
    void scrum53SingleDayUsesVietnamMidnightAndReturnsZerosForEmptyPeriod() {
        when(repository.aggregate(SINGLE_DAY)).thenReturn(new SalesReportRepository.Aggregate(BigDecimal.ZERO, 0));

        var result = service.totals(START, START);

        assertThat(result.invoiceCount()).isZero();
        assertThat(result.revenue()).isZero();
        assertThat(result.averageInvoiceValue()).isZero();
    }

    @Test
    void scrum54And55UseTheSamePeriodForRevenueCountAndAverage() {
        var twoDays = new SalesReport.Period(START_UTC, timestamp("2026-12-09T17:00:00Z"));
        when(repository.aggregate(twoDays))
                .thenReturn(new SalesReportRepository.Aggregate(new BigDecimal("100000.00"), 3));
        when(repository.aggregate(SINGLE_DAY))
                .thenReturn(new SalesReportRepository.Aggregate(new BigDecimal("30000.50"), 1));

        var widerPeriod = service.totals(START, START.plusDays(1));
        var narrowerPeriod = service.totals(START, START);

        assertThat(widerPeriod.revenue()).isEqualByComparingTo("100000.00");
        assertThat(widerPeriod.invoiceCount()).isEqualTo(3);
        assertThat(widerPeriod.averageInvoiceValue()).isEqualByComparingTo("33333.33");
        assertThat(narrowerPeriod.revenue()).isEqualByComparingTo("30000.50");
        assertThat(narrowerPeriod.invoiceCount()).isEqualTo(1);
        assertThat(narrowerPeriod.averageInvoiceValue()).isEqualByComparingTo("30000.50");
    }

    @Test
    void scrum58RetainsWholePeriodTotalsOnLastPage() {
        var row = new SalesReport.InvoiceRow(1L, "HD-01", START_UTC, "Thu ngân", "CA-01", new BigDecimal("10.50"));
        when(repository.aggregate(SINGLE_DAY))
                .thenReturn(new SalesReportRepository.Aggregate(new BigDecimal("270.50"), 26));
        when(repository.invoices(SINGLE_DAY, 25, 25)).thenReturn(List.of(row));

        var result = service.reconcile(START, START, 1);

        assertThat(result.invoices()).containsExactly(row);
        assertThat(result.totals().revenue()).isEqualByComparingTo("270.50");
        assertThat(result.totals().invoiceCount()).isEqualTo(26);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.hasNext()).isFalse();
    }

    @Test
    void scrum58EmptyPeriodDoesNotQueryInvoiceRows() {
        when(repository.aggregate(SINGLE_DAY)).thenReturn(new SalesReportRepository.Aggregate(BigDecimal.ZERO, 0));

        var result = service.reconcile(START, START, 5);

        assertThat(result.invoices()).isEmpty();
        assertThat(result.page()).isZero();
        assertThat(result.hasNext()).isFalse();
        verify(repository).aggregate(SINGLE_DAY);
        verifyNoMoreInteractions(repository);
    }

    private static Timestamp timestamp(String instant) {
        return Timestamp.from(Instant.parse(instant));
    }
}
