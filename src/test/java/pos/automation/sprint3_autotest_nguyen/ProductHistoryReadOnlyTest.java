package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** AC3: Reopening reports must not change invoice or stock data. */
class ProductHistoryReadOnlyTest extends TopProductsSupport {
    @Test
    @DisplayName("TC03: Xem lại báo cáo nhiều lần không đổi hóa đơn hoặc tồn kho")
    void repeatedReadsDoNotModifyInvoiceOrStock() {
        long product = product("Chỉ đọc");
        long invoice = sale(product, "Tên lịch sử", "2", "10000", "2000", TIME);
        var beforeInvoice = db.queryForMap("SELECT * FROM invoices WHERE id=?", invoice);
        var beforeProduct = db.queryForMap("SELECT * FROM products WHERE id=?", product);
        loginAndFilter();
        for (int index = 0; index < 3; index++) {
            browser.navigate().refresh();
            element("#top-products");
            assertRanking(List.of(row(1, "Tên lịch sử", "2", "18000")));
        }
        assertEquals(beforeInvoice, db.queryForMap("SELECT * FROM invoices WHERE id=?", invoice));
        assertEquals(beforeProduct, db.queryForMap("SELECT * FROM products WHERE id=?", product));
    }
}
