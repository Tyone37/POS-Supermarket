package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC6: the 168-hour policy and an open shift gate return processing. */
class ReturnEligibilityTest extends ReturnsSupport {
    @Test
    @DisplayName("AC6: Hóa đơn sát dưới 168 giờ còn được tra cứu")
    void acceptsJustInsideWindow() {
        long invoice = source("1", "10000", "0", Duration.ofHours(167).plusMinutes(59).plusSeconds(30));
        login(testCashier);
        lookup(invoice);
        assertTrue(element("main").getText().contains("Hàng gốc " + prefix));
    }

    @Test
    @DisplayName("AC6: Hóa đơn quá 168 giờ bị từ chối")
    void rejectsExpiredInvoice() {
        long invoice = source("1", "10000", "0", Duration.ofHours(168).plusSeconds(30));
        login(testCashier);
        browser.get("http://localhost:" + port + "/returns");
        element("#invoiceNo").sendKeys(invoiceNumber(invoice));
        activateAndWaitForNavigation("form:has(#invoiceNo) button[type='submit']");
        assertTrue(element("main").getText().contains("168 giờ"));
    }

    @Test
    @DisplayName("AC6: Hóa đơn có thời điểm phát hành trong tương lai bị từ chối")
    void rejectsFutureInvoice() {
        long invoice = source("1", "10000", "0", Duration.ofMinutes(-10));
        login(testCashier);
        browser.get("http://localhost:" + port + "/returns");
        element("#invoiceNo").sendKeys(invoiceNumber(invoice));
        activateAndWaitForNavigation("form:has(#invoiceNo) button[type='submit']");
        assertTrue(element("main").getText().contains("168 giờ"));
    }

    @Test
    @DisplayName("AC6: Ca đóng trước khi duyệt thì phiếu vẫn chờ duyệt")
    void closedShiftBlocksApproval() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        var closed = utcNow();
        db.update("UPDATE shifts SET status='CLOSED',closed_at=?,closing_revenue=0,closing_cash_sales=0,"
                + "closing_cash_refunds=0,closing_expected_cash=1000000,closing_actual_cash=1000000,"
                + "closing_difference=0 WHERE id=?", closed, activeShift);
        login(manager);
        detail(invoice, receipt, true);
        activateAndWaitForNavigation("form[action$='/approve'] button[type='submit']");
        assertEquals("DRAFT", status(receipt));
        assertTrue(element("main").getText().contains("Ca của phiếu đã kết thúc"));
    }

    @Test
    @DisplayName("AC6: Thiếu xác nhận tiền mặt không hoàn tất phiếu")
    void cashRefundNeedsVerification() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        long product = sourceProduct(invoice);
        var stockBefore = stock(product);
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        approve(invoice, receipt);
        login(testCashier);
        detail(invoice, receipt, false);
        var verify = element("form[action$='/complete'] input[name='verified']");
        assertEquals("false", ((org.openqa.selenium.JavascriptExecutor) browser)
                .executeScript("return String(arguments[0].checkValidity())", verify));
        assertEquals("APPROVED", status(receipt));
        assertEquals(0, stockBefore.compareTo(stock(product)));
    }
}
