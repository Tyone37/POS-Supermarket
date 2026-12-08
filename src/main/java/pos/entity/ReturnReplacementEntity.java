package pos.entity;

import java.math.BigDecimal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pos.dto.Returns.Replacement;

@Entity
@Table(name = "return_replacements")
public class ReturnReplacementEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "return_receipt_id", nullable = false)
    private long receiptId;
    @Column(name = "product_id", nullable = false)
    private long productId;
    @Column(name = "product_code_snapshot", nullable = false, length = 20)
    private String code;
    @Column(name = "product_name_snapshot", nullable = false, length = 200)
    private String name;
    @Column(name = "barcode_snapshot", nullable = false, length = 50)
    private String barcode;
    @Column(name = "unit_code_snapshot", nullable = false, length = 12)
    private String unit;
    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;
    @Column(name = "unit_price", nullable = false, precision = 18, scale = 2)
    private BigDecimal price;
    @Column(name = "line_total", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    protected ReturnReplacementEntity() { }

    public ReturnReplacementEntity(long receiptId, Replacement line) {
        this.receiptId = receiptId;
        this.productId = line.productId();
        this.code = line.code();
        this.name = line.name();
        this.barcode = line.barcode();
        this.unit = line.unit();
        this.quantity = line.quantity();
        this.price = line.price();
        this.amount = line.amount();
    }

    public Replacement snapshot() { return new Replacement(productId, code, name, barcode, unit, quantity, price, amount); }
}
