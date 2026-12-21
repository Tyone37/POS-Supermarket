package pos.automation.sprint3_autotest_nguyen;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AC4: Show empty ranking when there are no completed invoice lines. */
class EmptyProductSourceTest extends TopProductsSupport {
    @ParameterizedTest(name = "TC04: Chỉ có đơn {0} chưa phát hành hóa đơn")
    @ValueSource(strings = {"DRAFT", "PENDING", "CANCELLED"})
    void showsEmptyRankingForUncompletedOrders(String status) {
        long product = product("Chưa bán hoàn tất");
        long order = insert("orders", "order_no,shift_id,status,create_request_key,created_at,cancelled_at,"
                + "cancellation_reason", key("DH"), shift, status, key("req"), TIME,
                status.equals("CANCELLED") ? TIME.plusMinutes(1) : null,
                status.equals("CANCELLED") ? "Hủy fixture" : null);
        line(order, product, "Chưa bán hoàn tất", "2", "10000", "0");
        db.update("UPDATE orders SET subtotal_amount=20000,total_amount=20000 WHERE id=?", order);
        loginAndFilter();
        assertEquals("Không có sản phẩm bán trong kỳ.", element("#top-products tbody").getText());
    }

    @Test
    @DisplayName("TC04: Chỉ có sản phẩm ngừng bán trong danh mục vẫn không có doanh số")
    void showsEmptyRankingForUnsoldStoppedProducts() {
        long product = product("Chưa từng bán");
        db.update("UPDATE products SET status='STOPPED',stopped_at=? WHERE id=?", TIME, product);
        loginAndFilter();
        assertEquals("Không có sản phẩm bán trong kỳ.", element("#top-products tbody").getText());
        assertTrue(browser.findElements(By.cssSelector("#top-products nav")).isEmpty());
    }

    @Test
    @DisplayName("TC04: Kỳ trống ngay từ lần mở đầu tiên")
    void showsEmptyTableWithoutAnyFixtureSales() {
        product("Chỉ có trong danh mục");
        loginAndFilter();
        assertEquals("Không có sản phẩm bán trong kỳ.", element("#top-products tbody").getText());
        assertTrue(browser.findElements(By.cssSelector("#top-products td[data-label='Hạng']")).isEmpty());
    }

    @Test
    @DisplayName("TC04: Chỉ có hóa đơn VOID vẫn là kỳ không có sản phẩm bán")
    void excludesVoidedInvoiceFromEmptyRanking() {
        long product = product("Hóa đơn hủy");
        long invoice = sale(product, "Không tính", "2", "10000", "0", TIME);
        db.update("UPDATE invoices SET status='VOID' WHERE id=?", invoice);
        loginAndFilter();
        assertEquals("Không có sản phẩm bán trong kỳ.", element("#top-products tbody").getText());
    }
}
