package pos.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.util.List;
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

    public Aggregate aggregate(SalesReport.Period period) {
        Object[] row = inPeriod("select sum(i.totalAmount), count(i.id)\n" + COMPLETED_IN_PERIOD,
                Object[].class, period).getSingleResult();
        BigDecimal revenue = row[0] == null ? BigDecimal.ZERO : (BigDecimal) row[0];
        return new Aggregate(revenue, (Long) row[1]);
    }

    public List<SalesReport.DailySales> dailySales(SalesReport.Period period) {
        // Invoice timestamps are stored in UTC. Modern POS sales use Vietnam time (UTC+07:00).
        String businessDay = "cast(timestampadd(hour, 7, i.issuedAt) as LocalDate)";
        return inPeriod("select new pos.dto.SalesReport$DailySales(" + businessDay
                        + ", sum(i.totalAmount), count(i.id))\n" + COMPLETED_IN_PERIOD
                        + " group by " + businessDay + " order by " + businessDay,
                SalesReport.DailySales.class, period).getResultList();
    }

    public List<SalesReport.InvoiceRow> invoices(SalesReport.Period period, int offset, int limit) {
        return inPeriod("""
                select new pos.dto.SalesReport$InvoiceRow(i.id, i.invoiceNo, i.issuedAt,
                    i.cashierNameSnapshot, s.shiftNo, i.totalAmount)
                """ + COMPLETED_IN_PERIOD + " order by i.issuedAt desc, i.id desc",
                SalesReport.InvoiceRow.class, period)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultList();
    }

    private <T> TypedQuery<T> inPeriod(String jpql, Class<T> type, SalesReport.Period period) {
        return entityManager.createQuery(jpql, type)
                .setParameter("start", period.startInclusive())
                .setParameter("end", period.endExclusive());
    }

    public record Aggregate(BigDecimal revenue, long invoiceCount) {}
}
