package pos.entity;

import java.math.BigDecimal;
import java.sql.Timestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "refund_payments")
public class RefundPaymentEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "return_receipt_id", nullable = false)
    private Long returnReceiptId;

    @Column(name = "shift_id", nullable = false)
    private Long shiftId;

    @Column(name = "method", nullable = false, length = 16)
    private String method;

    @Column(name = "status", nullable = false, length = 10)
    private String status;

    @Column(name = "refund_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal refundAmount;

    @Column(name = "idempotency_key", nullable = false, length = 64)
    private String idempotencyKey;

    @Column(name = "confirmed_by")
    private Long confirmedBy;

    @Column(name = "created_at", nullable = false, columnDefinition = "datetime(3)")
    private Timestamp createdAt;

    @Column(name = "completed_at", columnDefinition = "datetime(3)")
    private Timestamp completedAt;

    @Column(name = "bank_reference", length = 100)
    private String bankReference;
    @Column(name = "bank_reference_required", nullable = false)
    private boolean bankReferenceRequired;
    @Column(name = "authorized_by")
    private Long authorizedBy;
    @Column(name = "released_by")
    private Long releasedBy;

    protected RefundPaymentEntity() { }

    public RefundPaymentEntity(long receiptId, long shiftId, String method, BigDecimal amount,
                               String key, Timestamp now) {
        this.returnReceiptId = receiptId;
        this.shiftId = shiftId;
        this.method = method;
        this.bankReferenceRequired = "BANK_TRANSFER".equals(method);
        this.refundAmount = amount;
        this.idempotencyKey = key;
        this.createdAt = now;
        this.status = "PENDING";
    }

    public void confirm(long actor, String reference, Timestamp now) {
        status = "SUCCESS";
        confirmedBy = actor;
        bankReference = reference;
        completedAt = now;
    }

    public void authorize(long manager) {
        authorizedBy = manager;
    }

    public void fail(long actor, Timestamp now) {
        status = "FAILED";
        releasedBy = actor;
        completedAt = now;
    }

    public String bankReference() { return bankReference; }
}
