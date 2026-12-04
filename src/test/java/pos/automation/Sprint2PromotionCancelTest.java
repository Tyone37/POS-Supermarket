package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2PromotionCancelTest extends Sprint2Support {
    @Test
    @DisplayName("TU-33-08/09: hủy chương trình và đơn mới lấy giá gốc")
    void runScenario() {
        promotionFixture(); login("auto_manager"); go("/promotions/1/cancel"); submit("form[action='/promotions/1/cancel']");
        assertEquals("CANCELED", db.queryForObject("select lifecycle_status from promotions where id=1", String.class));
        driver = browser(); cart(false); cartTotal("100000"); money("discount_amount", "0");
    }
}
