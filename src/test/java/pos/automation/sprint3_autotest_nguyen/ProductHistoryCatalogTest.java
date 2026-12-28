package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** AC3: Preserve sales after catalog name, code, price, or status changes. */
class ProductHistoryCatalogTest extends TopProductsSupport {
    @Test
    @DisplayName("TC03: Đổi mã và barcode danh mục không tách hoặc mất doanh số lịch sử")
    void preservesGroupingAfterCatalogCodesChange() {
        long product = product("Tên danh mục");
        sale(product, "Tên khi bán", "2", "10000", "0", TIME);
        db.update("UPDATE products SET code=?,barcode=? WHERE id=?", key("newCode"), key("newBar"), product);
        sale(product, "Tên khi bán", "3", "10000", "0", TIME.plusHours(1));
        loginAndFilter();
        assertRanking(List.of(row(1, "Tên khi bán", "5", "50000")));
    }

    @ParameterizedTest(name = "TC03: đổi danh mục tên={0}, giá={1}")
    @CsvSource({"true,false", "false,true", "true,true"})
    void keepsSnapshotAfterCatalogEdit(boolean rename, boolean reprice) {
        long product = product("Tên gốc");
        sale(product, "Tên khi bán", "3", "12000", "3000", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Tên khi bán", "3", "33000")));
        if (rename) {
            db.update("UPDATE products SET name='Tên hiện tại khác lịch sử' WHERE id=?", product);
        }
        if (reprice) {
            db.update("UPDATE products SET sale_price=999999 WHERE id=?", product);
        }
        browser.navigate().refresh();
        element("#top-products");
        assertRanking(List.of(row(1, "Tên khi bán", "3", "33000")));
    }

    @Test
    @DisplayName("TC03: Ngừng bán sản phẩm không làm mất doanh số lịch sử")
    void includesStoppedProductHistory() {
        long product = product("Sản phẩm ngừng bán");
        sale(product, "Tên lịch sử", "2", "10000", "0", TIME);
        db.update("UPDATE products SET status='STOPPED',stopped_at=? WHERE id=?", TIME.plusHours(1), product);
        loginAndFilter();
        assertRanking(List.of(row(1, "Tên lịch sử", "2", "20000")));
    }

    @Test
    @DisplayName("TC03 – AC3: Đổi tên/giá danh mục sau bán không đổi snapshot và số liệu")
    void preservesHistoricalNameQuantityAndRevenue() {
        long product = product("Tên danh mục ban đầu");
        sale(product, "Tên hóa đơn cũ", "2", "10000", "2000", TIME);
        sale(product, "Tên hóa đơn mới nhất", "3", "12000", "3000", TIME.plusHours(1));
        loginAndFilter();
        var expected = List.of(row(1, "Tên hóa đơn mới nhất", "5", "51000"));
        assertRanking(expected);
        db.update("UPDATE products SET name=?,sale_price=?,updated_at=? WHERE id=?",
                "Tên mới KHÔNG dùng cho lịch sử", new BigDecimal("999999"), TIME.plusHours(2), product);
        browser.navigate().refresh();
        element("#top-products");
        assertRanking(expected);
        assertFalse(element("#top-products").getText().contains("KHÔNG dùng"));
    }
}
