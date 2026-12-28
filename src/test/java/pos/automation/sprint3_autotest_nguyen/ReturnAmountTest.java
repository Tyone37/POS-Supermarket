package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** AC3: historical refund and exchange settlement on the visible receipt. */
class ReturnAmountTest extends ReturnsSupport {
    @Test
    @DisplayName("AC3: Trả một phần tính theo đơn giá sau giảm của hóa đơn gốc")
    void partialRefundUsesHistoricalDiscount() {
        long invoice = source("2", "10000", "4000", Duration.ofHours(1));
        login(testCashier);
        long receipt = draft(invoice, "1", null, null);
        assertMoney("8000", detailAmount("Giá trị hàng trả"));
        assertMoney("8000", detailAmount("Hoàn khách bằng tiền mặt tại ca của phiếu"));
        assertMoney("8000", db.queryForObject("SELECT return_amount FROM return_receipts WHERE id=?",
                BigDecimal.class, receipt));
    }

    @ParameterizedTest(name = "AC3: Hàng đổi giá {0}, thu thêm {1}, hoàn {2}")
    @CsvSource({"10000,0,0", "15000,5000,0", "5000,0,5000"})
    void exchangeShowsCorrectDifference(String replacementPrice, String due, String refund) {
        long invoice = source("1", "10000", "0", Duration.ofHours(1));
        long replacement = product("Hàng đổi " + prefix);
        db.update("UPDATE products SET sale_price=? WHERE id=?", new BigDecimal(replacementPrice), replacement);
        String code = db.queryForObject("SELECT code FROM products WHERE id=?", String.class, replacement);
        login(testCashier);
        draft(invoice, "1", code, "1");
        assertMoney("10000", detailAmount("Giá trị hàng trả"));
        assertMoney(replacementPrice, detailAmount("Giá trị hóa đơn mới"));
        assertMoney(due, detailAmount("Khách trả thêm bằng tiền mặt"));
        assertMoney(refund, detailAmount("Hoàn khách bằng tiền mặt tại ca của phiếu"));
    }

    @Test
    @DisplayName("AC3: Đổi giá niêm yết sau bán không làm đổi tiền hoàn theo hóa đơn gốc")
    void currentCatalogPriceDoesNotChangeOriginalRefund() {
        long invoice = source("2", "10000", "4000", Duration.ofHours(1));
        long product = sourceProduct(invoice);
        db.update("UPDATE products SET sale_price=50000 WHERE id=?", product);
        login(testCashier);
        draft(invoice, "1", null, null);
        assertMoney("8000", detailAmount("Giá trị hàng trả"));
        assertMoney("8000", detailAmount("Hoàn khách bằng tiền mặt tại ca của phiếu"));
    }

    @Test
    @DisplayName("AC3: Đổi hai món đắt hơn sau giảm tính đúng chênh lệch phải thu")
    void multiQuantityExchangeUsesDiscountedCredit() {
        long invoice = source("3", "10000", "6000", Duration.ofHours(1));
        long replacement = product("Hàng đổi nhiều " + prefix);
        String code = db.queryForObject("SELECT code FROM products WHERE id=?", String.class, replacement);
        login(testCashier);
        draft(invoice, "2", code, "2");
        assertMoney("16000", detailAmount("Giá trị hàng trả"));
        assertMoney("20000", detailAmount("Giá trị hóa đơn mới"));
        assertMoney("4000", detailAmount("Khách trả thêm bằng tiền mặt"));
    }

    static void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
    }
}
