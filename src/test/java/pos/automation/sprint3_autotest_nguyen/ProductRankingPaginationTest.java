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

/** AC1: Check page boundaries, ranks, and preserved period filters. */
class ProductRankingPaginationTest extends TopProductsSupport {
    @ParameterizedTest(name = "TC01: biên phân trang {0} sản phẩm")
    @ValueSource(ints = {24, 25, 50, 51})
    void respectsPageSizeBoundaries(int count) {
        for (int index = 1; index <= count; index++) {
            String name = "Hàng " + index;
            sale(product(name), name, Integer.toString(index), "1000", "0", TIME);
        }
        loginAndFilter();
        int page = 0;
        do {
            var expected = new java.util.ArrayList<List<String>>();
            int start = page * 25;
            for (int offset = start; offset < Math.min(count, start + 25); offset++) {
                int quantity = count - offset;
                expected.add(row(offset + 1, "Hàng " + quantity, Integer.toString(quantity),
                        Integer.toString(quantity * 1000)));
            }
            assertRanking(expected);
            boolean hasNext = (page + 1) * 25 < count;
            assertEquals(hasNext, !browser.findElements(By.cssSelector(
                    "#top-products nav a[href*='productPage=" + (page + 1) + "']")).isEmpty());
            if (!hasNext) {
                break;
            }
            activateAndWaitForNavigation("#top-products nav a[href*='productPage=" + (++page) + "']");
            element("#top-products");
        } while (true);
    }

    @Test
    @DisplayName("TC01: 26 sản phẩm phân trang giữ thứ tự hạng và bộ lọc")
    void paginatesWithoutLosingRankingOrPeriod() {
        for (int index = 1; index <= 26; index++) {
            String name = "Sản phẩm " + index;
            sale(product(name), name, Integer.toString(index), "1000", "0", TIME);
        }
        loginAndFilter();
        var expected = new java.util.ArrayList<List<String>>();
        for (int quantity = 26; quantity >= 2; quantity--) {
            expected.add(row(27 - quantity, "Sản phẩm " + quantity,
                    Integer.toString(quantity), Integer.toString(quantity * 1000)));
        }
        assertRanking(expected);
        activateAndWaitForNavigation("#top-products nav a[href*='productPage=1']");
        element("#top-products");
        assertRanking(List.of(row(26, "Sản phẩm 1", "1", "1000")));
        assertEquals(DAY.toString(), element("#report-from").getDomProperty("value"));
        assertEquals(DAY.toString(), element("#report-to").getDomProperty("value"));
        activateAndWaitForNavigation("#top-products nav a[href*='productPage=0']");
        element("#top-products");
        assertRanking(expected);
    }
}
