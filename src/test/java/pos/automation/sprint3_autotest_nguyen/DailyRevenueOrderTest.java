package pos.automation.sprint3_autotest_nguyen;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** US-BC-05 AC1: daily rows follow the selected period and Vietnam calendar order. */
class DailyRevenueOrderTest extends DailyRevenueSupport {
    @ParameterizedTest(name = "TC01: {0} ngày giữ thứ tự qua phân trang")
    @ValueSource(ints = {25, 26, 31, 50})
    void keepsAscendingDatesAcrossPages(int days) {
        long product = product("Bán ở đầu và cuối kỳ");
        sale(product, "Bán ở đầu và cuối kỳ", "2", "10000", "0", TIME);
        sale(product, "Bán ở đầu và cuối kỳ", "3", "10000", "0", TIME.plusDays(days - 1));
        loginAndFilter(DAY, DAY.plusDays(days - 1));
        int count = 0;
        while (true) {
            var rows = dailyRows();
            for (var row : rows) {
                assertEquals(DAY.plusDays(count), row.day());
                String expected = count == 0 ? "20000" : count == days - 1 ? "30000" : "0";
                assertEquals(0, row.revenue().compareTo(new java.math.BigDecimal(expected)));
                count++;
            }
            if (count == days) {
                break;
            }
            activateAndWaitForNavigation("#daily-revenue nav a[href*='dailyPage=" + (count / 25) + "']");
        }
        assertEquals(days, count);
    }

    @ParameterizedTest(name = "TC01: Mốc UTC {0} thuộc ngày Việt Nam {1}")
    @CsvSource({"16:59:58, 0", "16:59:59.999, 0", "17:00:00.001, 1", "23:59:59, 1"})
    void assignsMillisecondBoundaries(String utcTime, int dayOffset) {
        long product = product("Mốc mili giây");
        sale(product, "Mốc mili giây", "1", "10000", "0",
                LocalDateTime.of(DAY, java.time.LocalTime.parse(utcTime)));
        loginAndFilter(DAY, DAY.plusDays(1));
        assertDaily(List.of(daily(DAY, dayOffset == 0 ? "10000" : "0"),
                daily(DAY.plusDays(1), dayOffset == 1 ? "10000" : "0")));
    }

    @Test
    @DisplayName("TC01: Nhiều ngày hiển thị tăng dần dù hóa đơn được chèn ngược thứ tự")
    void ordersDaysAscending() {
        long product = product("Hàng theo ngày");
        sale(product, "Hàng theo ngày", "3", "10000", "0", TIME.plusDays(2));
        sale(product, "Hàng theo ngày", "1", "10000", "0", TIME);
        sale(product, "Hàng theo ngày", "2", "10000", "0", TIME.plusDays(1));
        loginAndFilter(DAY, DAY.plusDays(2));
        assertDaily(List.of(daily(DAY, "10000"), daily(DAY.plusDays(1), "20000"),
                daily(DAY.plusDays(2), "30000")));
    }

    @ParameterizedTest(name = "TC01: Hóa đơn lúc {0} UTC thuộc ngày Việt Nam {1}")
    @CsvSource({"16:59:59, 0", "17:00:00, 1", "17:00:01, 1"})
    void assignsInvoiceAtDayBoundary(String utcTime, int dayOffset) {
        long product = product("Hàng sát mốc");
        sale(product, "Hàng sát mốc", "2", "10000", "0",
                LocalDateTime.of(DAY, java.time.LocalTime.parse(utcTime)));
        loginAndFilter(DAY, DAY.plusDays(1));
        assertDaily(List.of(daily(DAY, dayOffset == 0 ? "20000" : "0"),
                daily(DAY.plusDays(1), dayOffset == 1 ? "20000" : "0")));
    }

    @Test
    @DisplayName("TC01: Một ngày cộng đủ nhiều hóa đơn sau giảm")
    void sumsInvoicesWithinEachDay() {
        long product = product("Nhiều hóa đơn");
        sale(product, "Nhiều hóa đơn", "2", "10000", "2000", TIME);
        sale(product, "Nhiều hóa đơn", "3", "10000", "3000", TIME.plusHours(1));
        sale(product, "Nhiều hóa đơn", "1", "10000", "0", TIME.plusDays(1));
        loginAndFilter(DAY, DAY.plusDays(1));
        assertDaily(List.of(daily(DAY, "45000"), daily(DAY.plusDays(1), "10000")));
    }
}
