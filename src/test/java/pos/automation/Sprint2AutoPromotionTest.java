package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2AutoPromotionTest extends Sprint2Support {
    @Test
    @DisplayName("TU-34-01/02: quét hàng tự áp khuyến mãi, tăng số lượng")
    void runScenario() {
        promotionFixture(); cart(false); cartTotal("90000"); money("discount_amount", "10000");
        scan("AUTO-P1"); cartTotal("180000"); money("discount_amount", "20000");
        assertEquals(0, new java.math.BigDecimal("2").compareTo(db.queryForObject("select quantity from order_items where order_id=?", java.math.BigDecimal.class, orderId)));
    }
}
