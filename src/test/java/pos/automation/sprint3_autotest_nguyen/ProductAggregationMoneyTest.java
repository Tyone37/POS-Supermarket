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

/** AC2: Sum quantities and discounted money across invoices and lines. */
class ProductAggregationMoneyTest extends TopProductsSupport {
    @ParameterizedTest(name = "TC02: đơn giá {0}, giảm {1}, tổng hai hóa đơn {2}")
    @CsvSource({"10000.25,0,20000.50", "10000.25,0.25,20000", "10000.25,0.10,20000.30", "0.01,0,0.02"})
    void preservesDecimalRevenue(String price, String discount, String expected) {
        long product = product("Tiền lẻ");
        sale(product, "Tiền lẻ", "1", price, discount, TIME);
        sale(product, "Tiền lẻ", "1", price, discount, TIME.plusMinutes(1));
        loginAndFilter();
        assertRanking(List.of(row(1, "Tiền lẻ", "2", expected)));
    }

    @ParameterizedTest(name = "TC02: cộng {0} hóa đơn, giảm {1} mỗi hóa đơn")
    @CsvSource({"1,0", "2,0", "3,1000", "10,2000", "20,10000"})
    void aggregatesManyInvoices(int count, String discount) {
        long product = product("Sản phẩm cộng gộp");
        for (int index = 0; index < count; index++) {
            sale(product, "Sản phẩm cộng gộp", "2", "10000", discount, TIME.plusMinutes(index));
        }
        loginAndFilter();
        String revenue = new BigDecimal("20000").subtract(new BigDecimal(discount))
                .multiply(BigDecimal.valueOf(count)).toPlainString();
        assertRanking(List.of(row(1, "Sản phẩm cộng gộp", Integer.toString(2 * count), revenue)));
    }

    @Test
    @DisplayName("TC02: Nhiều dòng trên cùng hóa đơn không nhân doanh thu mỗi sản phẩm")
    void aggregatesSeveralLinesOnOneInvoice() {
        long first = product("Apple");
        long second = product("Banana");
        long invoice = sale(first, "Apple", "2", "10000", "2000", TIME);
        long order = db.queryForObject("SELECT order_id FROM invoices WHERE id=?", Long.class, invoice);
        line(order, second, "Banana", "3", "12000", "3000");
        db.update("UPDATE orders SET subtotal_amount=56000,discount_amount=5000,total_amount=51000 WHERE id=?", order);
        db.update("UPDATE invoices SET subtotal_amount=56000,discount_amount=5000,total_amount=51000 WHERE id=?", invoice);
        db.update("UPDATE payments SET amount_due=51000,amount_received=51000 WHERE order_id=?", order);
        loginAndFilter();
        assertRanking(List.of(row(1, "Banana", "3", "33000"), row(2, "Apple", "2", "18000")));
    }
}
