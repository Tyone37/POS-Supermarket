package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2DeleteStoppedProductTest extends Sprint2Support {
    @Test
    @DisplayName("TU-31-06: xóa sản phẩm ngừng bán chưa có tham chiếu")
    void runScenario() {
        db.update("update products set status='STOPPED',stopped_at=current_timestamp where id=1");
        login("auto_manager"); go("/products/1/delete"); submit("form[action='/products/1/delete']");
        assertEquals(0, db.queryForObject("select count(*) from products where id=1", Integer.class));
        go("/products?q=AUTO-P1"); assertFalse(element("body").getText().contains("Automation P1"));
    }
}
