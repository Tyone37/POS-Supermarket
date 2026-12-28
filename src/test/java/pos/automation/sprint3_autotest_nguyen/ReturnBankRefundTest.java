package pos.automation.sprint3_autotest_nguyen;

import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC6: bank refunds require manager evidence before cashier completion. */
class ReturnBankRefundTest extends ReturnsSupport {
    @Test
    @DisplayName("AC6: Phiếu hoàn khoản chờ mã giao dịch, chưa được hoàn tất")
    void bankPendingCannotComplete() {
        long invoice = bankSource();
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        managerApprovesBank(invoice, receipt);
        login(testCashier);
        detail(invoice, receipt, false);
        assertEquals("BANK_PENDING", status(receipt));
        assertTrue(browser.findElements(By.cssSelector("form[action$='/complete']")).isEmpty());
    }

    @Test
    @DisplayName("AC6: Quản lý ghi mã hoàn khoản rồi Thu ngân mới hoàn tất")
    void bankReferenceEnablesCompletion() {
        long invoice = bankSource();
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        managerApprovesBank(invoice, receipt);
        detail(invoice, receipt, true);
        String reference = key("BANK");
        element("input[name='bankReference']").sendKeys(reference);
        var verified = element("form[action$='/confirm-bank'] input[name='verified']");
        if (!verified.isSelected()) verified.click();
        submitReturnForm("form[action$='/confirm-bank']", null, reference);
        assertEquals("BANK_PAID", status(receipt));
        complete(invoice, receipt, null);
        assertEquals(1L, db.queryForObject("SELECT COUNT(*) FROM refund_payments "
                + "WHERE return_receipt_id=? AND method='BANK_TRANSFER' AND status='SUCCESS'",
                Long.class, receipt));
    }

    @Test
    @DisplayName("AC6: Chưa xác nhận đã kiểm tra giao dịch thì không gửi được hoàn khoản")
    void bankConfirmationNeedsVerification() {
        long invoice = bankSource();
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        managerApprovesBank(invoice, receipt);
        detail(invoice, receipt, true);
        element("input[name='bankReference']").sendKeys(key("BANK"));
        var verified = element("form[action$='/confirm-bank'] input[name='verified']");
        assertEquals("false", ((org.openqa.selenium.JavascriptExecutor) browser)
                .executeScript("return String(arguments[0].checkValidity())", verified));
        assertEquals("BANK_PENDING", status(receipt));
    }

    @Test
    @DisplayName("AC6: Mã giao dịch hoàn khoản có khoảng trắng bị từ chối")
    void invalidBankReferenceIsRejected() {
        long invoice = bankSource();
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        managerApprovesBank(invoice, receipt);
        detail(invoice, receipt, true);
        String reference = "BAD REF";
        element("input[name='bankReference']").sendKeys(reference);
        var verified = element("form[action$='/confirm-bank'] input[name='verified']");
        if (!verified.isSelected()) verified.click();
        submitReturnForm("form[action$='/confirm-bank']", null, reference);
        assertEquals("BANK_PENDING", status(receipt));
        assertTrue(element("main").getText().contains("Mã giao dịch"));
    }

    long bankSource() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        db.update("UPDATE payments SET method='BANK_TRANSFER', bank_reference=? WHERE id="
                + "(SELECT payment_id FROM invoices WHERE id=?)", key("PAYREF"), invoice);
        return invoice;
    }

    void managerApprovesBank(long invoice, long receipt) {
        login(manager);
        detail(invoice, receipt, true);
        activateAndWaitForNavigation("form[action$='/approve'] button[type='submit']");
        assertEquals("BANK_PENDING", status(receipt));
    }
}
