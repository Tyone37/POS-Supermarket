package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2ManagerApprovalTest extends Sprint2Support {
    @Test
    @DisplayName("TU-38-18: Quản lý duyệt giảm vượt hạn mức")
    void runScenario() {
        cart(true); cartTotal("150000");
        // Verify the same manager credentials through the real login form before requesting approval.
        var cashier = driver; driver = browser(); login("auto_manager"); driver = cashier;
        direct("20000", "auto_manager", PASSWORD);
        assertAll(() -> cartTotal("130000"), () -> money("discount_amount", "20000"),
            () -> assertEquals(2L, db.queryForObject("select approved_by from orders where id=?", Long.class, orderId)));
    }
}
