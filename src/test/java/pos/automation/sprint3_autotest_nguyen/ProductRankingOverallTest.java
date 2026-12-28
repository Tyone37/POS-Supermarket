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

/** AC1: Check overall ranking from totals across invoices. */
class ProductRankingOverallTest extends TopProductsSupport {
    @Test
    @DisplayName("TC01: Hạng dựa trên tổng nhiều hóa đơn, không phải lượng lớn nhất một dòng")
    void ranksByAggregatedQuantity() {
        long first = product("Apple");
        long second = product("Zulu");
        sale(first, "Apple", "3", "10000", "0", TIME);
        sale(first, "Apple", "3", "10000", "0", TIME.plusMinutes(1));
        sale(second, "Zulu", "5", "10000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Apple", "6", "60000"), row(2, "Zulu", "5", "50000")));
    }

    @Test
    @DisplayName("TC01 – AC1: Xếp lượng giảm dần, rồi doanh thu giảm dần, rồi tên tăng dần")
    void ranksByQuantityThenRevenueThenName() {
        long zulu = product("Zulu");
        long banana = product("Banana");
        long apple = product("Apple");
        long cherry = product("Cherry");
        sale(cherry, "Cherry", "5", "10000", "0", TIME);
        sale(banana, "Banana", "5", "20000", "0", TIME);
        sale(apple, "Apple", "5", "20000", "0", TIME);
        sale(zulu, "Zulu", "6", "1000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Zulu", "6", "6000"), row(2, "Apple", "5", "100000"),
                row(3, "Banana", "5", "100000"), row(4, "Cherry", "5", "50000")));
    }
}
