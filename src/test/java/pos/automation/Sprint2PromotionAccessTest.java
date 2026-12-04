package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2PromotionAccessTest extends Sprint2Support {
    @Test
    @DisplayName("TU-32-24: Thu ngân không được mở quản lý khuyến mãi")
    void runScenario() {
        login("auto_cashier"); go("/promotions");
        assertTrue(element("body").getText().matches("(?s).*(403|Forbidden|quyền).*"), "Cashier must be denied manager screen");
        assertEquals(0, db.queryForObject("select count(*) from promotions", Integer.class));
    }
}
