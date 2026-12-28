package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** US-BC-05 AC3: sum of all visible daily pages matches the report period total. */
class DailyRevenueTotalTest extends DailyRevenueSupport {
    @ParameterizedTest(name = "TC03: Đối chiếu tổng của {0} ngày")
    @ValueSource(ints = {1, 2, 3, 7, 24, 25, 26, 31, 50, 51})
    void dailySumEqualsPeriodTotal(int days) {
        long product = product("Đối chiếu kỳ");
        sale(product, "Đối chiếu kỳ", "2", "10000", "2000", TIME);
        sale(product, "Đối chiếu kỳ", "3", "10000", "3000", TIME.plusDays(days - 1));
        loginAndFilter(DAY, DAY.plusDays(days - 1));
        var all = readAllDailyPages();
        assertEquals(days, all.size());
        BigDecimal sum = all.stream().map(DailyRow::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, sum.compareTo(periodRevenue()));
        assertEquals(0, sum.compareTo(new BigDecimal("45000")));
    }

    @Test
    @DisplayName("TC03: Phiếu hoàn tiền không bị trừ khỏi tổng từng ngày")
    void doesNotDeductRefundFromDailySales() {
        long product = product("Bán rồi trả");
        long invoice = sale(product, "Bán rồi trả", "2", "10000", "2000", TIME);
        long item = db.queryForObject("SELECT id FROM order_items WHERE order_id=?", Long.class,
                orderForInvoice(invoice));
        long receipt = insert("return_receipts", "return_no,invoice_id,status,created_at,completed_at",
                key("PT"), invoice, "COMPLETED", TIME.plusHours(1), TIME.plusHours(1));
        insert("return_items", "return_receipt_id,order_item_id,quantity,refund_amount,"
                + "resale_eligible,packaging_intact,unexpired", receipt, item, BigDecimal.ONE,
                new BigDecimal("9000"), true, true, true);
        insert("refund_payments", "return_receipt_id,shift_id,method,status,refund_amount,idempotency_key,"
                + "confirmed_by,created_at,completed_at", receipt, shift, "CASH", "SUCCESS",
                new BigDecimal("9000"), key("refund"), cashier, TIME.plusHours(1), TIME.plusHours(1));
        loginAndFilter(DAY, DAY.plusDays(1));
        assertDaily(List.of(daily(DAY, "18000"), daily(DAY.plusDays(1), "0")));
        assertEquals(0, periodRevenue().compareTo(new BigDecimal("18000")));
    }

    @ParameterizedTest(name = "TC03: Doanh thu sau giảm {0} đồng khớp tổng kỳ")
    @ValueSource(strings = {"0", "1", "9999", "10000"})
    void includesDiscountedRevenueInDailyAndPeriodTotal(String discount) {
        long product = product("Giảm giá đối chiếu");
        sale(product, "Giảm giá đối chiếu", "1", "10000", discount, TIME);
        BigDecimal expected = new BigDecimal("10000").subtract(new BigDecimal(discount));
        loginAndFilter(DAY, DAY);
        assertDaily(List.of(daily(DAY, expected.toPlainString())));
        assertEquals(0, periodRevenue().compareTo(expected));
    }

    @Test
    @DisplayName("TC03: Nhiều sản phẩm và hóa đơn ở hai ngày cộng đúng tổng kỳ")
    void sumsDifferentProductsAcrossDays() {
        long first = product("Hàng A đối chiếu");
        long second = product("Hàng B đối chiếu");
        sale(first, "Hàng A đối chiếu", "2", "12000", "1000", TIME);
        sale(second, "Hàng B đối chiếu", "1", "7000", "0", TIME.plusHours(2));
        sale(first, "Hàng A đối chiếu", "1", "12000", "2000", TIME.plusDays(1));
        loginAndFilter(DAY, DAY.plusDays(1));
        assertDaily(List.of(daily(DAY, "30000"), daily(DAY.plusDays(1), "10000")));
        assertEquals(0, periodRevenue().compareTo(new BigDecimal("40000")));
    }

    private List<DailyRow> readAllDailyPages() {
        var all = new ArrayList<DailyRow>();
        while (true) {
            all.addAll(dailyRows());
            var next = browser.findElements(By.cssSelector("#daily-revenue nav a[href*='dailyPage=']"))
                    .stream().filter(link -> link.getDomAttribute("href").contains("dailyPage="
                            + (all.size() / 25))).findFirst();
            if (all.size() % 25 != 0 || next.isEmpty()) {
                break;
            }
            activateAndWaitForNavigation("#daily-revenue nav a[href*='dailyPage=" + (all.size() / 25) + "']");
        }
        return all;
    }
}
