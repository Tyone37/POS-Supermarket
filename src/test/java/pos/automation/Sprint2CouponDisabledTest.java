package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2CouponDisabledTest extends Sprint2Support {
    @Test
    @DisplayName("TU-38-28: vô hiệu hóa coupon khi mở thanh toán")
    void runScenario() {
        couponFixture(); cart(true); applyCoupon(); checkout();
        var cashier = driver; driver = browser(); login("auto_manager"); go("/coupons/1/edit");
        element("#status--trigger").click();
        element(".select-menu [role='option'][data-value='DISABLED']").click();
        submit("form[action='/coupons/1']");
        assertEquals("DISABLED", db.queryForObject("select lifecycle_status from coupons where id=1", String.class));
        driver = cashier; pay("135000"); invalidated("150000");
    }
}
