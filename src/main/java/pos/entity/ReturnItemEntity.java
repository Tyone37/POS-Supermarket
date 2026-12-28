package pos.entity;

import java.math.BigDecimal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pos.dto.Returns.ReturnLine;

@Entity
@Table(name = "return_items")
public class ReturnItemEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "return_receipt_id", nullable = false)
    private long receiptId;
    @Column(name = "order_item_id", nullable = false)
    private long orderItemId;
    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;
    @Column(name = "refund_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;
    @Column(name = "resale_eligible", nullable = false)
    private boolean resaleEligible = true;
    @Column(name = "packaging_intact", nullable = false)
    private boolean packagingIntact = true;
    @Column(name = "unexpired", nullable = false)
    private boolean unexpired = true;

    protected ReturnItemEntity() { }

    public ReturnItemEntity(long receiptId, ReturnLine line) {
        this.receiptId = receiptId;
        this.orderItemId = line.original().id();
        this.quantity = line.quantity();
        this.amount = line.amount();
    }

    public Long id() { return id; }
    public long orderItemId() { return orderItemId; }
    public BigDecimal quantity() { return quantity; }
    public BigDecimal amount() { return amount; }
}
