package pos.Sprint3_Toan_Unittest;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Scrum54ReportRevenueTest {
    @ParameterizedTest
    @MethodSource("aggregates")
    void queriesOnlyCompletedSalesInTheRequestedPeriodAndPreservesDecimalRevenue(
            SalesReport.Period period, BigDecimal sum, long count) {
        var manager = mock(EntityManager.class);
        @SuppressWarnings("unchecked")
        TypedQuery<Object[]> query = mock(TypedQuery.class);
        when(manager.createQuery(anyString(), eq(Object[].class))).thenReturn(query);
        when(query.setParameter("start", period.startInclusive())).thenReturn(query);
        when(query.setParameter("end", period.endExclusive())).thenReturn(query);
        when(query.getSingleResult()).thenReturn(new Object[]{sum, count});

        var aggregate = new SalesReportRepository(manager).aggregate(period);

        var jpql = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(manager).createQuery(jpql.capture(), eq(Object[].class));
        assertThat(jpql.getValue()).contains("sum(i.totalAmount)", "count(i.id)", "i.status = 'ISSUED'",
                "o.status = 'PAID'", "p.status = 'SUCCESS'", "i.paymentId = p.id", "p.orderId = o.id",
                "i.issuedAt >= :start", "i.issuedAt < :end")
                .doesNotContain("RefundPaymentEntity", "amountReceived", "changeAmount", "openingCash");
        verify(query).setParameter("start", period.startInclusive());
        verify(query).setParameter("end", period.endExclusive());
        assertThat(aggregate.revenue()).isEqualByComparingTo(sum == null ? BigDecimal.ZERO : sum);
        assertThat(aggregate.invoiceCount()).isEqualTo(count);
    }

    static Stream<Arguments> aggregates() {
        return Stream.of("2024-02-28T17:00:00Z", "2026-04-29T17:00:00Z", "2026-07-31T17:00:00Z",
                "2026-12-30T17:00:00Z", "2027-01-01T17:00:00Z")
                .map(Instant::parse)
                .flatMap(start -> Stream.of(1, 2, 7, 31).flatMap(days -> {
                    var period = new SalesReport.Period(Timestamp.from(start),
                            Timestamp.from(start.plusSeconds(86_400L * days)));
                    return Stream.of(Arguments.of(period, null, 0L),
                            Arguments.of(period, new BigDecimal("0.00"), 1L),
                            Arguments.of(period, new BigDecimal("30750.01"), 2L),
                            Arguments.of(period, new BigDecimal("10000000000000000.99"), 25L),
                            Arguments.of(period, new BigDecimal("999999999999999999.98"), 100L));
                }));
    }
}
