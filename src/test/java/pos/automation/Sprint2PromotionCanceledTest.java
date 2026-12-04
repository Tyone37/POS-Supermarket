package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2PromotionCanceledTest extends Sprint2Support {
    @Test
    @DisplayName("TU-34-23: hủy khuyến mãi khi mở thanh toán")
    void runScenario() {
        promotionFixture(); cart(false); cartTotal("90000"); checkout();
        var cashier = driver; driver = browser();
        login("auto_manager"); go("/promotions/1/cancel"); submit("form[action='/promotions/1/cancel']");
        assertEquals("CANCELED", db.queryForObject("select lifecycle_status from promotions where id=1", String.class));
        driver = cashier; pay("90000"); invalidated("100000");
    }
}
