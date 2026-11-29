package pos.automation.sprint2_autotest_toan;

import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pos.controller.*;
import pos.dto.*;
import pos.entity.Account;
import pos.repository.*;
import pos.service.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * SCRUM-29: mở form, lưu cập nhật và chặn dữ liệu lỗi qua HTTP.
 * Dữ liệu thử: Quản lý, SP40 có tồn 10, giữ 2, hai nhóm hàng, hai đơn vị.
 * Kỳ vọng: bản ghi nhận đúng dữ liệu chuẩn hóa hoặc không phát sinh ghi.
 */
class CapNhatSanPham extends Sprint2Mvc {
    MockMvc http;

    @BeforeEach
    void prepareProduct() {
        http = mvc(new ProductEditController(new CatalogService(db)));
        var actor = Optional.of(Map.<String, Object>of("id", 2L, "status", "ACTIVE", "role_code", "MANAGER"));
        when(db.account("manager", true)).thenReturn(actor);
        when(db.account("manager", false)).thenReturn(actor);
        var product = new HashMap<String, Object>(Map.of(
                "id", PRODUCT, "code", "SP40", "barcode", "001234", "name", "Sữa",
                "unit_id", 1L, "category_id", 2L, "stock_quantity", money("10"),
                "reserved_quantity", money("2"), "updated_at", TIME));
        product.put("sale_price", money("20000"));
        when(db.product(PRODUCT, true)).thenReturn(Optional.of(product));
        when(db.product(PRODUCT, false)).thenReturn(Optional.of(product));
        when(db.categories()).thenReturn(List.of(Map.of("id", 2L), Map.of("id", 3L)));
        when(db.units()).thenReturn(List.of(Map.of("id", 1L, "quantity_scale", 0),
                Map.of("id", 4L, "quantity_scale", 3)));
        when(db.products(null)).thenReturn(List.of(product,
                Map.of("id", 41L, "code", "SP41", "barcode", "009999", "status", "STOPPED")));
    }

    @Test
    void moFormNapGiaVaPhienBanDaLuu() throws Exception {
        var model = http.perform(as(get("/products/40/edit"), "MANAGER"))
                .andExpect(status().isOk()).andExpect(view().name("pos/product-edit"))
                .andReturn().getModelAndView().getModel();
        var form = (ProductEditForm) model.get("form");
        assertEquals("001234", form.getBarcode());
        assertEquals("20000", form.getPrice());
        assertEquals(OPENED.toString(), form.getExpectedUpdatedAt());
    }

    @ParameterizedTest
    @CsvSource({"001234,Tên mới,2,1,25000,15", "000007,Sữa,2,1,20000,10",
            "001234,Sữa,3,1,20000,10", "001234,Sữa,2,1,20000,2",
            "001234,Sữa,2,4,20000,2.125"})
    void luuGiaTriHopLe(String barcode, String name, long category, long unit, String price, String stock)
            throws Exception {
        http.perform(update(Map.of("barcode", barcode, "name", name, "categoryId", "" + category,
                        "unitId", "" + unit, "price", price, "stock", stock)))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/products"));
        verify(db).updateProduct(eq(PRODUCT), eq(barcode), eq(name), eq(category), eq(unit),
                argThat(n -> n.compareTo(money(price)) == 0), argThat(n -> n.compareTo(money(stock)) == 0),
                isNull(), any());
    }

    @ParameterizedTest
    @CsvSource({"price,0", "price,-1", "price,abc", "name,''", "barcode,''",
            "barcode,009999", "barcode,SP41", "stock,1", "stock,2.125",
            "categoryId,99", "unitId,99", "expectedUpdatedAt,2025-01-01T00:00:00Z"})
    void duLieuSaiKhongDuocGhi(String field, String value) throws Exception {
        http.perform(update(Map.of(field, value))).andExpect(status().isBadRequest())
                .andExpect(view().name("pos/product-edit"));
        verify(db, never()).updateProduct(anyLong(), anyString(), anyString(), anyLong(), anyLong(),
                any(), any(), any(), any());
    }

    private MockHttpServletRequestBuilder update(Map<String, String> changes) {
        var fields = new HashMap<>(Map.of("barcode", "001234", "name", "Sữa", "categoryId", "2",
                "unitId", "1", "price", "20000", "stock", "10", "expectedUpdatedAt", OPENED.toString()));
        fields.putAll(changes);
        var request = as(post("/products/40"), "MANAGER");
        fields.forEach(request::param);
        return request;
    }
}
