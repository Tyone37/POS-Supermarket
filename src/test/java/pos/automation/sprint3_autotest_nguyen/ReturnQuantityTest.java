package pos.automation.sprint3_autotest_nguyen;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC2: return quantities and saleability checks. */
class ReturnQuantityTest extends ReturnsSupport {
    @Test
    @DisplayName("AC2: Trả một phần lưu đúng số lượng và còn lại")
    void partialReturn() {
        long invoice = source("3", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        assertEquals(0, db.queryForObject("SELECT quantity FROM return_items WHERE return_receipt_id=?",
                java.math.BigDecimal.class, receipt).compareTo(new java.math.BigDecimal("1")));
        lookup(invoice);
        assertEquals(0, new java.math.BigDecimal(element("input[name='lines[0].quantity']")
                .getDomAttribute("max")).compareTo(new java.math.BigDecimal("3")));
    }

    @Test
    @DisplayName("AC2: Số lượng vượt số đã mua bị chặn ở form")
    void rejectsQuantityAbovePurchased() {
        long invoice = source("2", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        lookup(invoice);
        var quantity = element("input[name='lines[0].quantity']");
        quantity.sendKeys("3");
        assertEquals("false", ((org.openqa.selenium.JavascriptExecutor) browser)
                .executeScript("return String(arguments[0].checkValidity())", quantity));
        assertEquals(0L, db.queryForObject("SELECT COUNT(*) FROM return_receipts WHERE invoice_id=?",
                Long.class, invoice));
    }

    @Test
    @DisplayName("AC2: Không chọn số lượng thì không thể gửi phiếu")
    void rejectsNoSelectedLine() {
        long invoice = source("2", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        lookup(invoice);
        element("#returnReason").sendKeys("Kiểm thử không chọn hàng");
        activateAndWaitForNavigation("form:has(#returnReason) button[type='submit']");
        assertTrue(element("main").getText().contains("Chọn ít nhất một mặt hàng"));
        assertEquals(0L, db.queryForObject("SELECT COUNT(*) FROM return_receipts WHERE invoice_id=?",
                Long.class, invoice));
    }

    @ParameterizedTest(name = "AC2: Thiếu điều kiện {0} thì phiếu bị từ chối")
    @ValueSource(strings = {"resale", "sealed", "unexpired"})
    void rejectsMissingInspectionFlag(String missingFlag) {
        long invoice = source("2", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        lookup(invoice);
        element("input[name='lines[0].quantity']").sendKeys("1");
        element("#returnReason").sendKeys("Bao bì không nguyên vẹn");
        for (String flag : java.util.List.of("resale", "sealed", "unexpired")) {
            if (!flag.equals(missingFlag)) element("input[name='lines[0]." + flag + "']").click();
        }
        activateAndWaitForNavigation("form:has(#returnReason) button[type='submit']");
        assertTrue(element("main").getText().contains("đủ điều kiện bán lại"));
        assertEquals(0L, db.queryForObject("SELECT COUNT(*) FROM return_receipts WHERE invoice_id=?",
                Long.class, invoice));
    }

    @Test
    @DisplayName("AC2: Trả nhiều lần chỉ cho chọn số lượng còn lại")
    void completedReturnReducesRemainingQuantity() {
        long invoice = source("3", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        long first = draft(invoice, "1", null, null);
        approve(invoice, first);
        complete(invoice, first, null);
        lookup(invoice);
        assertEquals(0, new java.math.BigDecimal(element("input[name='lines[0].quantity']")
                .getDomAttribute("max")).compareTo(new java.math.BigDecimal("2")));
        long second = draft(invoice, "2", null, null);
        approve(invoice, second);
        complete(invoice, second, null);
        lookup(invoice);
        assertTrue(element("input[name='lines[0].quantity']").isEnabled() == false);
        assertEquals(2L, db.queryForObject("SELECT COUNT(*) FROM return_receipts "
                + "WHERE invoice_id=? AND status='COMPLETED'", Long.class, invoice));
    }

    @Test
    @DisplayName("AC2: Sau trả một phần, số lượng vượt phần còn lại bị chặn")
    void rejectsQuantityAboveRemainingAfterFirstReturn() {
        long invoice = source("3", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        approve(invoice, receipt);
        complete(invoice, receipt, null);
        lookup(invoice);
        var quantity = element("input[name='lines[0].quantity']");
        assertEquals(0, new java.math.BigDecimal(quantity.getDomAttribute("max"))
                .compareTo(new java.math.BigDecimal("2")));
        quantity.sendKeys("3");
        assertEquals("false", ((org.openqa.selenium.JavascriptExecutor) browser)
                .executeScript("return String(arguments[0].checkValidity())", quantity));
        assertEquals(1L, db.queryForObject("SELECT COUNT(*) FROM return_receipts WHERE invoice_id=?",
                Long.class, invoice));
    }
}
