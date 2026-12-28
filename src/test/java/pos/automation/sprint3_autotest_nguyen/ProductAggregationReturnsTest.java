package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC2: Include exchange sales and keep returns or refunds separate. */
class ProductAggregationReturnsTest extends TopProductsSupport {
    @Test
    @DisplayName("TC02: Hóa đơn đổi hàng mới tính toàn bộ giá trị bán, không chỉ tiền thu thêm")
    void countsExchangeInvoiceAsNewSale() {
        long originalProduct = product("Hàng gốc");
        long replacementProduct = product("Hàng đổi");
        long original = sale(originalProduct, "Hàng gốc", "2", "10000", "2000", TIME);
        long receipt = insert("return_receipts", "return_no,invoice_id,status,created_at,completed_at",
                key("PT"), original, "COMPLETED", TIME.plusHours(1), TIME.plusHours(1));
        long item = db.queryForObject("SELECT id FROM order_items WHERE order_id=?",
                Long.class, orderForInvoice(original));
        insert("return_items", "return_receipt_id,order_item_id,quantity,refund_amount,"
                + "resale_eligible,packaging_intact,unexpired", receipt, item, new BigDecimal("2"),
                new BigDecimal("18000"), true, true, true);
        long replacement = sale(replacementProduct, "Hàng đổi", "1", "30000", "0", TIME.plusHours(1));
        db.update("""
                UPDATE payments SET method='EXCHANGE',amount_due=12000,amount_received=12000 WHERE order_id=?
                """, orderForInvoice(replacement));
        exchangeSettlement(receipt, replacement);
        loginAndFilter();
        assertRanking(List.of(row(1, "Hàng gốc", "2", "18000"), row(2, "Hàng đổi", "1", "30000")));
    }

    @Test
    @DisplayName("TC02: Phiếu trả và hoàn tiền lưu riêng không làm giảm số liệu bán gốc")
    void doesNotSubtractSeparateReturnsAndRefunds() {
        long product = product("Đã trả một phần");
        long invoice = sale(product, "Đã trả một phần", "5", "10000", "5000", TIME);
        long item = db.queryForObject("""
                SELECT l.id FROM order_items l JOIN invoices i ON i.order_id=l.order_id WHERE i.id=?
                """, Long.class, invoice);
        long receipt = insert("return_receipts", "return_no,invoice_id,status,created_at,completed_at",
                key("PT"), invoice, "COMPLETED", TIME.plusHours(1), TIME.plusHours(1));
        insert("return_items", "return_receipt_id,order_item_id,quantity,refund_amount,"
                + "resale_eligible,packaging_intact,unexpired", receipt, item, new BigDecimal("2"),
                new BigDecimal("18000"), true, true, true);
        insert("refund_payments", "return_receipt_id,shift_id,method,status,refund_amount,idempotency_key,"
                + "confirmed_by,created_at,completed_at", receipt, shift, "CASH", "SUCCESS",
                new BigDecimal("18000"), key("refund"), cashier, TIME.plusHours(1), TIME.plusHours(1));
        loginAndFilter();
        assertRanking(List.of(row(1, "Đã trả một phần", "5", "45000")));
    }
}
