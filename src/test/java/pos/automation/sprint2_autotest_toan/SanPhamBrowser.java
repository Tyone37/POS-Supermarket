package pos.automation.sprint2_autotest_toan;

import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.openqa.selenium.By;
import pos.dto.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * SCRUM-29/30 trên Chrome: sửa form sản phẩm, kiểm tra validation và đổi trạng thái.
 * Fixture SP40 có tồn 10, đang giữ 2, hai nhóm và hai đơn vị. Mọi ghi chỉ vào fixture.
 * 36 ca: SCRUM-29 cập nhật sản phẩm (18), SCRUM-30 trạng thái sản phẩm (18).
 */
class SanPhamBrowser extends Sprint2Browser {
    private Map<String, Object> product;

    @BeforeEach
    void catalog() {
        product = new java.util.concurrent.ConcurrentHashMap<>(Map.ofEntries(
                Map.entry("id", 40L), Map.entry("code", "SP40"), Map.entry("barcode", "001234"),
                Map.entry("name", "Sữa tươi"), Map.entry("unit_id", 1L), Map.entry("category_id", 2L),
                Map.entry("unit_name", "Cái"), Map.entry("category_name", "Đồ uống"),
                Map.entry("sale_price", money("20000")), Map.entry("stock_quantity", money("10")),
                Map.entry("reserved_quantity", money("2")), Map.entry("status", "ACTIVE"),
                Map.entry("updated_at", TIME), Map.entry("image_url", "")));
        when(db.product(40L, false)).thenAnswer(call -> Optional.of(Map.copyOf(product)));
        when(db.product(40L, true)).thenAnswer(call -> Optional.of(Map.copyOf(product)));
        var other = new HashMap<>(product); other.putAll(Map.of("id", 41L, "code", "SP41", "barcode", "009999", "name", "Nước", "status", "STOPPED"));
        when(db.products(null)).thenReturn(List.of(product, other));
        when(db.categories()).thenReturn(List.of(Map.of("id", 2L, "name", "Đồ uống"),
                Map.of("id", 3L, "name", "Thực phẩm")));
        when(db.units()).thenReturn(List.of(Map.of("id", 1L, "name", "Cái", "quantity_scale", 0),
                Map.of("id", 4L, "name", "Kg", "quantity_scale", 3)));
        doAnswer(call -> {
            product.put("barcode", call.getArgument(1));
            product.put("name", call.getArgument(2));
            product.put("category_id", call.getArgument(3));
            product.put("unit_id", call.getArgument(4));
            product.put("sale_price", call.getArgument(5));
            product.put("stock_quantity", call.getArgument(6));
            product.put("updated_at", call.getArgument(8));
            return null;
        }).when(db).updateProduct(eq(40L), anyString(), anyString(), anyLong(), anyLong(), any(), any(), any(), any());
        doAnswer(call -> {
            product.put("status", call.getArgument(1));
            product.put("updated_at", call.getArgument(2));
            return null;
        }).when(db).changeProductStatus(eq(40L), anyString(), any());
    }

    // SCRUM-29 · Lưu dữ liệu hợp lệ (8 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-29 lưu {0} = {1}")
    @CsvSource({
            "name,Sữa ít đường",
            "barcode,000777",
            "price,25000",
            "price,1",
            "stock,2",
            "stock,15",
            "categoryId,3",
            "unitId,4"
    })
    void suaVaMoLaiForm(String field, String value) {
        login("manager");
        open("/products/40/edit");
        if (field.endsWith("Id")) choose("#" + field, value);
        else fill("#" + field, value);
        click("main form button[type=submit]");
        contains("main", "Đã cập nhật sản phẩm");
        open("/products/40/edit");
        String shown = browser.findElement(By.id(field)).getDomProperty("value");
        assertEquals(value, field.equals("price") ? shown.replace(".", "") : shown);
    }

    // SCRUM-29 · Từ chối dữ liệu không hợp lệ (10 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-29 chặn {0} = {1}")
    @CsvSource({
            "price,0",
            "price,-1",
            "price,''",
            "name,''",
            "barcode,''",
            "barcode,009999",
            "barcode,SP41",
            "stock,1",
            "stock,2.125",
            "imageUrl,http://example.test/a.png"
    })
    void khongLuuDuLieuSai(String field, String value) {
        login("manager");
        open("/products/40/edit");
        fill("#" + field, value);
        click("main form button[type=submit]");
        assertTrue(browser.getCurrentUrl().matches(".*/products/40(?:/edit)?$"));
        verify(db, never()).updateProduct(anyLong(), anyString(), anyString(), anyLong(), anyLong(),
                any(), any(), any(), any());
    }

    // SCRUM-30 · Đổi trạng thái trên danh mục (4 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-30 {0} và thao tác {1}")
    @CsvSource({
            "ACTIVE,STOPPED",
            "STOPPED,ACTIVE",
            "ACTIVE,ACTIVE",
            "STOPPED,STOPPED"
    })
    void doiTrangThaiTuDanhMuc(String initial, String expected) {
        product.put("status", initial);
        login("manager");
        if (!initial.equals(expected)) click(".product-status-form[action$='/40/status'] button");
        else open("/products");
        contains("tr[data-filter-value='" + expected + "']:has(form[action$='/40/status'])", expected.equals("ACTIVE") ? "Đang bán" : "Ngừng bán");
        verify(db, times(initial.equals(expected) ? 0 : 1)).changeProductStatus(eq(40L), eq(expected), any());
    }

    // SCRUM-30 · Lọc trạng thái trên danh mục (6 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-30 lọc trạng thái {0} với sản phẩm {1}")
    @CsvSource({
            "ACTIVE,ACTIVE,true",
            "ACTIVE,STOPPED,false",
            "STOPPED,STOPPED,true",
            "STOPPED,ACTIVE,false",
            "'',ACTIVE,true",
            "'',STOPPED,true"
    })
    void locTrangThaiTrenDanhMuc(String filter, String state, boolean visible) {
        product.put("status", state);
        login("manager");
        choose("#product-status", filter);
        assertEquals(visible, browser.findElement(By.cssSelector("tr:has(form[action$='/40/status'])")).isDisplayed());
    }

    // SCRUM-30 · Quyền truy cập danh mục (4 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-30 phiên {0} truy cập danh mục {1}")
    @CsvSource({
            "cashier,/products",
            "cashier,/products/40/edit",
            "admin,/products",
            "admin,/products/40/edit"
    })
    void chiQuanLyDuocMoTrangQuanLySanPham(String username, String path) {
        login(username);
        open(path);
        assertTrue(browser.getPageSource().contains("403") || browser.getPageSource().contains("Forbidden"));
    }

    // SCRUM-30 · Tìm lại hàng sau khi đổi trạng thái (4 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-30 trạng thái mới {0}, tìm {1}")
    @CsvSource({
            "STOPPED,Sữa",
            "STOPPED,SP40",
            "ACTIVE,Sữa",
            "ACTIVE,SP40"
    })
    void taiLaiVaTimSauChuyenTrangThai(String expected, String query) {
        product.put("status", expected.equals("ACTIVE") ? "STOPPED" : "ACTIVE");
        login("manager");
        click(".product-status-form[action$='/40/status'] button");
        contains("main", expected.equals("ACTIVE") ? "Đã kích hoạt sản phẩm." : "Đã ngừng bán sản phẩm.");
        fill(".filters input[name=q]", query);
        click(".filters button[type=submit]");
        wait.until(driver -> java.net.URI.create(driver.getCurrentUrl()).getRawQuery() != null);
        contains("tr[data-filter-value='" + expected + "']:has(form[action$='/40/status'])", "SP40");
        assertEquals(expected, product.get("status"));
    }
}
