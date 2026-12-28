package pos.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pos.config.PosTime;
import pos.config.SecurityConfig;
import pos.dto.ManagerOrders;
import pos.dto.ShiftHistory;
import pos.entity.Account;
import pos.repository.AccountRepository;
import pos.repository.ManagerOrderRepository;
import pos.repository.ShiftHistoryRepository;
import pos.service.CustomUserDetailsService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ManagerOrderController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = UiViewAdvice.class))
@Import({SecurityConfig.class, CustomUserDetailsService.class, PosTime.class})
class ManagerOrderViewTest {
    private static final Timestamp CREATED = Timestamp.from(Instant.parse("2026-12-07T17:00:00Z"));
    private static final ManagerOrders.Row PAID = new ManagerOrders.Row(
            15L, "BH-15", CREATED, "PAID", new BigDecimal("30000.50"), "Thu ngân A", "CA-01");
    private static final ManagerOrders.Row PENDING = new ManagerOrders.Row(
            14L, "BH-14", CREATED, "PENDING", new BigDecimal("20000"), "Thu ngân B", "CA-02");

    @Autowired private MockMvc mvc;
    @MockitoBean private AccountRepository accounts;
    @MockitoBean private ManagerOrderRepository orders;
    @MockitoBean private ShiftHistoryRepository shifts;

    @BeforeEach
    void setup() {
        for (String role : List.of("MANAGER", "CASHIER", "ADMIN")) {
            when(accounts.findByUsername(role)).thenReturn(Optional.of(
                    new Account(7L, role, "unused", "Người dùng", role, "ACTIVE", Set.of())));
        }
        when(shifts.cashiers()).thenReturn(List.of(new ShiftHistory.Choice(1, "Thu ngân A · NV-01"),
                new ShiftHistory.Choice(2, "Thu ngân B · NV-02")));
    }

    @Test
    void quanLyXemDonTuNhieuThuNganMacDinh() throws Exception {
        when(orders.search(argThat(f -> f.getCashierId() == null && f.getStatus().isEmpty()), eq(0), eq(26)))
                .thenReturn(List.of(PAID, PENDING));

        mvc.perform(request("/orders", "MANAGER")).andExpect(status().isOk())
                .andExpect(content().string(containsString("data-page=\"orders\" href=\"/orders\"")))
                .andExpect(content().string(containsString("Tất cả thu ngân")))
                .andExpect(content().string(containsString("/orders/15")))
                .andExpect(content().string(containsString("/orders/14")))
                .andExpect(content().string(containsString("Thu ngân A")))
                .andExpect(content().string(containsString("Thu ngân B")))
                .andExpect(content().string(containsString(">Chờ xác nhận</span>")));
    }

    @Test
    void locKetHopVaGiuBoLocKhiChuyenTrang() throws Exception {
        when(orders.search(argThat(f -> Long.valueOf(1).equals(f.getCashierId()) && f.getStatus().equals("PAID")
                && f.getCode().equals("BH-") && LocalDate.of(2026, 12, 8).equals(f.getFromDate())
                && LocalDate.of(2026, 12, 9).equals(f.getToDate())), eq(25), eq(26))).thenReturn(List.of(PAID));

        mvc.perform(request("/orders", "MANAGER").param("cashierId", "1").param("status", "PAID")
                        .param("code", " BH- ").param("fromDate", "2026-12-08").param("toDate", "2026-12-09")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/orders/15")))
                .andExpect(content().string(not(containsString("/orders/14"))))
                .andExpect(content().string(containsString("page=0&amp;code=BH-&amp;cashierId=1&amp;status=PAID"
                        + "&amp;fromDate=2026-12-08&amp;toDate=2026-12-09")));
    }

    @Test
    void baoTrangThaiRong() throws Exception {
        when(orders.search(any(), eq(0), eq(26))).thenReturn(List.of());
        mvc.perform(request("/orders", "MANAGER")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Không có đơn hàng phù hợp")));
    }

    @Test
    void khoangNgayNguocKhongTruyVanDon() throws Exception {
        mvc.perform(request("/orders", "MANAGER").param("fromDate", "2026-12-09").param("toDate", "2026-12-08"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Ngày kết thúc phải bằng hoặc sau ngày bắt đầu.")));
        verifyNoInteractions(orders);
    }

    @ParameterizedTest
    @CsvSource({"status,UNKNOWN", "cashierId,-1", "page,2147483647", "fromDate,2026-02-30"})
    void tuChoiBoLocKhongHopLe(String field, String value) throws Exception {
        mvc.perform(request("/orders", "MANAGER").param(field, value)).andExpect(status().isBadRequest());
        verifyNoInteractions(orders);
    }

    @Test
    void xemChiTietDongHangDaLuu() throws Exception {
        when(orders.detail(15L)).thenReturn(Optional.of(new ManagerOrders.Detail(PAID,
                new BigDecimal("35000.50"), new BigDecimal("5000"), CREATED, null, null,
                List.of(Map.of("product_name_snapshot", "Sữa tươi", "quantity", new BigDecimal("0.500"),
                        "unit_code_snapshot", "KG", "unit_price", new BigDecimal("70001"),
                        "line_total", new BigDecimal("30000.50"))))));

        mvc.perform(request("/orders/15", "MANAGER")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Đơn hàng BH-15")))
                .andExpect(content().string(containsString("Sữa tươi")))
                .andExpect(content().string(containsString("0.5 KG")))
                .andExpect(content().string(containsString("30.000,50")))
                .andExpect(content().string(not(containsString("action=\"/sales/"))));
    }

    @Test
    void donKhongTonTaiTra404() throws Exception {
        mvc.perform(request("/orders/99", "MANAGER")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @CsvSource({"/orders,CASHIER", "/orders/15,CASHIER", "/orders,ADMIN", "/orders/15,ADMIN"})
    void tuChoiVaiTroKhongPhaiQuanLy(String path, String role) throws Exception {
        mvc.perform(request(path, role)).andExpect(status().isForbidden());
        verifyNoInteractions(orders);
    }

    @Test
    void chuaDangNhapDuocChuyenVeDangNhap() throws Exception {
        mvc.perform(get("/orders")).andExpect(redirectedUrlPattern("**/login"));
        verifyNoInteractions(orders);
    }

    private MockHttpServletRequestBuilder request(String path, String role) {
        return get(path).with(user(role).roles(role))
                .flashAttr("uiDisplayName", "Người dùng").flashAttr("uiInitials", "ND");
    }
}
