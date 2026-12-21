package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Shared Selenium readers for the daily revenue table and period total. */
abstract class DailyRevenueSupport extends TopProductsSupport {
    record DailyRow(LocalDate day, BigDecimal revenue) { }

    List<DailyRow> dailyRows() {
        element("#daily-revenue tbody");
        var rows = new ArrayList<DailyRow>();
        for (WebElement tr : browser.findElements(By.cssSelector("#daily-revenue tbody tr"))) {
            String date = tr.findElement(By.cssSelector("time")).getDomAttribute("datetime");
            String amount = tr.findElement(By.cssSelector("td[data-label='Doanh thu']")).getText();
            rows.add(new DailyRow(LocalDate.parse(date), displayedMoney(amount)));
        }
        return List.copyOf(rows);
    }

    BigDecimal periodRevenue() {
        return displayedMoney(element("#report-revenue").getText());
    }

    void assertDaily(List<DailyRow> expected) {
        assertEquals(expected, dailyRows());
    }

    static DailyRow daily(LocalDate day, String revenue) {
        return new DailyRow(day, new BigDecimal(revenue));
    }

    static BigDecimal displayedMoney(String value) {
        String normalized = value.replace("₫", "").replace(".", "").replace(",", ".")
                .replaceAll("\\s", "").trim();
        return new BigDecimal(normalized);
    }
}
