package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2OverlappingPromotionTest extends Sprint2Support {
    @Test
    @DisplayName("TU-32-26: từ chối lịch trùng hoàn toàn cùng sản phẩm")
    void runScenario() {
        futurePromotionFixture();
        var day = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);
        var zone = java.time.ZoneId.of("Asia/Ho_Chi_Minh");
        db.update("update promotions set starts_at=?,ends_at=? where id=1",
                utc(day.atTime(8,0).atZone(zone).toInstant()),
                utc(day.atTime(18,0).atZone(zone).toInstant()));
        login("auto_manager"); promotionForm();
        assertEquals(1, db.queryForObject("select count(*) from promotions", Integer.class));
        assertTrue(element("#create-promotion .notice.danger").getText().contains("trùng"));
    }
}
