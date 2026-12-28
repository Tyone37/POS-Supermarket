package pos.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.dialect.MySQLDialect;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import pos.dto.SalesReport;
import pos.entity.InvoiceEntity;
import pos.entity.OrderEntity;
import pos.entity.OrderItemEntity;
import pos.entity.PaymentEntity;
import pos.entity.ShiftEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Scrum56TopProductsQueryTest {
    private static final SalesReport.Period PERIOD = new SalesReport.Period(
            Timestamp.from(Instant.parse("2026-12-07T17:00:00Z")),
            Timestamp.from(Instant.parse("2026-12-08T17:00:00Z")));
    private static SessionFactory sessions;

    private final EntityManager entityManager = mock(EntityManager.class);
    private final SalesReportRepository repository = new SalesReportRepository(entityManager);

    @BeforeAll
    static void configureHibernateWithoutJdbc() {
        sessions = new Configuration()
                .setProperty("hibernate.dialect", MySQLDialect.class.getName())
                .setProperty("hibernate.boot.allow_jdbc_metadata_access", "false")
                .setProperty("hibernate.hbm2ddl.auto", "none")
                .addAnnotatedClass(InvoiceEntity.class)
                .addAnnotatedClass(OrderEntity.class)
                .addAnnotatedClass(OrderItemEntity.class)
                .addAnnotatedClass(PaymentEntity.class)
                .addAnnotatedClass(ShiftEntity.class)
                .buildSessionFactory();
    }

    @AfterAll
    static void closeHibernate() {
        if (sessions != null) {
            sessions.close();
        }
    }

    @Test
    void aggregatesHistoricalLinesByProductAndSortsBeforePaging() {
        var query = stubQuery(SalesReport.ProductRow.class);
        var row = new SalesReport.ProductRow(91L, "Gạo thơm", new BigDecimal("3.500"),
                new BigDecimal("12345.67"));
        when(query.setFirstResult(25)).thenReturn(query);
        when(query.setMaxResults(25)).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(row));

        assertThat(repository.topProducts(PERIOD, 25, 25)).containsExactly(row);

        String hql = capturedQuery(SalesReport.ProductRow.class);
        assertValidHql(hql, SalesReport.ProductRow.class);
        assertCompletedLines(hql);
        assertThat(hql).contains(
                "l.productNameSnapshot as productName",
                "sum(l.quantity) over (partition by l.productId)",
                "sum(l.lineTotal) over (partition by l.productId)",
                "row_number() over (",
                "partition by l.productId order by i.issuedAt desc, i.id desc, l.id desc",
                "where sales.recency = 1",
                "order by sales.quantity desc, sales.revenue desc, sales.productName asc, sales.productId asc");
        verify(query).setParameter("start", PERIOD.startInclusive());
        verify(query).setParameter("end", PERIOD.endExclusive());
        verify(query).setFirstResult(25);
        verify(query).setMaxResults(25);
    }

    @Test
    void countsDistinctProductIdsWithTheSameInvoiceAndPeriodFilters() {
        var query = stubQuery(Long.class);
        when(query.getSingleResult()).thenReturn(42L);

        assertThat(repository.countProducts(PERIOD)).isEqualTo(42);

        String hql = capturedQuery(Long.class);
        assertValidHql(hql, Long.class);
        assertCompletedLines(hql);
        assertThat(hql).contains("count(distinct l.productId)");
        verify(query).setParameter("start", PERIOD.startInclusive());
        verify(query).setParameter("end", PERIOD.endExclusive());
    }

    private void assertCompletedLines(String hql) {
        assertThat(hql).contains("OrderItemEntity l", "l.orderId = i.orderId",
                "i.orderId = o.id", "i.paymentId = p.id", "p.orderId = o.id", "o.shiftId = s.id",
                "i.status = 'ISSUED'", "o.status = 'PAID'", "p.status = 'SUCCESS'",
                "i.issuedAt >= :start", "i.issuedAt < :end")
                .doesNotContain("ProductEntity", "RefundPaymentEntity", "l.unitPrice");
    }

    private <T> void assertValidHql(String hql, Class<T> resultType) {
        try (var session = sessions.openSession()) {
            assertThatCode(() -> session.createQuery(hql, resultType)).doesNotThrowAnyException();
        }
    }

    private <T> TypedQuery<T> stubQuery(Class<T> resultType) {
        @SuppressWarnings("unchecked")
        TypedQuery<T> query = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(resultType))).thenReturn(query);
        when(query.setParameter("start", PERIOD.startInclusive())).thenReturn(query);
        when(query.setParameter("end", PERIOD.endExclusive())).thenReturn(query);
        return query;
    }

    private <T> String capturedQuery(Class<T> resultType) {
        var hql = ArgumentCaptor.forClass(String.class);
        verify(entityManager).createQuery(hql.capture(), eq(resultType));
        return hql.getValue();
    }
}
