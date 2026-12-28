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

/** AC1: Check quantity, discounted revenue, name, and exact ties. */
class ProductRankingTieBreakTest extends TopProductsSupport {
    @Test
    @DisplayName("TC01: Hai ID bằng lượng, tiền và tên vẫn giữ hai dòng khi tải lại")
    void keepsSeparateRowsForExactTies() {
        long first = product("Trùng hoàn toàn");
        long second = product("Trùng hoàn toàn");
        sale(second, "Trùng hoàn toàn", "2", "10000", "0", TIME);
        sale(first, "Trùng hoàn toàn", "2", "10000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Trùng hoàn toàn", "2", "20000"),
                row(2, "Trùng hoàn toàn", "2", "20000")));
        browser.navigate().refresh();
        element("#top-products");
        assertRanking(List.of(row(1, "Trùng hoàn toàn", "2", "20000"),
                row(2, "Trùng hoàn toàn", "2", "20000")));
    }

    @Test
    @DisplayName("TC01: Giảm 100% vẫn tính lượng bán, doanh thu bằng 0")
    void includesZeroRevenueProductInQuantityRanking() {
        long first = product("Tặng toàn bộ");
        long second = product("Có doanh thu");
        sale(first, "Tặng toàn bộ", "3", "10000", "30000", TIME);
        sale(second, "Có doanh thu", "2", "10000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Tặng toàn bộ", "3", "0"), row(2, "Có doanh thu", "2", "20000")));
    }

    @Test
    @DisplayName("TC01: Tên dùng để phá hòa lấy từ snapshot thay vì danh mục hiện tại")
    void breaksTiesByHistoricalName() {
        long first = product("Zulu danh mục");
        long second = product("Apple danh mục");
        sale(first, "Apple lịch sử", "2", "10000", "0", TIME);
        sale(second, "Zulu lịch sử", "2", "10000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Apple lịch sử", "2", "20000"),
                row(2, "Zulu lịch sử", "2", "20000")));
    }

    @ParameterizedTest(name = "TC01: {0}")
    @CsvSource({
            "Ưu tiên lượng dù doanh thu thấp, 6, 1000, 5, 20000, Zulu, Apple, Zulu",
            "Lượng bằng nhau xét doanh thu, 5, 20000, 5, 10000, Zulu, Apple, Zulu",
            "Lượng và tiền bằng nhau xét tên, 5, 10000, 5, 10000, Zulu, Apple, Apple",
            "Giá cao không thay thứ tự lượng, 1, 999999, 2, 1000, Apple, Zulu, Zulu",
            "Một đơn vị chênh lệch vẫn quyết định hạng, 100, 1, 99, 10000, Zulu, Apple, Zulu"
    })
    void ranksTwoProducts(String scenario, String firstQuantity, String firstPrice,
                         String secondQuantity, String secondPrice, String firstName,
                         String secondName, String winner) {
        long first = product(firstName);
        long second = product(secondName);
        sale(first, firstName, firstQuantity, firstPrice, "0", TIME);
        sale(second, secondName, secondQuantity, secondPrice, "0", TIME.plusHours(1));
        loginAndFilter();
        var firstRow = row(winner.equals(firstName) ? 1 : 2, firstName, firstQuantity,
                new BigDecimal(firstQuantity).multiply(new BigDecimal(firstPrice)).toPlainString());
        var secondRow = row(winner.equals(secondName) ? 1 : 2, secondName, secondQuantity,
                new BigDecimal(secondQuantity).multiply(new BigDecimal(secondPrice)).toPlainString());
        assertRanking(winner.equals(firstName) ? List.of(firstRow, secondRow) : List.of(secondRow, firstRow));
    }

    @Test
    @DisplayName("TC01: Xếp theo doanh thu SAU giảm, không theo giá trị trước giảm")
    void ranksUsingDiscountedRevenue() {
        long first = product("Apple");
        long second = product("Zulu");
        sale(first, "Apple", "5", "20000", "50000", TIME);
        sale(second, "Zulu", "5", "15000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Zulu", "5", "75000"), row(2, "Apple", "5", "50000")));
    }

    @Test
    @DisplayName("TC01: Hai ID sản phẩm trùng tên vẫn là hai dòng riêng")
    void keepsDistinctProductsWithSameName() {
        long first = product("Cùng tên");
        long second = product("Cùng tên");
        sale(first, "Cùng tên", "3", "10000", "0", TIME);
        sale(second, "Cùng tên", "2", "20000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Cùng tên", "3", "30000"), row(2, "Cùng tên", "2", "40000")));
    }
}
