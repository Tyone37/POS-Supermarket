package pos.repository;

import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pos.dto.ManagerOrders;
import pos.entity.OrderEntity;

@Repository
@Transactional(readOnly = true)
public class ManagerOrderRepository {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String ORDER_WITH_CASHIER = """
            select o, a.fullName, s.shiftNo
            from OrderEntity o, ShiftEntity s, EmployeeEntity e, AccountEntity a
            where o.shiftId = s.id and s.employeeId = e.id and e.accountId = a.id
            """;

    private final EntityManager entityManager;
    private final PosRepository pos;

    public ManagerOrderRepository(EntityManager entityManager, PosRepository pos) {
        this.entityManager = entityManager;
        this.pos = pos;
    }

    public List<ManagerOrders.Row> search(ManagerOrders.Filter filter, int offset, int limit) {
        var jpql = new StringBuilder(ORDER_WITH_CASHIER);
        var parameters = new LinkedHashMap<String, Object>();
        if (!filter.getCode().isEmpty()) {
            jpql.append(" and lower(o.orderNo) like :code escape '!'");
            String code = filter.getCode().toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");
            parameters.put("code", "%" + code + "%");
        }
        if (filter.getCashierId() != null) {
            jpql.append(" and e.id = :cashier");
            parameters.put("cashier", filter.getCashierId());
        }
        if (!filter.getStatus().isEmpty()) {
            jpql.append(" and o.status = :status");
            parameters.put("status", filter.getStatus());
        }
        if (filter.getFromDate() != null) {
            jpql.append(" and o.createdAt >= :from");
            parameters.put("from", Timestamp.from(filter.getFromDate().atStartOfDay(BUSINESS_ZONE).toInstant()));
        }
        if (filter.getToDate() != null) {
            jpql.append(" and o.createdAt < :to");
            parameters.put("to", Timestamp.from(filter.getToDate().plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant()));
        }
        jpql.append(" order by o.createdAt desc, o.id desc");
        var query = entityManager.createQuery(jpql.toString(), Object[].class);
        parameters.forEach(query::setParameter);
        return query.setFirstResult(offset).setMaxResults(limit).getResultList()
                .stream().map(this::row).toList();
    }

    public Optional<ManagerOrders.Detail> detail(long id) {
        return entityManager.createQuery(ORDER_WITH_CASHIER + " and o.id = :id", Object[].class)
                .setParameter("id", id).getResultList().stream().findFirst().map(values -> {
                    var order = (OrderEntity) values[0];
                    return new ManagerOrders.Detail(row(values), order.getSubtotalAmount(), order.getDiscountAmount(),
                            order.getPaidAt(), order.getCancelledAt(), order.getCancellationReason(), pos.invoiceItems(id));
                });
    }

    private ManagerOrders.Row row(Object[] values) {
        var order = (OrderEntity) values[0];
        return new ManagerOrders.Row(order.getId(), order.getOrderNo(), order.getCreatedAt(), order.getStatus(),
                order.getTotalAmount(), (String) values[1], (String) values[2]);
    }
}
