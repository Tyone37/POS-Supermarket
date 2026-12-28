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
 * SCRUM-30: kiểm tra chuyển trạng thái, yêu cầu lặp, form cũ và quét ở quầy.
 * Dữ liệu: SP40, barcode 001234, thời điểm cập nhật cố định, ca mở và đơn nháp.
 * Quét được mô phỏng bằng POST mã vạch hoặc SKU vào endpoint bán hàng.
 */
class TrangThaiSanPham extends Sprint2Mvc {
    @BeforeEach
    void prepareManager() {
        when(db.account("manager", true)).thenReturn(Optional.of(
                Map.of("id", 2L, "status", "ACTIVE", "role_code", "MANAGER")));
    }

    @ParameterizedTest
    @CsvSource({"ACTIVE,STOPPED", "STOPPED,ACTIVE", "ACTIVE,ACTIVE", "STOPPED,STOPPED"})
    void xuLyYeuCauDoiTrangThai(String current, String target) throws Exception {
        product(current, "10");
        mvc(new ProductEditController(new CatalogService(db))).perform(change(PRODUCT, target, OPENED.toString()))
                .andExpect(redirectedUrl("/products"));
        verify(db, times(current.equals(target) ? 0 : 1)).changeProductStatus(eq(PRODUCT), eq(target), any());
    }

    @ParameterizedTest
    @CsvSource({"40,UNKNOWN,2026-11-25T01:00:00Z", "40,STOPPED,2024-01-01T00:00:00Z",
            "40,STOPPED,broken", "40,STOPPED,''", "0,STOPPED,2026-11-25T01:00:00Z",
            "999,STOPPED,2026-11-25T01:00:00Z"})
    void tuChoiYeuCauSai(long id, String target, String revision) throws Exception {
        product("ACTIVE", "10");
        mvc(new ProductEditController(new CatalogService(db))).perform(change(id, target, revision))
                .andExpect(status().isBadRequest());
        verify(db, never()).changeProductStatus(anyLong(), anyString(), any());
    }

    @ParameterizedTest
    @CsvSource({"STOPPED,001234,10,400", "STOPPED,SP40,10,400", "STOPPED,001234,0,400",
            "STOPPED,SP40,0,400", "ACTIVE,001234,10,302", "ACTIVE,SP40,10,302",
            "ACTIVE,001234,0,400", "ACTIVE,SP40,0,400"})
    void quetKiemTraLaiTrangThaiVaTon(String state, String code, String stock, int expected) throws Exception {
        cashier();
        var product = product(state, stock);
        when(db.productsByCode(code)).thenReturn(List.of(product));
        when(db.order(10, true)).thenReturn(Optional.of(Map.of("id", 10L, "shift_id", SHIFT, "status", "DRAFT")));
        when(db.shift(SHIFT)).thenReturn(Optional.of(shift("OPEN", "500000")));
        var result = mvc(pos()).perform(as(post(ORDER + "/items").param("code", code), "CASHIER"))
                .andExpect(status().is(expected));
        if (expected == 302) {
            result.andExpect(redirectedUrl(ORDER));
            verify(db).createItem(eq(10L), eq(product), eq(java.math.BigDecimal.ONE), any(), any(), isNull(), isNull(), isNull());
        } else {
            result.andExpect(model().attribute("error", org.hamcrest.Matchers.containsString(
                    state.equals("STOPPED") ? "đã ngừng bán" : "Tồn kho khả dụng")));
            verify(db, never()).totals(anyLong(), any(), any(), any());
        }
    }

    private Map<String, Object> product(String state, String stock) {
        var product = Map.<String, Object>of("id", PRODUCT, "name", "Bánh thử 1", "status", state,
                "stock_quantity", money(stock), "reserved_quantity", money("0"),
                "sale_price", money("5000"), "updated_at", TIME);
        when(db.product(PRODUCT, true)).thenReturn(Optional.of(product));
        return product;
    }

    private MockHttpServletRequestBuilder change(long id, String target, String revision) {
        return as(post("/products/{id}/status", id).param("status", target)
                .param("expectedUpdatedAt", revision), "MANAGER");
    }
}
