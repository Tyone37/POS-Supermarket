package pos.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Repository;
import pos.dto.SalesReport;

@Repository
public class SalesReportRepository {
    private static final String SALES_SOURCES = "from InvoiceEntity i, OrderEntity o, PaymentEntity p, ShiftEntity s";
    private static final String COMPLETED_FILTER = """
            where i.orderId = o.id and i.paymentId = p.id and p.orderId = o.id
              and o.shiftId = s.id
              and i.status = 'ISSUED' and o.status = 'PAID' and p.status = 'SUCCESS'
              and i.issuedAt >= :start and i.issuedAt < :end
            """;
    private static final String COMPLETED_IN_PERIOD = SALES_SOURCES + "\n" + COMPLETED_FILTER;
    private static final String COMPLETED_LINES_IN_PERIOD = SALES_SOURCES
            + ", OrderItemEntity l\n" + COMPLETED_FILTER + "and l.orderId = i.orderId\n";
    private static final String COMPLETED_RETURNS_FILTER = """
            where r.status = 'COMPLETED'
              and r.completedAt >= :start and r.completedAt < :end
            """;

    private final EntityManager entityManager;

    public SalesReportRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Aggregate aggregate(SalesReport.Period period) {
        Object[] row = inPeriod("select sum(i.totalAmount), count(i.id)\n" + COMPLETED_IN_PERIOD,
                Object[].class, period).getSingleResult();
        BigDecimal grossRevenue = row[0] == null ? BigDecimal.ZERO : (BigDecimal) row[0];
        var returnQuery = inPeriodOrNull("select coalesce(sum(r.returnAmount), 0) from ReturnReceiptEntity r\n"
                + COMPLETED_RETURNS_FILTER, BigDecimal.class, period);
        BigDecimal returned = returnQuery == null ? BigDecimal.ZERO : returnQuery.getSingleResult();
        BigDecimal netRevenue = grossRevenue.subtract(returned == null ? BigDecimal.ZERO : returned);
        return new Aggregate(netRevenue, (Long) row[1]);
    }

    public List<SalesReport.DailySales> dailySales(SalesReport.Period period) {
        // Invoice timestamps are stored in UTC. Modern POS sales use Vietnam time (UTC+07:00).
        String businessDay = "cast(timestampadd(hour, 7, i.issuedAt) as LocalDate)";
        var sales = inPeriod("select new pos.dto.SalesReport$DailySales(" + businessDay
                        + ", sum(i.totalAmount), count(i.id))\n" + COMPLETED_IN_PERIOD
                        + " group by " + businessDay + " order by " + businessDay,
                SalesReport.DailySales.class, period).getResultList();
        String returnDay = "cast(timestampadd(hour, 7, r.completedAt) as LocalDate)";
        var returnQuery = inPeriodOrNull("select " + returnDay + ", sum(r.returnAmount) from ReturnReceiptEntity r\n"
                        + COMPLETED_RETURNS_FILTER + " group by " + returnDay,
                Object[].class, period);
        var returns = returnQuery == null ? List.<Object[]>of() : returnQuery.getResultList();
        if (returns.isEmpty()) {
            return sales;
        }
        var byDay = new TreeMap<LocalDate, SalesReport.DailySales>();
        for (var row : sales) {
            byDay.put(row.day(), row);
        }
        for (var row : returns) {
            LocalDate day = (LocalDate) row[0];
            BigDecimal refund = row[1] == null ? BigDecimal.ZERO : (BigDecimal) row[1];
            var existing = byDay.get(day);
            if (existing == null) {
                byDay.put(day, new SalesReport.DailySales(day, refund.negate(), 0));
            } else {
                byDay.put(day, new SalesReport.DailySales(day, existing.revenue().subtract(refund), existing.invoiceCount()));
            }
        }
        return List.copyOf(byDay.values());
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

    public long countProducts(SalesReport.Period period) {
        return inPeriod("select count(distinct l.productId)\n" + COMPLETED_LINES_IN_PERIOD,
                Long.class, period).getSingleResult();
    }

    public List<SalesReport.ProductRow> topProducts(SalesReport.Period period, int offset, int limit) {
        // Each product keeps its latest eligible invoice snapshot, even if its name changed within the period.
        var returnedByProduct = returnedProducts(period);
        if (returnedByProduct.isEmpty()) {
            return inPeriod("""
                    select new pos.dto.SalesReport$ProductRow(sales.productId, sales.productName,
                        sales.quantity, sales.revenue)
                    from (
                        select l.productId as productId, l.productNameSnapshot as productName,
                            sum(l.quantity) over (partition by l.productId) as quantity,
                            sum(l.lineTotal) over (partition by l.productId) as revenue,
                            cast(row_number() over (
                                partition by l.productId order by i.issuedAt desc, i.id desc, l.id desc
                            ) as Long) as recency
                    """ + COMPLETED_LINES_IN_PERIOD + """
                    ) sales
                    where sales.recency = 1
                    order by sales.quantity desc, sales.revenue desc, sales.productName asc, sales.productId asc
                    """, SalesReport.ProductRow.class, period)
                    .setFirstResult(offset)
                    .setMaxResults(limit)
                    .getResultList();
        }
        var all = inPeriod("""
                select new pos.dto.SalesReport$ProductRow(sales.productId, sales.productName,
                    sales.quantity, sales.revenue)
                from (
                    select l.productId as productId, l.productNameSnapshot as productName,
                        sum(l.quantity) over (partition by l.productId) as quantity,
                        sum(l.lineTotal) over (partition by l.productId) as revenue,
                        cast(row_number() over (
                            partition by l.productId order by i.issuedAt desc, i.id desc, l.id desc
                        ) as Long) as recency
                """ + COMPLETED_LINES_IN_PERIOD + """
                ) sales
                where sales.recency = 1
                """, SalesReport.ProductRow.class, period).getResultList();
        var adjusted = new ArrayList<SalesReport.ProductRow>(all.size());
        for (var row : all) {
            var ret = returnedByProduct.get(row.productId());
            if (ret == null) {
                adjusted.add(row);
            } else {
                BigDecimal netQty = row.quantity().subtract(ret.quantity());
                BigDecimal netRev = row.revenue().subtract(ret.revenue());
                if (netQty.signum() > 0 || netRev.signum() > 0) {
                    adjusted.add(new SalesReport.ProductRow(row.productId(), row.productName(),
                            netQty.max(BigDecimal.ZERO), netRev.max(BigDecimal.ZERO)));
                }
            }
        }
        adjusted.sort(Comparator.comparing(SalesReport.ProductRow::quantity).reversed()
                .thenComparing(SalesReport.ProductRow::revenue, Comparator.reverseOrder())
                .thenComparing(SalesReport.ProductRow::productName)
                .thenComparingLong(SalesReport.ProductRow::productId));
        if (offset >= adjusted.size()) {
            return List.of();
        }
        return List.copyOf(adjusted.subList(offset, Math.min(adjusted.size(), offset + limit)));
    }

    private Map<Long, ReturnedProduct> returnedProducts(SalesReport.Period period) {
        var returnQuery = inPeriodOrNull("""
                select l.productId, sum(ri.quantity), sum(ri.amount)
                from ReturnItemEntity ri, ReturnReceiptEntity r, OrderItemEntity l
                where ri.receiptId = r.id and ri.orderItemId = l.id
                  and r.status = 'COMPLETED'
                  and r.completedAt >= :start and r.completedAt < :end
                group by l.productId
                """, Object[].class, period);
        if (returnQuery == null) {
            return Map.of();
        }
        var rows = returnQuery.getResultList();
        if (rows.isEmpty()) {
            return Map.of();
        }
        var map = new HashMap<Long, ReturnedProduct>();
        for (var row : rows) {
            map.put(((Number) row[0]).longValue(), new ReturnedProduct(
                    row[1] == null ? BigDecimal.ZERO : (BigDecimal) row[1],
                    row[2] == null ? BigDecimal.ZERO : (BigDecimal) row[2]));
        }
        return map;
    }

    private record ReturnedProduct(BigDecimal quantity, BigDecimal revenue) {}

    private <T> TypedQuery<T> inPeriod(String jpql, Class<T> type, SalesReport.Period period) {
        return entityManager.createQuery(jpql, type)
                .setParameter("start", period.startInclusive())
                .setParameter("end", period.endExclusive());
    }

    private <T> TypedQuery<T> inPeriodOrNull(String jpql, Class<T> type, SalesReport.Period period) {
        var query = entityManager.createQuery(jpql, type);
        if (query == null) {
            return null;
        }
        return query
                .setParameter("start", period.startInclusive())
                .setParameter("end", period.endExclusive());
    }

    public record Aggregate(BigDecimal revenue, long invoiceCount) {}
}
