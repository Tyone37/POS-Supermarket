package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2CreatePromotionTest extends Sprint2Support {
    @Test
    @DisplayName("TU-32-01: tạo chương trình cho lịch tương lai")
    void runScenario() {
        login("auto_manager"); promotionForm();
        assertEquals(1, db.queryForObject("select count(*) from promotions where code='AUTO-NEW'", Integer.class));
        assertEquals(1, db.queryForObject("select count(*) from promotion_products where product_id=1", Integer.class));
        assertTrue(element("body").getText().contains("Chưa bắt đầu"));
        assertEquals(0, new java.math.BigDecimal("15").compareTo(db.queryForObject(
                "select discount_percent from promotions where code='AUTO-NEW'", java.math.BigDecimal.class)));
    }
}
