package pos.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;
import pos.dto.SalesReport;

@Repository
public class SalesReportRepository {
    private static final String COMPLETED_IN_PERIOD = """
            from InvoiceEntity i, OrderEntity o, PaymentEntity p, ShiftEntity s
            where i.orderId = o.id and i.paymentId = p.id and p.orderId = o.id
              and o.shiftId = s.id
              and i.status = 'ISSUED' and o.status = 'PAID' and p.status = 'SUCCESS'
              and i.issuedAt >= :start and i.issuedAt < :end
            """;

    private final EntityManager entityManager;

    public SalesReportRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public long count(SalesReport.Period period) {
        return inPeriod("select count(i.id)\n" + COMPLETED_IN_PERIOD, Long.class, period)
                .getSingleResult();
    }

    private <T> TypedQuery<T> inPeriod(String jpql, Class<T> type, SalesReport.Period period) {
        return entityManager.createQuery(jpql, type)
                .setParameter("start", period.startInclusive())
                .setParameter("end", period.endExclusive());
    }

}
