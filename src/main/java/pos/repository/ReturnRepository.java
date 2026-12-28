package pos.repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Repository;
import pos.dto.Returns;
import pos.dto.Returns.OriginalLine;
import pos.dto.Returns.Replacement;
import pos.dto.Returns.ReturnLine;
import pos.dto.Returns.Source;
import pos.dto.Returns.Used;
import pos.entity.AccountEntity;
import pos.entity.ExchangeSettlementEntity;
import pos.entity.InventoryMovementEntity;
import pos.entity.InvoiceEntity;
import pos.entity.ProductEntity;
import pos.entity.RefundPaymentEntity;
import pos.entity.ReturnItemEntity;
import pos.entity.ReturnReceiptEntity;
import pos.entity.ReturnReplacementEntity;

@Repository
public class ReturnRepository {
    private static final String SOURCE_QUERY = """
            select i.id, i.invoiceNo, i.orderId, i.issuedAt, i.totalAmount, p.method, x.creditBank
            from InvoiceEntity i
            join OrderEntity o on o.id = i.orderId
            join PaymentEntity p on p.id = i.paymentId and p.orderId = o.id
            left join ExchangeSettlementEntity x on x.invoiceId = i.id
            where i.status = 'ISSUED' and o.status = 'PAID' and p.status = 'SUCCESS'
              and (p.method in ('CASH', 'BANK_TRANSFER') or (p.method = 'EXCHANGE' and x.receiptId is not null))
              and
            """;

    private final EntityManager em;

    public ReturnRepository(EntityManager em) {
        this.em = em;
    }

    public Optional<Source> sourceByNumber(String number) {
        return em.createQuery(SOURCE_QUERY + " i.invoiceNo = :number", Object[].class)
                .setParameter("number", number).getResultList().stream().findFirst().map(this::source);
    }

    public Optional<Source> lockSource(long invoiceId) {
        // Take the same invoice-row lock before inspecting receipts, quantities or settlement rows.
        if (em.find(InvoiceEntity.class, invoiceId, LockModeType.PESSIMISTIC_WRITE) == null) {
            return Optional.empty();
        }
        return em.createQuery(SOURCE_QUERY + " i.id = :id", Object[].class)
                .setParameter("id", invoiceId).getResultList().stream().findFirst().map(this::source);
    }

    private Source source(Object[] row) {
        BigDecimal total = (BigDecimal) row[4];
        BigDecimal bank = switch ((String) row[5]) {
            case "BANK_TRANSFER" -> total;
            case "EXCHANGE" -> (BigDecimal) row[6];
            default -> BigDecimal.ZERO;
        };
        return new Source((Long) row[0], (String) row[1], (Long) row[2], (Timestamp) row[3], total, bank);
    }

    public List<OriginalLine> originalLines(long orderId) {
        return em.createQuery("""
                select new pos.dto.Returns$OriginalLine(i.id, i.productId, i.productCodeSnapshot, i.productNameSnapshot,
                    i.unitCodeSnapshot, coalesce(u.quantityScale, 3), i.quantity, i.lineTotal)
                from OrderItemEntity i left join UnitEntity u on u.code = i.unitCodeSnapshot
                where i.orderId = :order order by i.id
                """, OriginalLine.class).setParameter("order", orderId).getResultList();
    }

    public Map<Long, Used> completedLines(long invoiceId) {
        return em.createQuery("""
                select i.orderItemId, sum(i.quantity), sum(i.amount)
                from ReturnItemEntity i join ReturnReceiptEntity r on r.id = i.receiptId
                where r.invoiceId = :invoice and r.status = 'COMPLETED' group by i.orderItemId
                """, Object[].class).setParameter("invoice", invoiceId).getResultList().stream().collect(Collectors.toMap(
                v -> (Long) v[0], v -> new Used((BigDecimal) v[1], (BigDecimal) v[2])));
    }

    public boolean unresolvedLegacyReturn(long invoiceId) {
        return !em.createQuery("""
                select r.id from ReturnReceiptEntity r where r.invoiceId = :invoice
                    and r.status = 'COMPLETED' and r.requestKey is null
                """, Long.class).setParameter("invoice", invoiceId).setMaxResults(1).getResultList().isEmpty();
    }

    public boolean bankInProgress(long invoiceId) {
        return !em.createQuery("""
                select r.id from ReturnReceiptEntity r where r.invoiceId = :invoice
                    and r.status in ('BANK_PENDING', 'BANK_PAID')
                """, Long.class).setParameter("invoice", invoiceId).setMaxResults(1).getResultList().isEmpty();
    }

    public Optional<ReturnReceiptEntity> existing(long invoice, long cashier, String key) {
        return em.createQuery("""
                from ReturnReceiptEntity r where r.invoiceId = :invoice and r.cashierId = :cashier and r.requestKey = :key
                """, ReturnReceiptEntity.class).setParameter("invoice", invoice).setParameter("cashier", cashier)
                .setParameter("key", key).getResultList().stream().findFirst();
    }

    public Optional<ReturnReceiptEntity> receipt(long invoice, long id) {
        return Optional.ofNullable(em.find(ReturnReceiptEntity.class, id))
                .filter(r -> r.invoiceId() == invoice && r.cashierId() != null);
    }

    public void save(ReturnReceiptEntity receipt) {
        em.persist(receipt);
    }

    public List<ReturnReceiptEntity> cashierReceipts(long cashier) {
        return em.createQuery("""
                from ReturnReceiptEntity r where r.cashierId = :cashier order by r.id desc
                """, ReturnReceiptEntity.class).setParameter("cashier", cashier).setMaxResults(50).getResultList();
    }

    public List<ReturnReceiptEntity> managerQueue() {
        return em.createQuery("""
                from ReturnReceiptEntity r where r.cashierId is not null
                    and r.status in ('DRAFT', 'BANK_PENDING', 'BANK_PAID', 'REJECTED')
                order by case when r.status = 'REJECTED' then 2 when r.status = 'DRAFT' then 1 else 0 end, r.id desc
                """, ReturnReceiptEntity.class).setMaxResults(50).getResultList();
    }

    public void replaceLines(long receiptId, List<ReturnLine> returned, List<Replacement> replacements) {
        em.createQuery("delete from ReturnItemEntity where receiptId = :id").setParameter("id", receiptId).executeUpdate();
        em.createQuery("delete from ReturnReplacementEntity where receiptId = :id").setParameter("id", receiptId).executeUpdate();
        returned.forEach(line -> em.persist(new ReturnItemEntity(receiptId, line)));
        replacements.forEach(line -> em.persist(new ReturnReplacementEntity(receiptId, line)));
    }

    public List<ReturnItemEntity> items(long receipt) {
        return em.createQuery("from ReturnItemEntity i where i.receiptId = :id order by i.orderItemId", ReturnItemEntity.class)
                .setParameter("id", receipt).getResultList();
    }

    public List<Replacement> replacements(long receipt) {
        return em.createQuery("""
                from ReturnReplacementEntity r where r.receiptId = :id order by r.productId
                """, ReturnReplacementEntity.class).setParameter("id", receipt).getResultList().stream()
                .map(ReturnReplacementEntity::snapshot).toList();
    }

    public String invoiceNumber(long id) {
        return em.find(InvoiceEntity.class, id).getInvoiceNo();
    }

    public String name(long accountId) {
        return em.find(AccountEntity.class, accountId).getFullName();
    }

    public Optional<RefundPaymentEntity> bankRefund(long receiptId) {
        return refund(receiptId, "BANK_TRANSFER");
    }

    public Optional<RefundPaymentEntity> cashReservation(long receiptId) {
        return refund(receiptId, "CASH");
    }

    private Optional<RefundPaymentEntity> refund(long receiptId, String method) {
        return em.createQuery("""
                from RefundPaymentEntity p where p.returnReceiptId = :id
                    and p.method = :method and p.status in ('PENDING', 'SUCCESS')
                """, RefundPaymentEntity.class).setParameter("id", receiptId).setParameter("method", method)
                .getResultList().stream().findFirst();
    }

    public boolean bankReferenceUsed(String reference) {
        return !em.createQuery("select p.id from RefundPaymentEntity p where p.bankReference = :ref", Long.class)
                .setParameter("ref", reference).setMaxResults(1).getResultList().isEmpty();
    }

    public RefundPaymentEntity openRefund(ReturnReceiptEntity receipt, String method, BigDecimal amount, Timestamp now) {
        String key = "RETURN-" + receipt.getId() + "-" + receipt.version() + "-" + method;
        var refund = new RefundPaymentEntity(receipt.getId(), receipt.shiftId(), method, amount, key, now);
        refund.authorize(receipt.approvedBy());
        em.persist(refund);
        return refund;
    }

    public Optional<ExchangeSettlementEntity> exchange(long receiptId) {
        return Optional.ofNullable(em.find(ExchangeSettlementEntity.class, receiptId));
    }

    public void recordExchange(long receiptId, long invoiceId, Returns.Settlement settlement) {
        em.persist(new ExchangeSettlementEntity(receiptId, invoiceId, settlement));
    }

    public void adjustReservation(long productId, BigDecimal delta, Timestamp now) {
        var p = em.find(ProductEntity.class, productId);
        p.setReservedQuantity(p.getReservedQuantity().add(delta));
        p.setUpdatedAt(now);
    }

    public void restock(ReturnItemEntity item, OriginalLine line, Timestamp now) {
        var product = em.find(ProductEntity.class, line.productId());
        product.setStockQuantity(product.getStockQuantity().add(item.quantity()));
        product.setUpdatedAt(now);
        var movement = new InventoryMovementEntity();
        movement.setEventKey("RETURN-" + item.id());
        movement.setProductId(line.productId());
        movement.setProductCodeSnapshot(line.code());
        movement.setOrderItemId(line.id());
        movement.setReturnItemId(item.id());
        movement.setMovementType("RETURN");
        movement.setQuantityDelta(item.quantity());
        movement.setReason("Nhập lại hàng đủ điều kiện từ phiếu trả");
        movement.setCreatedAt(now);
        em.persist(movement);
    }
}
