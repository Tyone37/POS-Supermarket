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

/** AC2: Filter completed invoices, payment methods, shifts, and Vietnam dates. */
class ProductAggregationScopeTest extends TopProductsSupport {
    @ParameterizedTest(name = "TC02: Thêm lần thanh toán {0} không nhân đôi hóa đơn SUCCESS")
    @CsvSource({"FAILED", "PENDING"})
    void ignoresOtherPaymentAttempts(String status) {
        long product = product("Một lần bán");
        long invoice = sale(product, "Một lần bán", "2", "10000", "2000", TIME);
        insert("payments", "order_id,method,status,amount_due,amount_received,change_amount,"
                + "idempotency_key,created_at,completed_at", orderForInvoice(invoice), "CASH", status,
                new BigDecimal("18000"), BigDecimal.ZERO, BigDecimal.ZERO, key("attempt"),
                TIME.minusMinutes(1), status.equals("FAILED") ? TIME.minusMinutes(1) : null);
        loginAndFilter();
        assertRanking(List.of(row(1, "Một lần bán", "2", "18000")));
    }

    @Test
    @DisplayName("TC02: Cộng đủ hóa đơn tiền mặt và chuyển khoản của cùng sản phẩm")
    void combinesCashAndBankSales() {
        long product = product("Hai phương thức");
        sale(product, "Hai phương thức", "2", "10000", "2000", TIME);
        long bank = sale(product, "Hai phương thức", "3", "12000", "3000", TIME.plusMinutes(1));
        db.update("UPDATE payments SET method='BANK_TRANSFER',bank_reference=? WHERE order_id=?",
                key("bank"), orderForInvoice(bank));
        loginAndFilter();
        assertRanking(List.of(row(1, "Hai phương thức", "5", "51000")));
    }

    @Test
    @DisplayName("TC02: Hóa đơn của hai ca khác nhau vẫn cộng vào cùng sản phẩm")
    void combinesSalesAcrossShifts() {
        long nextShift = additionalClosedShift();
        long product = product("Hai ca");
        sale(product, "Hai ca", "2", "10000", "0", TIME);
        long second = sale(product, "Hai ca", "3", "10000", "0", TIME.plusHours(1));
        db.update("UPDATE orders SET shift_id=? WHERE id=?", nextShift, orderForInvoice(second));
        loginAndFilter();
        assertRanking(List.of(row(1, "Hai ca", "5", "50000")));
    }

    @ParameterizedTest(name = "TC02: {0} UTC {1} thuộc ngày Việt Nam = {2}")
    @CsvSource({
            "Hôm trước, 16:59:59, false", "Hôm trước, 17:00:00, true",
            "Hôm nay, 16:59:59, true", "Hôm nay, 17:00:00, false"
    })
    void respectsVietnamDayBoundaries(String day, String time, boolean included) {
        long product = product("Biên ngày");
        var date = day.equals("Hôm trước") ? DAY.minusDays(1) : DAY;
        sale(product, "Biên ngày", "2", "10000", "0",
                LocalDateTime.of(date, java.time.LocalTime.parse(time)));
        loginAndFilter();
        if (included) {
            assertRanking(List.of(row(1, "Biên ngày", "2", "20000")));
        } else {
            assertEquals("Không có sản phẩm bán trong kỳ.", element("#top-products tbody").getText());
        }
    }

    @Test
    @DisplayName("TC02 – AC2: Cộng nhiều hóa đơn sau giảm, loại đơn nháp/VOID/ngoài kỳ")
    void aggregatesCompletedInvoiceLinesAfterDiscount() {
        long product = product("Sữa lịch sử");
        sale(product, "Sữa lịch sử", "2", "10000", "2000", TIME);
        sale(product, "Sữa lịch sử", "3", "12000", "3000", TIME.plusHours(1));
        // Ngày Việt Nam: [17:00 UTC hôm trước, 17:00 UTC hôm nay).
        sale(product, "Sữa lịch sử", "1", "10000", "0", DAY.minusDays(1).atTime(17, 0));
        sale(product, "Ngoài kỳ trước", "99", "10000", "0", DAY.minusDays(1).atTime(16, 59, 59));
        sale(product, "Ngoài kỳ sau", "99", "10000", "0", DAY.atTime(17, 0));
        long voidInvoice = sale(product, "VOID không tính", "99", "10000", "0", TIME.plusHours(2));
        db.update("UPDATE invoices SET status='VOID' WHERE id=?", voidInvoice);
        long draft = insert("orders", "order_no,shift_id,status,create_request_key,created_at",
                key("DRAFT"), shift, "DRAFT", key("request"), TIME);
        line(draft, product, "Đơn nháp không tính", "99", "10000", "0");
        loginAndFilter();
        assertRanking(List.of(row(1, "Sữa lịch sử", "6", "61000")));
        assertTrue(element("#top-products .cardhead").getText()
                .contains("Doanh thu sau giảm, chưa trừ trả hàng và hoàn tiền."));
    }
}
