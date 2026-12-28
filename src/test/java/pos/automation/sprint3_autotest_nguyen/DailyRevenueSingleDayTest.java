package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** US-BC-05 AC4: a one-day filter displays exactly one daily row. */
class DailyRevenueSingleDayTest extends DailyRevenueSupport {
    @ParameterizedTest(name = "TC04: Một ngày với {0} hóa đơn")
    @CsvSource({"0, 0", "1, 10000", "3, 30000"})
    void displaysExactlyOneDay(int invoices, String expected) {
        long product = product("Một ngày");
        for (int index = 0; index < invoices; index++) {
            sale(product, "Một ngày", "1", "10000", "0", TIME.plusMinutes(index));
        }
        loginAndFilter(DAY, DAY);
        assertDaily(List.of(daily(DAY, expected)));
        assertEquals(0, periodRevenue().compareTo(new BigDecimal(expected)));
        assertTrue(browser.findElements(By.cssSelector("#daily-revenue nav")).isEmpty());
    }

    @Test
    @DisplayName("TC04: Đổi từ ngày có doanh thu sang ngày trống vẫn chỉ còn một dòng")
    void changesFromPopulatedToEmptySingleDay() {
        long product = product("Đổi ngày");
        sale(product, "Đổi ngày", "1", "10000", "0", TIME);
        loginAndFilter(DAY, DAY);
        assertDaily(List.of(daily(DAY, "10000")));
        filter(DAY.plusDays(1));
        assertDaily(List.of(daily(DAY.plusDays(1), "0")));
    }

    @Test
    @DisplayName("TC04: Sát ranh giới UTC vẫn thuộc đúng một ngày Việt Nam")
    void oneDayRespectsVietnamBoundary() {
        long product = product("Sát mốc");
        sale(product, "Sát mốc", "1", "10000", "0", DAY.minusDays(1).atTime(17, 0));
        sale(product, "Sát mốc", "2", "10000", "0", DAY.atTime(17, 0));
        loginAndFilter(DAY, DAY);
        assertDaily(List.of(daily(DAY, "10000")));
        assertEquals(0, periodRevenue().compareTo(new BigDecimal("10000")));
    }

    @ParameterizedTest(name = "TC04: Lọc một ngày tại mốc UTC {0}")
    @CsvSource({"16:59:59, 0", "17:00:00, 1", "23:59:59, 1"})
    void oneDayFilterUsesVietnamDate(String utcTime, int dayOffset) {
        long product = product("Lọc mốc Việt Nam");
        sale(product, "Lọc mốc Việt Nam", "1", "10000", "0",
                java.time.LocalDateTime.of(DAY, java.time.LocalTime.parse(utcTime)));
        filterSingleDayWithLogin(dayOffset);
    }

    private void filterSingleDayWithLogin(int dayOffset) {
        var selected = DAY.plusDays(dayOffset);
        loginAndFilter(selected, selected);
        assertDaily(List.of(daily(selected, "10000")));
        assertEquals(0, periodRevenue().compareTo(new BigDecimal("10000")));
    }

    @Test
    @DisplayName("TC04: Đổi ngày lọc hai chiều không giữ doanh thu cũ")
    void switchingSingleDaysUpdatesRevenueEveryTime() {
        long product = product("Đổi ngày qua lại");
        sale(product, "Đổi ngày qua lại", "1", "10000", "0", TIME);
        sale(product, "Đổi ngày qua lại", "2", "10000", "0", TIME.plusDays(1));
        loginAndFilter(DAY, DAY);
        assertDaily(List.of(daily(DAY, "10000")));
        filter(DAY.plusDays(1));
        assertDaily(List.of(daily(DAY.plusDays(1), "20000")));
        filter(DAY);
        assertDaily(List.of(daily(DAY, "10000")));
        assertEquals(0, periodRevenue().compareTo(new BigDecimal("10000")));
    }
}
