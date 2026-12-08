package pos.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import pos.dto.SalesReport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Scrum57DailySalesQueryTest {
    @Test
    void groupsCompletedInvoiceTotalsByVietnamDateWithinTheSelectedBoundaries() {
        var manager = mock(EntityManager.class);
        @SuppressWarnings("unchecked")
        TypedQuery<SalesReport.DailySales> query = mock(TypedQuery.class, RETURNS_SELF);
        var period = new SalesReport.Period(Timestamp.from(Instant.parse("2024-02-27T17:00:00Z")),
                Timestamp.from(Instant.parse("2024-02-29T17:00:00Z")));
        var row = new SalesReport.DailySales(LocalDate.of(2024, 2, 28), new BigDecimal("10000.50"), 1);
        when(manager.createQuery(anyString(), eq(SalesReport.DailySales.class))).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(row));

        assertThat(new SalesReportRepository(manager).dailySales(period)).containsExactly(row);

        var jpql = ArgumentCaptor.forClass(String.class);
        verify(manager).createQuery(jpql.capture(), eq(SalesReport.DailySales.class));
        var day = "cast(timestampadd(hour, 7, i.issuedAt) as LocalDate)";
        assertThat(jpql.getValue()).contains("sum(i.totalAmount)", "count(i.id)", "i.status = 'ISSUED'",
                "o.status = 'PAID'", "p.status = 'SUCCESS'", "i.issuedAt >= :start", "i.issuedAt < :end",
                "group by " + day + " order by " + day).doesNotContain("RefundPaymentEntity");
        verify(query).setParameter("start", period.startInclusive());
        verify(query).setParameter("end", period.endExclusive());
    }
}
