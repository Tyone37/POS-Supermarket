package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2PromotionExpiredTest extends Sprint2Support {
    @Test
    @DisplayName("TU-34-22: hết hạn khi mở thanh toán")
    void runScenario() {
        promotionFixture(); cart(false); cartTotal("90000"); checkout();
        // Simulate time passing by expiring only this disposable fixture, without changing the system clock.
        db.update("update promotions set ends_at=? where id=1", utc(java.time.Instant.now().minusSeconds(60)));
        pay("90000"); invalidated("100000");
    }
}
