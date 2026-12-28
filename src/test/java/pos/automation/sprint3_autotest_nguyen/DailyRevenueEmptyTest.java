package pos.automation.sprint3_autotest_nguyen;

import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** US-BC-05 AC2: every day appears, including days without a completed sale. */
class DailyRevenueEmptyTest extends DailyRevenueSupport {
    @ParameterizedTest(name = "TC02: Khoảng {0} ngày không có hóa đơn")
    @ValueSource(ints = {2, 3, 7, 24, 25})
    void showsEveryZeroDay(int days) {
        loginAndFilter(DAY, DAY.plusDays(days - 1));
        var expected = new ArrayList<DailyRow>();
        for (int offset = 0; offset < days; offset++) {
            expected.add(daily(DAY.plusDays(offset), "0"));
        }
        assertDaily(expected);
        assertEquals(0, periodRevenue().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("TC02: Ngày trống nằm giữa hai ngày có bán")
    void fillsMiddleGap() {
        long product = product("Ngày gián đoạn");
        sale(product, "Ngày gián đoạn", "1", "10000", "0", TIME);
        sale(product, "Ngày gián đoạn", "2", "10000", "0", TIME.plusDays(2));
        loginAndFilter(DAY, DAY.plusDays(2));
        assertDaily(List.of(daily(DAY, "10000"), daily(DAY.plusDays(1), "0"),
                daily(DAY.plusDays(2), "20000")));
    }

    @Test
    @DisplayName("TC02: Ngày trống ở đầu và cuối kỳ vẫn xuất hiện")
    void fillsLeadingAndTrailingDays() {
        long product = product("Giữa kỳ");
        sale(product, "Giữa kỳ", "1", "10000", "0", TIME);
        loginAndFilter(DAY.minusDays(1), DAY.plusDays(1));
        assertDaily(List.of(daily(DAY.minusDays(1), "0"), daily(DAY, "10000"),
                daily(DAY.plusDays(1), "0")));
    }

    @ParameterizedTest(name = "TC02: Ngày trống ở vị trí {0} trong kỳ ba ngày")
    @ValueSource(ints = {0, 1, 2})
    void fillsAnyMissingPosition(int missing) {
        long product = product("Vị trí ngày trống");
        for (int offset = 0; offset < 3; offset++) {
            if (offset != missing) {
                sale(product, "Vị trí ngày trống", "1", "10000", "0", TIME.plusDays(offset));
            }
        }
        loginAndFilter(DAY, DAY.plusDays(2));
        var expected = new ArrayList<DailyRow>();
        for (int offset = 0; offset < 3; offset++) {
            expected.add(daily(DAY.plusDays(offset), offset == missing ? "0" : "10000"));
        }
        assertDaily(expected);
    }

    @Test
    @DisplayName("TC02: 26 ngày trống hiện đủ qua hai trang")
    void showsZeroDaysOnBothPages() {
        loginAndFilter(DAY, DAY.plusDays(25));
        assertEquals(25, dailyRows().size());
        activateAndWaitForNavigation("#daily-revenue nav a[href*='dailyPage=1']");
        assertDaily(List.of(daily(DAY.plusDays(25), "0")));
        assertEquals(0, periodRevenue().compareTo(BigDecimal.ZERO));
    }

}
