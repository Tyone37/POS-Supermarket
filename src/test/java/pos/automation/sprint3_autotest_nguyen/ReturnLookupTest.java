package pos.automation.sprint3_autotest_nguyen;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC1: cashier lookup and source invoice line display. */
class ReturnLookupTest extends ReturnsSupport {
    @Test
    @DisplayName("AC1: Nhập số hóa đơn hiển thị hàng gốc, số đã mua và còn trả")
    void findsIssuedInvoiceByNumber() {
        long invoice = source("3", "10000", "3000", Duration.ofHours(2));
        login(testCashier);
        lookup(invoice);
        show("form:has(#returnReason) table");
        var line = element("form:has(#returnReason) tbody tr");
        assertTrue(line.getText().contains("Hàng gốc " + prefix));
        assertTrue(line.getText().contains("3"));
        assertEquals(0, new java.math.BigDecimal(line.findElement(By.cssSelector(
                "input[name='lines[0].quantity']")).getDomAttribute("max"))
                .compareTo(new java.math.BigDecimal("3")));
    }

    @Test
    @DisplayName("AC1: Máy quét nhập như bàn phím vẫn tra đúng số hóa đơn")
    void scannerKeyboardInputFindsInvoice() {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        login(testCashier);
        browser.get("http://localhost:" + port + "/returns");
        for (char character : invoiceNumber(invoice).toCharArray()) {
            element("#invoiceNo").sendKeys(Character.toString(character));
        }
        activateAndWaitForNavigation("form:has(#invoiceNo) button[type='submit']");
        show("form:has(#returnReason) table");
        assertTrue(element("main").getText().contains("Hóa đơn " + invoiceNumber(invoice)));
    }

    @Test
    @DisplayName("AC1: Mã hóa đơn không tồn tại không hiện form trả đổi")
    void unknownInvoiceShowsError() {
        login(testCashier);
        browser.get("http://localhost:" + port + "/returns");
        element("#invoiceNo").sendKeys(key("missing"));
        activateAndWaitForNavigation("form:has(#invoiceNo) button[type='submit']");
        assertTrue(element("main").getText().contains("Không tìm thấy hóa đơn"));
        assertTrue(browser.findElements(By.cssSelector("#returnReason")).isEmpty());
    }
}
