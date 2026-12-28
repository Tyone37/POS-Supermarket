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

/** AC3: Select the latest eligible invoice snapshot and show its stored name. */
class ProductHistorySnapshotTest extends TopProductsSupport {
    @ParameterizedTest(name = "TC03: Hiển thị nguyên văn tên lịch sử {0}")
    @ValueSource(strings = {"Sữa tươi tiếng Việt có dấu", "Bánh <b>đặc biệt</b>", "Trà & cà phê 'cao cấp'"})
    void displaysHistoricalNamesAsPlainText(String name) {
        long product = product("Tên danh mục khác");
        sale(product, name, "2", "10000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, name, "2", "20000")));
        assertEquals(0, browser.findElements(By.cssSelector("#top-products td[data-label='Sản phẩm'] b")).size());
    }

    @Test
    @DisplayName("TC03: Cùng thời điểm phát hành chọn tên của hóa đơn có ID mới nhất")
    void selectsLatestInvoiceIdWhenIssueTimesTie() {
        long product = product("Tên danh mục");
        sale(product, "Snapshot thứ nhất", "2", "10000", "0", TIME);
        sale(product, "Snapshot thứ hai", "3", "10000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Snapshot thứ hai", "5", "50000")));
    }

    @Test
    @DisplayName("TC03: Hóa đơn VOID mới nhất không thay snapshot hợp lệ cũ")
    void ignoresNewerVoidedSnapshot() {
        long product = product("Tên danh mục");
        sale(product, "Tên hợp lệ", "2", "10000", "0", TIME);
        long invalid = sale(product, "Tên VOID", "3", "10000", "0", TIME.plusMinutes(1));
        db.update("UPDATE invoices SET status='VOID' WHERE id=?", invalid);
        loginAndFilter();
        assertRanking(List.of(row(1, "Tên hợp lệ", "2", "20000")));
    }

    @Test
    @DisplayName("TC03: Snapshot mới nhất theo giờ phát hành, không theo thứ tự chèn dữ liệu")
    void selectsLatestIssueTimeEvenWhenInsertedFirst() {
        long product = product("Tên danh mục");
        sale(product, "Phát hành muộn hơn", "2", "10000", "0", TIME.plusHours(1));
        sale(product, "Chèn sau nhưng phát hành sớm", "3", "10000", "0", TIME);
        loginAndFilter();
        assertRanking(List.of(row(1, "Phát hành muộn hơn", "5", "50000")));
    }

    @Test
    @DisplayName("TC03: Snapshot mới nhất NGOÀI kỳ không thay tên snapshot TRONG kỳ")
    void usesLatestSnapshotOnlyWithinSelectedPeriod() {
        long product = product("Tên danh mục");
        sale(product, "Tên trong kỳ", "2", "10000", "0", TIME);
        sale(product, "Tên sau kỳ", "9", "99999", "0", TIME.plusDays(1));
        loginAndFilter();
        assertRanking(List.of(row(1, "Tên trong kỳ", "2", "20000")));
    }
}
