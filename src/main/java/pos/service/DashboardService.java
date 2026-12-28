package pos.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import pos.config.PosTime;
import pos.dto.SalesReport;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class DashboardService {
    private final SalesReportService reports;
    private final EntityManager entityManager;
    private final Clock clock;

    public DashboardService(SalesReportService reports, EntityManager entityManager, Clock clock) {
        this.reports = reports;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    public Overview overview() {
        LocalDate today = LocalDate.now(clock.withZone(PosTime.BUSINESS_ZONE));
        LocalDate from = today.minusDays(6);
        var openShifts = entityManager.createQuery(
                "select count(s) from ShiftEntity s where s.status = 'OPEN'", Long.class).getSingleResult();
        var lowStock = entityManager.createQuery("""
                select new pos.service.DashboardService$StockItem(p.name, p.stockQuantity, u.code)
                from ProductEntity p, UnitEntity u
                where p.unitId = u.id and p.status = 'ACTIVE' and p.stockQuantity < 10
                order by p.stockQuantity, p.name, p.id
                """, StockItem.class).setMaxResults(5).getResultList();

        return new Overview(from, today, reports.totals(today, today), reports.summary(from, today), openShifts,
                reports.reconcile(from, today, 0).invoices().stream().limit(5).toList(),
                reports.products(from, today, 0).rows().stream().limit(3).toList(), lowStock);
    }

    public record StockItem(String name, BigDecimal quantity, String unit) {}
    public record Overview(LocalDate from, LocalDate today, SalesReport.Totals todayTotals, SalesReport.Summary week,
                           long openShifts, List<SalesReport.InvoiceRow> recentInvoices,
                           List<SalesReport.ProductRow> topProducts, List<StockItem> lowStock) {}
}
