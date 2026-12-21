package pos.automation.sprint3_autotest_nguyen;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC4: Change from a populated period to an empty one and back. */
class EmptyProductPeriodTest extends TopProductsSupport {
    @Test
    @DisplayName("TC04: Đổi kỳ có dữ liệu → trống → có dữ liệu phục hồi đúng bảng")
    void restoresRankingAfterReturningFromEmptyPeriod() {
        long product = product("Phục hồi bảng");
        sale(product, "Phục hồi bảng", "2", "10000", "0", TIME);
        loginAndFilter();
        var expected = List.of(row(1, "Phục hồi bảng", "2", "20000"));
        assertRanking(expected);
        filter(DAY.plusDays(1));
        assertEquals("Không có sản phẩm bán trong kỳ.", element("#top-products tbody").getText());
        filter(DAY);
        assertRanking(expected);
    }

    @Test
    @DisplayName("TC04 – AC4: Đổi sang kỳ trống hiện thông báo, không giữ dữ liệu kỳ cũ")
    void showsEmptyStateForPeriodWithoutSales() {
        long product = product("Sản phẩm kỳ trước");
        sale(product, "Sản phẩm kỳ trước", "2", "10000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Sản phẩm kỳ trước", "2", "20000")));
        filter(DAY.plusDays(1));
        assertTrue(browser.findElements(By.cssSelector("#top-products td[data-label='Sản phẩm']")).isEmpty());
        assertEquals("Không có sản phẩm bán trong kỳ.", element("#top-products tbody").getText());
        assertTrue(browser.findElements(By.cssSelector("#top-products nav")).isEmpty());
    }
}
