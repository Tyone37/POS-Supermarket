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

import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.test.web.servlet.MvcResult;

/**
 * SCRUM-29/30, SCRUM-37 và SCRUM-42: đặc tả hồi quy cho sáu ca FAIL của Toàn.
 * Dữ liệu: đơn nháp 10; một hoặc ba dòng giá 5.000đ; ca OPEN; tồn mới từ phiên Quản lý
 * được giả lập ở repository, với lượng đang giữ bằng 0.
 * Chạy riêng bằng -Dtest=TonKhoHoiQuy -Dpos.sprint2.knownBugs=true.
 * Suite này dự kiến đỏ cho đến khi các hành vi mong đợi được triển khai.
 */
@EnabledIfSystemProperty(named = "pos.sprint2.knownBugs", matches = "true")
class TonKhoHoiQuy extends Sprint2Mvc {
    private MockMvc http;
    private Map<String, Object> order;

    @BeforeEach
    void prepareDraft() {
        cashier();
        when(db.shift(SHIFT)).thenReturn(Optional.of(shift("OPEN", "500000")));
        order = new HashMap<>(Map.of("id", 10L, "shift_id", SHIFT, "status", "DRAFT",
                "order_no", "DH-TEST", "total_amount", money("50000")));
        when(db.order(10L, true)).thenReturn(Optional.of(order));
        http = mvc(pos());
    }

    @Test
    @DisplayName("TOAN-29-16: bấm giảm đưa giỏ về tồn khả dụng")
    void giamTuMuoiVeNam() throws Exception {
        when(db.items(10L)).thenReturn(List.of(line(30L, PRODUCT, "10")));
        stock(PRODUCT, "Bánh thử 1", "ACTIVE", "5");
        http.perform(quantity("9")).andExpect(redirectedUrl(ORDER));
        verify(db).updateItemPromotion(eq(30L), argThat((java.math.BigDecimal n) -> n.compareTo(money("5")) == 0),
                any(), argThat((java.math.BigDecimal n) -> n.compareTo(money("25000")) == 0), any(), any(), any());
    }

    @Test
    @DisplayName("TOAN-29-18: hết hàng phải hỏi trước khi xóa dòng")
    void hetTonCanXacNhanXoa() throws Exception {
        when(db.items(10L)).thenReturn(List.of(line(30L, PRODUCT, "2")));
        stock(PRODUCT, "Bánh thử 1", "ACTIVE", "0");
        var result = http.perform(quantity("1")).andReturn();
        verify(db, never()).removeItem(30L);
        assertTrue(result.getResponse().getStatus() < 400, "Yêu cầu giảm phải mở xác nhận xóa");
        assertTrue(responseText(result).contains("xóa"), "Phải yêu cầu xác nhận xóa dòng");
    }

    @Test
    @DisplayName("TOAN-29-19: không mở trang thanh toán nếu còn thiếu tồn")
    void chanCheckoutKhiThieuMotDong() throws Exception {
        when(db.items(10L)).thenReturn(List.of(line(30L, PRODUCT, "10")));
        stock(PRODUCT, "Bánh thử 1", "ACTIVE", "5");
        var result = checkout();
        assertNotEquals("pos/checkout", result.getModelAndView().getViewName());
        assertTrue(responseText(result).contains("Bánh thử 1"));
        verify(db, never()).deductStock(anyLong(), any(), any());
    }

    @Test
    @DisplayName("TOAN-29-20: kiểm tra tất cả các dòng trước khi thanh toán")
    void thongBaoCaHaiDongThieuTon() throws Exception {
        when(db.items(10L)).thenReturn(List.of(line(30L, 40L, "2"),
                line(31L, 41L, "6"), line(32L, 42L, "1")));
        stock(40L, "P1 đủ hàng", "ACTIVE", "10");
        stock(41L, "P2 thiếu hàng", "ACTIVE", "2");
        stock(42L, "P3 hết hàng", "ACTIVE", "0");
        var result = checkout();
        assertNotEquals("pos/checkout", result.getModelAndView().getViewName());
        String feedback = responseText(result);
        assertTrue(feedback.contains("P2 thiếu hàng"));
        assertTrue(feedback.contains("P3 hết hàng"));
    }

    @Test
    @DisplayName("TOAN-29-21: mở lại thanh toán bằng tổng mới sau khi chỉnh giỏ")
    void moCheckoutSauChinhGio() throws Exception {
        when(db.items(10L)).thenReturn(List.of(line(30L, PRODUCT, "10")));
        stock(PRODUCT, "Bánh thử 1", "ACTIVE", "5");
        doAnswer(call -> {
            when(db.items(10L)).thenReturn(List.of(line(30L, PRODUCT, call.getArgument(1).toString())));
            return null;
        }).when(db).updateItemPromotion(eq(30L), any(), any(), any(), any(), any(), any());
        doAnswer(call -> {
            order.put("total_amount", call.getArgument(3));
            return null;
        }).when(db).totals(eq(10L), any(), any(), any());

        var old = checkout();
        assertNotEquals("pos/checkout", old.getModelAndView().getViewName());
        http.perform(quantity("9")).andExpect(redirectedUrl(ORDER));
        var current = checkout();
        assertEquals("pos/checkout", current.getModelAndView().getViewName());
        var displayedOrder = (Map<?, ?>) current.getModelAndView().getModel().get("order");
        assertEquals(0, money("25000").compareTo((java.math.BigDecimal) displayedOrder.get("total_amount")));
    }

    @Test
    @DisplayName("TOAN-30-15: bấm giảm trên sản phẩm ngừng bán báo đúng nguyên nhân")
    void baoNgungBanTruocKhiBaoThieuTon() throws Exception {
        when(db.items(10L)).thenReturn(List.of(line(30L, PRODUCT, "4")));
        stock(PRODUCT, "Bánh thử 1", "STOPPED", "0");
        http.perform(quantity("3")).andExpect(status().isBadRequest())
                .andExpect(model().attribute("error", org.hamcrest.Matchers.containsString("ngừng bán")));
        verify(db, never()).updateItemPromotion(anyLong(), any(), any(), any(), any(), any(), any());
    }

    private MockHttpServletRequestBuilder quantity(String amount) {
        return as(post(ORDER + "/quantity").param("itemId", "30").param("quantity", amount), "CASHIER");
    }

    private MvcResult checkout() throws Exception {
        return http.perform(as(get(ORDER + "/checkout"), "CASHIER")).andReturn();
    }

    private String responseText(MvcResult result) throws Exception {
        var view = result.getModelAndView();
        return (view == null ? "" : view.getModel().getOrDefault("error", "") + " "
                + view.getModel().getOrDefault("message", "")) + " "
                + result.getFlashMap() + " " + result.getResponse().getContentAsString();
    }

    private Map<String, Object> line(long id, long product, String amount) {
        return Map.of("id", id, "product_id", product, "quantity", money(amount), "unit_price", money("5000"),
                "discount_amount", money("0"), "line_total", money(amount).multiply(money("5000")));
    }

    private void stock(long product, String name, String status, String amount) {
        var row = Map.<String, Object>of("id", product, "name", name, "status", status,
                "stock_quantity", money(amount), "reserved_quantity", money("0"), "quantity_scale", 0);
        when(db.product(product, true)).thenReturn(Optional.of(row));
        when(db.product(product, false)).thenReturn(Optional.of(row));
    }
}
