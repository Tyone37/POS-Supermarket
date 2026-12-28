package pos.entity;

import java.math.BigDecimal;
import java.sql.Timestamp;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pos.dto.Returns.Status;

/** Accounting reference for returns. The original invoice is never rewritten. */
@Entity
@Table(name = "return_receipts")
public class ReturnReceiptEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "return_no", nullable = false, length = 30)
    private String returnNo;

    @Column(name = "invoice_id", nullable = false)
    private Long invoiceId;

    @Column(name = "status", nullable = false, length = 12)
    private String status;

    @Column(name = "created_at", nullable = false, columnDefinition = "datetime(3)")
    private Timestamp createdAt;

    @Column(name = "completed_at", columnDefinition = "datetime(3)")
    private Timestamp completedAt;

    // Older receipt stubs have no workflow metadata.
    @Column(name = "request_key", length = 64)
    private String requestKey;
    @Column(name = "request_fingerprint", length = 64, columnDefinition = "char(64)")
    private String requestFingerprint;
    @Column(name = "cashier_id")
    private Long cashierId;
    @Column(name = "shift_id")
    private Long shiftId;
    @Column(name = "reason", length = 255)
    private String reason;
    @Column(name = "draft_version", nullable = false)
    private int version;
    @Column(name = "approved_version")
    private Integer approvedVersion;
    @Column(name = "approved_by")
    private Long approvedBy;
    @Column(name = "approved_at", columnDefinition = "datetime(3)")
    private Timestamp approvedAt;
    @Column(name = "rejected_by")
    private Long rejectedBy;
    @Column(name = "rejected_at", columnDefinition = "datetime(3)")
    private Timestamp rejectedAt;
    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;
    @Column(name = "return_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal returnAmount;
    @Column(name = "bank_funding_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal bankFunding;
    @Column(name = "replacement_total", nullable = false, precision = 18, scale = 2)
    private BigDecimal replacementTotal;

    protected ReturnReceiptEntity() { }

    public ReturnReceiptEntity(String number, long invoiceId, long cashierId, long shiftId, String requestKey,
                               String requestFingerprint, Timestamp now) {
        this.returnNo = number;
        this.invoiceId = invoiceId;
        this.cashierId = cashierId;
        this.shiftId = shiftId;
        this.requestKey = requestKey;
        this.requestFingerprint = requestFingerprint;
        this.createdAt = now;
    }

    public void revise(String reason, BigDecimal amount, BigDecimal bankFunding, BigDecimal replacementTotal) {
        status = Status.DRAFT.name();
        version++;
        approvedVersion = null;
        approvedBy = null;
        approvedAt = null;
        this.reason = reason;
        this.returnAmount = amount;
        this.bankFunding = bankFunding;
        this.replacementTotal = replacementTotal;
    }

    public void approve(long manager, Timestamp now, boolean bankPending) {
        status = (bankPending ? Status.BANK_PENDING : Status.APPROVED).name();
        approvedVersion = version;
        approvedBy = manager;
        approvedAt = now;
    }

    public void bankPaid() { status = Status.BANK_PAID.name(); }
    public void cancel() { status = Status.CANCELLED.name(); }

    public void reject(long manager, Timestamp now, String reason) {
        status = Status.REJECTED.name();
        rejectedBy = manager;
        rejectedAt = now;
        rejectionReason = reason;
    }

    public void complete(Timestamp now) {
        status = Status.COMPLETED.name();
        completedAt = now;
    }

    public Long getId() { return id; }
    public long invoiceId() { return invoiceId; }
    public Long cashierId() { return cashierId; }
    public Long shiftId() { return shiftId; }
    public String number() { return returnNo; }
    public String requestFingerprint() { return requestFingerprint; }
    public String reason() { return reason; }
    public Status status() { return Status.valueOf(status); }
    public int version() { return version; }
    public Integer approvedVersion() { return approvedVersion; }
    public Long approvedBy() { return approvedBy; }
    public Long rejectedBy() { return rejectedBy; }
    public Timestamp rejectedAt() { return rejectedAt; }
    public String rejectionReason() { return rejectionReason; }
    public BigDecimal returnAmount() { return returnAmount; }
    public BigDecimal bankFunding() { return bankFunding; }
    public BigDecimal replacementTotal() { return replacementTotal; }
    public Timestamp completedAt() { return completedAt; }
}
