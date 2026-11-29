package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2DirectDiscountTest extends Sprint2Support {
    @Test
    @DisplayName("TU-38-12: giảm trực tiếp trong hạn mức")
    void runScenario() {
        cart(true); direct("5000", null, null); cartTotal("145000"); money("discount_amount", "5000");
    }
}
