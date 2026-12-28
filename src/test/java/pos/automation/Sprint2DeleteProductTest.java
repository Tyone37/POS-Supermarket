package pos.automation;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.*;

class Sprint2DeleteProductTest extends Sprint2Support {
    private static final String DELETE_LIST = "/products/delete";
    private static final String DELETE_FIRST = "/products/1/delete";
    private static final String CONFIRM_FORM = "form[action='/products/1/delete']";

    private enum ProductHistory { NONE, PROMOTION, STOCK_ADJUSTMENT }

    @ParameterizedTest(name = "TU-31-06: Xóa sản phẩm ngừng bán với lịch sử {0}")
    @EnumSource(ProductHistory.class)
    void deletesStoppedProduct(ProductHistory history) {
        if (history == ProductHistory.PROMOTION) {
            promotionFixture();
            db.update("insert into promotion_products(promotion_id,product_id) values(1,2)");
        } else if (history == ProductHistory.STOCK_ADJUSTMENT) {
            db.update("insert into inventory_movements(event_key,product_id,product_code_snapshot,movement_type,"
                    + "quantity_delta,reason,created_at) values('auto-adjust',1,'AUTO-P1','ADJUSTMENT',5,"
                    + "'Automation stock adjustment',?)", utc(Instant.now()));
        }
        stopProduct();
        login("auto_manager");
        openConfirmation();
        submit(CONFIRM_FORM);

        assertTrue(element(".notice.success").getText().contains("Đã xóa vĩnh viễn sản phẩm"));
        assertTrue(driver.findElements(By.cssSelector("a[href='" + DELETE_FIRST + "']")).isEmpty());
        assertEquals(0, productCount(1));
        assertEquals(1, productCount(2));
        if (history == ProductHistory.PROMOTION) {
            assertEquals(1, count("select count(*) from promotions where id=1"));
            assertEquals(0, count("select count(*) from promotion_products where product_id=1"));
            assertEquals(1, count("select count(*) from promotion_products where promotion_id=1 and product_id=2"));
        } else if (history == ProductHistory.STOCK_ADJUSTMENT) {
            assertEquals(1, count("select count(*) from inventory_movements where event_key='auto-adjust' "
                    + "and product_id is null and product_code_snapshot='AUTO-P1' and quantity_delta=5"));
        }
        go("/products?q=AUTO-P1");
        assertFalse(element("main").getText().contains("Automation P1"));
    }

    @ParameterizedTest(name = "TU-31-23: Chặn xóa khi có tham chiếu {0}")
    @CsvSource({"đơn hàng đang mở, false, đang có trong đơn hàng", "hóa đơn đã thanh toán, true, đã xuất hiện trên hóa đơn"})
    void protectsSalesReferences(String reference, boolean invoiced, String expectedMessage) {
        // The current schema stores product references through sales. The former coupon table was removed.
        cart(false);
        if (invoiced) {
            checkout();
            pay("100000");
            waitFor().until(d -> d.getCurrentUrl().matches(".*/invoices/\\d+$"));
        }
        stopProduct();
        driver = browser();
        login("auto_manager");
        openConfirmation();
        submit(CONFIRM_FORM);

        assertTrue(element(".notice.danger").getText().contains(expectedMessage));
        assertEquals(1, productCount(1));
        assertEquals("STOPPED", db.queryForObject("select status from products where id=1", String.class));
        assertEquals(1, db.queryForObject("select count(*) from order_items where order_id=? and product_id=1",
                Integer.class, orderId));
        assertEquals(invoiced ? 1 : 0, db.queryForObject("select count(*) from invoices where order_id=?",
                Integer.class, orderId));
    }

    @ParameterizedTest(name = "Không mở xác nhận cho sản phẩm {0}")
    @CsvSource({"đang bán, 1, 1", "không tồn tại, 999, 0"})
    void rejectsIneligibleConfirmation(String product, int id, int expectedCount) {
        login("auto_manager");
        String path = "/products/" + id + "/delete";
        go(path);

        assertTrue(element("[role='alert']").getText().contains("Chỉ được xóa sản phẩm đã ngừng bán"));
        assertTrue(driver.findElements(By.cssSelector("form[action='" + path + "']")).isEmpty());
        assertEquals(expectedCount, productCount(id));
    }

    @Test
    @DisplayName("TU-31-21: Chặn xác nhận xóa sau khi sản phẩm được kích hoạt ở phiên khác")
    void rejectsDeletionAfterAnotherSessionReactivatesProduct() {
        stopProduct();
        login("auto_manager");
        openConfirmation();
        var confirmationSession = driver;

        driver = browser();
        login("auto_manager");
        go("/products");
        String statusForm = "form[action='/products/1/status']";
        assertEquals("Kích hoạt", element(statusForm + " button[type='submit']").getText());
        submit(statusForm);
        assertTrue(element(".notice.success").getText().contains("Đã kích hoạt sản phẩm"));

        driver = confirmationSession;
        submit(CONFIRM_FORM);

        assertTrue(element(".notice.danger").getText().contains("Chỉ được xóa sản phẩm đã ngừng bán"));
        assertTrue(driver.findElements(By.cssSelector("a[href='" + DELETE_FIRST + "']")).isEmpty());
        assertEquals(1, productCount(1));
        assertEquals("ACTIVE", db.queryForObject("select status from products where id=1", String.class));
    }

    @Test
    @DisplayName("Quay lại màn hình danh sách giữ nguyên sản phẩm ngừng bán")
    void keepsStoppedProductWhenManagerCancels() {
        stopProduct();
        login("auto_manager");
        openConfirmation();
        element(CONFIRM_FORM + " a[href='" + DELETE_LIST + "']").click();

        assertTrue(driver.getCurrentUrl().endsWith(DELETE_LIST));
        assertTrue(element("a[href='" + DELETE_FIRST + "']").isDisplayed());
        assertEquals(1, productCount(1));
    }

    @ParameterizedTest(name = "Không mở màn hình xóa với quyền {0}")
    @CsvSource({"thu ngân, true", "khách chưa đăng nhập, false"})
    void protectsDeleteScreen(String role, boolean authenticated) {
        stopProduct();
        if (authenticated) {
            login("auto_cashier");
        }
        go(DELETE_LIST);

        if (authenticated) {
            assertTrue(element("body").getText().matches("(?is).*(403|Forbidden|quyền).*"));
        } else {
            assertTrue(driver.getCurrentUrl().endsWith("/login"));
            assertTrue(element("#username").isDisplayed());
        }
        assertTrue(driver.findElements(By.cssSelector("a[href='" + DELETE_FIRST + "']")).isEmpty());
        assertEquals(1, productCount(1));
    }

    private void stopProduct() {
        db.update("update products set status='STOPPED',stopped_at=current_timestamp where id=1");
    }

    private void openConfirmation() {
        go("/products");
        element("a[href='" + DELETE_LIST + "']").click();
        element("a[href='" + DELETE_FIRST + "']").click();
        assertTrue(element("main h1").getText().contains("Automation P1"));
    }

    private int productCount(int id) {
        return db.queryForObject("select count(*) from products where id=?", Integer.class, id);
    }

    private int count(String sql) {
        return db.queryForObject(sql, Integer.class);
    }
}
