package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2EditPromotionTest extends Sprint2Support {
    @Test
    @DisplayName("TU-33-01: sửa mức giảm chương trình chưa bắt đầu")
    void runScenario() {
        futurePromotionFixture(); login("auto_manager"); go("/promotions/1");
        fill("#detailDiscount", "20"); submit("form[action='/promotions/1']");
        assertEquals(0, new java.math.BigDecimal("20").compareTo(db.queryForObject(
                "select discount_percent from promotions where id=1", java.math.BigDecimal.class)));
        driver.navigate().refresh();
        assertEquals("20", element("#detailDiscount").getDomProperty("value"));
    }
}
