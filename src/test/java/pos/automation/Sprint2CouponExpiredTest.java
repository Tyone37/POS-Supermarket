package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2CouponExpiredTest extends Sprint2Support {
    @Test
    @DisplayName("TU-38-27: coupon hết hạn khi mở thanh toán")
    void runScenario() {
        couponFixture(); cart(true); applyCoupon(); checkout();
        db.update("update coupons set ends_at=? where id=1", utc(java.time.Instant.now().minusSeconds(60)));
        pay("135000"); invalidated("150000");
    }
}
