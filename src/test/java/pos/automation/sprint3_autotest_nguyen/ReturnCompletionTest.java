package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC5: completion links the original invoice and moves stock exactly once. */
class ReturnCompletionTest extends ReturnsSupport {
    @Test
    @DisplayName("AC5: Trả hàng hoàn tất liên kết hóa đơn gốc và nhập kho một lần")
    void cashReturnRestocksExactlyOnce() {
        long invoice = source("2", "10000", "0", Duration.ofHours(1));
        long product = sourceProduct(invoice);
        var before = stock(product);
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        approve(invoice, receipt);
        complete(invoice, receipt, null);
        assertEquals(0, before.add(BigDecimal.ONE).compareTo(stock(product)));
        assertEquals(1L, db.queryForObject("SELECT COUNT(*) FROM inventory_movements "
                + "WHERE return_item_id IN (SELECT id FROM return_items WHERE return_receipt_id=?)",
                Long.class, receipt));
        assertEquals(invoice, db.queryForObject("SELECT invoice_id FROM return_receipts WHERE id=?",
                Long.class, receipt));
        assertEquals("ISSUED", db.queryForObject("SELECT status FROM invoices WHERE id=?", String.class, invoice));
        detail(invoice, receipt, false);
        assertTrue(browser.findElements(By.cssSelector("form[action$='/complete']")).isEmpty());
        assertEquals(0, before.add(BigDecimal.ONE).compareTo(stock(product)));
    }

    @Test
    @DisplayName("AC5: Đổi hàng tạo hóa đơn mới và cập nhật kho hai mặt hàng đúng một lần")
    void exchangeCreatesLinkedNewInvoice() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        long original = sourceProduct(invoice);
        long replacement = product("Hàng đổi " + prefix);
        db.update("UPDATE products SET sale_price=? WHERE id=?", new BigDecimal("15000"), replacement);
        String code = db.queryForObject("SELECT code FROM products WHERE id=?", String.class, replacement);
        var oldStock = stock(original);
        var newStock = stock(replacement);
        login(testCashier);
        long receipt = draft(invoice, "1", code, "1");
        approve(invoice, receipt);
        complete(invoice, receipt, "5000");
        long newInvoice = db.queryForObject("SELECT replacement_invoice_id FROM exchange_settlements "
                + "WHERE return_receipt_id=?", Long.class, receipt);
        assertEquals("ISSUED", db.queryForObject("SELECT status FROM invoices WHERE id=?", String.class, newInvoice));
        assertEquals(0, oldStock.add(BigDecimal.ONE).compareTo(stock(original)));
        assertEquals(0, newStock.subtract(BigDecimal.ONE).compareTo(stock(replacement)));
        assertTrue(element("main").getText().contains("Xem hóa đơn mới"));
    }

    @Test
    @DisplayName("AC5/AC6: Hóa đơn thuộc ca gốc đã đóng vẫn trả được tại ca mới và ca gốc giữ nguyên")
    void closedOriginalShiftRemainsUntouched() {
        var current = db.queryForMap("SELECT employee_id,register_id FROM shifts WHERE id=?", activeShift);
        long oldShift = insert("shifts", "shift_no,employee_id,register_id,status,open_request_key,"
                + "opened_at,closed_at,opening_cash,closing_revenue,closing_cash_sales,"
                + "closing_cash_refunds,closing_expected_cash,closing_actual_cash,closing_difference",
                key("OLD"), current.get("employee_id"), current.get("register_id"), "CLOSED",
                key("oldShift"), utcNow().minusHours(4), utcNow().minusHours(2),
                new BigDecimal("1000000"), new BigDecimal("10000"), new BigDecimal("10000"),
                BigDecimal.ZERO, new BigDecimal("1010000"), new BigDecimal("1010000"), BigDecimal.ZERO);
        long product = product("Hàng từ ca cũ " + prefix);
        long currentShift = shift;
        shift = oldShift;
        long invoice;
        try {
            invoice = sale(product, "Hàng từ ca cũ " + prefix, "1", "10000", "0",
                    utcNow().minusHours(3));
        } finally {
            shift = currentShift;
        }
        sourceInvoices.add(invoice);
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        approve(invoice, receipt);
        complete(invoice, receipt, null);
        assertEquals(activeShift, db.queryForObject("SELECT shift_id FROM return_receipts WHERE id=?",
                Long.class, receipt));
        assertEquals("CLOSED", db.queryForObject("SELECT status FROM shifts WHERE id=?", String.class, oldShift));
        assertEquals("ISSUED", db.queryForObject("SELECT status FROM invoices WHERE id=?", String.class, invoice));
    }

    @Test
    @DisplayName("AC5: Gửi lại cùng mã yêu cầu sau hoàn tất không tạo phiếu hay nhập kho lần hai")
    void repeatedDraftRequestReturnsOriginalCompletedReceipt() {
        long invoice = source("2", "10000", "0", Duration.ofHours(1));
        long product = sourceProduct(invoice);
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        String requestKey = lastDraftRequestKey;
        approve(invoice, receipt);
        complete(invoice, receipt, null);
        var completedStock = stock(product);
        lookup(invoice);
        element("input[name='lines[0].quantity']").sendKeys("1");
        for (String field : java.util.List.of("resale", "sealed", "unexpired")) {
            var check = element("input[name='lines[0]." + field + "']");
            if (!check.isSelected()) check.click();
        }
        element("#returnReason").sendKeys("Kiểm thử trả đổi Selenium");
        ((org.openqa.selenium.JavascriptExecutor) browser).executeScript(
                "document.querySelector(\"input[name='requestKey']\").value=arguments[0]", requestKey);
        activateAndWaitForNavigation("form:has(#returnReason) button[type='submit']");
        assertTrue(browser.getCurrentUrl().endsWith("/" + receipt));
        assertEquals("COMPLETED", status(receipt));
        assertEquals(1L, db.queryForObject("SELECT COUNT(*) FROM return_receipts WHERE invoice_id=?",
                Long.class, invoice));
        assertEquals(0, completedStock.compareTo(stock(product)));
    }

    @Test
    @DisplayName("AC3/AC6: Thu thiếu tiền chênh lệch thì chưa hoàn tất đổi hàng")
    void underpaidExchangeRemainsApproved() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        long original = sourceProduct(invoice);
        long replacement = product("Hàng đổi cao giá " + prefix);
        db.update("UPDATE products SET sale_price=15000 WHERE id=?", replacement);
        String code = db.queryForObject("SELECT code FROM products WHERE id=?", String.class, replacement);
        var oldStock = stock(original);
        var newStock = stock(replacement);
        login(testCashier);
        long receipt = draft(invoice, "1", code, "1");
        approve(invoice, receipt);
        login(testCashier);
        detail(invoice, receipt, false);
        element("input[name='cashReceived']").sendKeys("4000");
        submitReturnForm("form[action$='/complete']", "4000", null);
        assertEquals("APPROVED", status(receipt));
        assertEquals(0, oldStock.compareTo(stock(original)));
        assertEquals(0, newStock.compareTo(stock(replacement)));
        complete(invoice, receipt, "5000");
        assertEquals("COMPLETED", status(receipt));
    }
}
