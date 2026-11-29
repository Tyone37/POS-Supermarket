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
 * SCRUM-51: chặn thanh toán, thay đổi giỏ và thao tác bán dùng lại ca đã đóng.
 * Dữ liệu: đơn 10 thuộc ca 20 của cashier, ca CLOSED, giỏ gửi từ tab cũ.
 * Kiểm tra redirect/lỗi và xác minh không trừ tồn, không ghi hóa đơn hoặc cập nhật giỏ.
 */
class KhoaGiaoDich extends Sprint2Mvc {
    private MockMvc http;
    private Map<String, Object> order;

    @BeforeEach
    void prepareClosedShift() {
        cashier();
        var closed = shift("CLOSED", "500000");
        when(db.latestShift(EMPLOYEE)).thenReturn(Optional.of(closed));
        when(db.shift(SHIFT)).thenReturn(Optional.of(closed));
        order = new HashMap<>(Map.of("id", 10L, "shift_id", SHIFT, "status", "DRAFT"));
        when(db.order(10L, true)).thenReturn(Optional.of(order));
        http = mvc(pos());
    }

    @ParameterizedTest
    @CsvSource({"DRAFT,CASH", "DRAFT,BANK_TRANSFER", "PENDING,CASH", "PENDING,BANK_TRANSFER",
            "PAID,CASH", "PAID,BANK_TRANSFER", "CANCELLED,CASH", "CANCELLED,BANK_TRANSFER"})
    void khongThanhToanDonThuocCaDong(String state, String method) throws Exception {
        order.put("status", state);
        http.perform(as(post(ORDER + "/pay").param("method", method).param("received", "50000")
                        .param("requestKey", "payment-12345").param("reference", "REF-1")
                        .param("verified", "true"), "CASHIER"))
                .andExpect(status().isBadRequest()).andExpect(view().name("pos/error"))
                .andExpect(model().attribute("error", org.hamcrest.Matchers.containsString("Ca đã kết thúc")));
        verify(db, never()).paymentByKey(anyString());
        verify(db, never()).items(anyLong());
        verify(db, never()).deductStock(anyLong(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"items", "quantity", "remove", "cancel", "fail"})
    void yeuCauGhiTuTabCuKhongDuocChapNhan(String action) throws Exception {
        http.perform(as(post(ORDER + "/" + action).param("itemId", "30").param("quantity", "2")
                        .param("code", "SP40").param("confirmed", "true").param("method", "BANK_TRANSFER")
                        .param("requestKey", "failure-12345"), "CASHIER"))
                .andExpect(status().isBadRequest())
                .andExpect(model().attribute("error", org.hamcrest.Matchers.containsString("Ca đã kết thúc")));
        verify(db, never()).items(anyLong());
        verify(db, never()).totals(anyLong(), any(), any(), any());
        verify(db, never()).removeItem(anyLong());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/sales", "/sales/10", "/sales/10/checkout"})
    void quayVeMoCaKhiTruyCapManBan(String path) throws Exception {
        http.perform(as(get(path), "CASHIER")).andExpect(redirectedUrl("/shifts"));
        verify(db, never()).items(anyLong());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void khongTaoDonHoacTraDonLapTrenCaDong(boolean replay) throws Exception {
        if (replay) when(db.orderByKey("new-order-123")).thenReturn(Optional.of(order));
        http.perform(as(post("/sales").param("requestKey", "new-order-123"), "CASHIER"))
                .andExpect(status().isBadRequest());
        verify(db, never()).createOrder(anyLong(), anyString(), anyString(), any());
    }
}
