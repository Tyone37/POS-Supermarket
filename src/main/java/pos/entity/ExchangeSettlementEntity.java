package pos.entity;

import java.math.BigDecimal;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pos.dto.Returns.Settlement;

@Entity
@Table(name = "exchange_settlements")
public class ExchangeSettlementEntity {
    @Id
    @Column(name = "return_receipt_id")
    private Long receiptId;
    @Column(name = "replacement_invoice_id", nullable = false)
    private long invoiceId;
    @Column(name = "credit_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal credit;
    @Column(name = "credit_bank_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal creditBank;
    @Column(name = "cash_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal cash;

    protected ExchangeSettlementEntity() { }

    public ExchangeSettlementEntity(long receiptId, long invoiceId, Settlement settlement) {
        this.receiptId = receiptId;
        this.invoiceId = invoiceId;
        this.credit = settlement.credit();
        this.creditBank = settlement.creditBank();
        this.cash = settlement.cashDue();
    }

    public long invoiceId() { return invoiceId; }
    public BigDecimal credit() { return credit; }
}
