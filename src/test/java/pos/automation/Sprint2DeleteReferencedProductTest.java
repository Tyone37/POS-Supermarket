package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2DeleteReferencedProductTest extends Sprint2Support {
    @Test
    @DisplayName("TU-31-23: chặn xóa sản phẩm có coupon tham chiếu")
    void runScenario() {
        couponFixture();
        db.update("update coupons set scope='PRODUCT',product_id=1 where id=1");
        db.update("update products set status='STOPPED',stopped_at=current_timestamp where id=1");
        login("auto_manager"); go("/products/1/delete"); submit("form[action='/products/1/delete']");
        assertEquals(1, db.queryForObject("select count(*) from products where id=1", Integer.class));
        assertEquals(1L, db.queryForObject("select product_id from coupons where id=1", Long.class));
        assertFalse(driver.findElements(org.openqa.selenium.By.cssSelector(".notice.danger")).isEmpty());
    }
}
