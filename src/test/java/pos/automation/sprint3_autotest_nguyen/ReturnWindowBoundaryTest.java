package pos.automation.sprint3_autotest_nguyen;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC6: exact 168-hour limit through the cashier lookup UI with a stable application clock. */
@Import(ReturnWindowBoundaryTest.FixedClock.class)
class ReturnWindowBoundaryTest extends ReturnsSupport {
    private static final Instant NOW = Instant.parse("2026-12-13T12:00:00Z");

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock returnBoundaryClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Test
    @DisplayName("AC6: Đúng 168 giờ vẫn được tra cứu")
    void exact168HoursIsAccepted() {
        long invoice = invoiceAt(NOW.minus(Duration.ofHours(168)));
        login(testCashier);
        lookup(invoice);
        assertTrue(element("main").getText().contains("Hàng gốc " + prefix));
    }

    @Test
    @DisplayName("AC6: Vượt mốc 168 giờ 1 mili giây bị từ chối")
    void oneMillisecondLateIsRejected() {
        long invoice = invoiceAt(NOW.minus(Duration.ofHours(168)).minusMillis(1));
        login(testCashier);
        browser.get("http://localhost:" + port + "/returns");
        element("#invoiceNo").sendKeys(invoiceNumber(invoice));
        activateAndWaitForNavigation("form:has(#invoiceNo) button[type='submit']");
        assertTrue(element("main").getText().contains("168 giờ"));
    }

    @Test
    @DisplayName("AC6: Hóa đơn vừa phát hành tại thời điểm hiện tại được tra cứu")
    void justIssuedInvoiceIsAccepted() {
        long invoice = invoiceAt(NOW);
        login(testCashier);
        lookup(invoice);
        assertTrue(element("main").getText().contains("Hàng gốc " + prefix));
    }

    @Test
    @DisplayName("AC6: Hóa đơn phát hành sau thời điểm hiện tại 1 mili giây bị từ chối")
    void oneMillisecondFutureInvoiceIsRejected() {
        long invoice = invoiceAt(NOW.plusMillis(1));
        login(testCashier);
        browser.get("http://localhost:" + port + "/returns");
        element("#invoiceNo").sendKeys(invoiceNumber(invoice));
        activateAndWaitForNavigation("form:has(#invoiceNo) button[type='submit']");
        assertTrue(element("main").getText().contains("168 giờ"));
    }

    long invoiceAt(Instant issuedAt) {
        long product = product("Hàng gốc " + prefix);
        long invoice = sale(product, "Hàng gốc " + prefix, "1", "10000", "0",
                LocalDateTime.ofInstant(issuedAt, ZoneOffset.UTC));
        sourceInvoices.add(invoice);
        return invoice;
    }
}
