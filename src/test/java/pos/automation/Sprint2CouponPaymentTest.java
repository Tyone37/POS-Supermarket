package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2CouponPaymentTest extends Sprint2Support {
    @Test
    @DisplayName("TU-38-01/21: áp coupon và thanh toán, giữ snapshot hóa đơn")
    void runScenario() {
        couponFixture(); cart(true); applyCoupon(); checkout(); pay("135000");
        waitFor().until(d -> d.getCurrentUrl().matches(".*/invoices/\\d+$"));
        assertEquals("PAID", db.queryForObject("select status from orders where id=?", String.class, orderId));
        assertEquals(1, db.queryForObject("select count(*) from invoices where order_id=?", Integer.class, orderId));
        money("total_amount", "135000"); money("discount_amount", "15000");
        assertEquals(0, new java.math.BigDecimal("99").compareTo(db.queryForObject("select stock_quantity from products where id=1", java.math.BigDecimal.class)));
        assertTrue(element("body").getText().contains("135.000"));
    }
}
