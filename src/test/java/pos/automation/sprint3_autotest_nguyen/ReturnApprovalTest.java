package pos.automation.sprint3_autotest_nguyen;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC4: a manager must approve the current draft before completion. */
class ReturnApprovalTest extends ReturnsSupport {
    @Test
    @DisplayName("AC4: Phiếu mới chờ duyệt, chưa có nút hoàn tất và chưa đổi kho")
    void draftCannotBeCompleted() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        long product = sourceProduct(invoice);
        var before = stock(product);
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        assertEquals("DRAFT", status(receipt));
        assertTrue(browser.findElements(By.cssSelector("form[action$='/complete']")).isEmpty());
        assertEquals(0, before.compareTo(stock(product)));
    }

    @Test
    @DisplayName("AC4: Quản lý duyệt thì phiếu mới cho Thu ngân hoàn tất")
    void managerApprovalEnablesCompletion() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        approve(invoice, receipt);
        login(testCashier);
        detail(invoice, receipt, false);
        show("form[action$='/complete']");
        assertEquals(1, browser.findElements(By.cssSelector("form[action$='/complete']")).size());
    }

    @Test
    @DisplayName("AC4: Thu ngân không thể mở màn hình duyệt của Quản lý")
    void cashierCannotApprove() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        browser.get("http://localhost:" + port + "/returns/approvals/" + invoice + "/" + receipt);
        assertTrue(browser.findElements(By.cssSelector("form[action$='/approve']")).isEmpty());
        assertEquals("DRAFT", status(receipt));
    }

    @Test
    @DisplayName("AC4: Quản lý từ chối phiếu có lý do, kho không thay đổi")
    void managerRejectsDraftWithReason() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        long product = sourceProduct(invoice);
        var before = stock(product);
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        login(manager);
        detail(invoice, receipt, true);
        openRejectionDetails();
        element("form[action$='/reject'] textarea[name='rejectionReason']").sendKeys("Bao bì đã mở");
        submitReturnForm("form[action$='/reject']", null, null, "Bao bì đã mở");
        assertEquals("REJECTED", status(receipt));
        assertTrue(element("main").getText().contains("Bao bì đã mở"));
        assertEquals(0, before.compareTo(stock(product)));
    }

    @Test
    @DisplayName("AC4: Quản lý không thể từ chối khi chưa nhập lý do")
    void blankRejectionReasonIsBlocked() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        login(manager);
        detail(invoice, receipt, true);
        openRejectionDetails();
        var reason = element("form[action$='/reject'] textarea[name='rejectionReason']");
        assertEquals("false", ((org.openqa.selenium.JavascriptExecutor) browser)
                .executeScript("return String(arguments[0].checkValidity())", reason));
        assertEquals("DRAFT", status(receipt));
    }

    @Test
    @DisplayName("AC4: Phiên bản cũ không thể được duyệt")
    void staleVersionCannotBeApproved() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        login(manager);
        detail(invoice, receipt, true);
        ((org.openqa.selenium.JavascriptExecutor) browser).executeScript(
                "document.querySelector(\"form[action$='/approve'] input[name='version']\").value='0'");
        activateAndWaitForNavigation("form[action$='/approve'] button[type='submit']");
        assertEquals("DRAFT", status(receipt));
        assertTrue(element("main").getText().contains("Phiếu đã thay đổi"));
    }

    void openRejectionDetails() {
        var details = element("details.return-rejection");
        var javascript = (org.openqa.selenium.JavascriptExecutor) browser;
        javascript.executeScript("arguments[0].open = true", details);
        assertTrue(Boolean.TRUE.equals(javascript.executeScript("return arguments[0].open", details)));
    }
}
