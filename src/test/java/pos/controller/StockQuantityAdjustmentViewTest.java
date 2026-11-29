package pos.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pos.config.PosTime;
import pos.config.SecurityConfig;
import pos.config.TransferSettings;
import pos.dto.QuantityUpdate;
import pos.entity.Account;
import pos.repository.AccountRepository;
import pos.service.*;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = PosController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE, classes = UiViewAdvice.class))
@Import({SecurityConfig.class, CustomUserDetailsService.class, PosTime.class, TransferSettings.class})
class StockQuantityAdjustmentViewTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private AccountRepository accounts;
    @MockitoBean private SaleService sales;
    @MockitoBean private CatalogService catalog;
    @MockitoBean private ShiftService shifts;
    @MockitoBean private AccountAdminService accountAdmin;

    @BeforeEach void setup() {
        when(accounts.findByUsername("cashier")).thenReturn(Optional.of(
                new Account(1L, "cashier", "unused", "Thu ngân", "CASHIER", "ACTIVE", Set.of())));
        when(sales.view("cashier", 10)).thenReturn(Map.of("status", "DRAFT", "shift_open", true));
        when(sales.items("cashier", 10)).thenReturn(List.of(Map.of("id", 30L, "product_name_snapshot", "P1")));
    }
    @Test void adjustedQuantityRedirectsToCartWithServerNotice() throws Exception {
        when(sales.quantity("cashier", 10, 30, "9", false)).thenReturn(
                new QuantityUpdate(new BigDecimal("5"), "Tồn thay đổi: 10 xuống 5", false));
        mvc.perform(post("/sales/10/quantity").with(user("cashier").roles("CASHIER")).with(csrf())
                        .param("itemId", "30").param("quantity", "9"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/sales/10"))
                .andExpect(flash().attribute("message", "Tồn thay đổi: 10 xuống 5"));
    }
    @Test void soldOutRedirectsToRemovalConfirmation() throws Exception {
        when(sales.quantity("cashier", 10, 30, "1", false)).thenReturn(
                new QuantityUpdate(new BigDecimal("2"), "Hết hàng", true));
        mvc.perform(post("/sales/10/quantity").with(user("cashier").roles("CASHIER")).with(csrf())
                        .param("itemId", "30").param("quantity", "1"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/sales/10/remove/30?stockChanged=true"));
    }
    @Test void outOfStockExplanationSurvivesRepeatedGetAfterAjaxRedirect() throws Exception {
        for (int i = 0; i < 2; i++) {
            mvc.perform(get("/sales/10/remove/30?stockChanged=true").with(user("cashier").roles("CASHIER")))
                    .andExpect(status().isOk()).andExpect(content().string(containsString("hết hàng")))
                    .andExpect(content().string(containsString("Hủy bỏ / Quay lại")))
                    .andExpect(content().string(containsString("name=\"confirmed\" value=\"true\"")));
        }
        verify(sales, never()).quantity(any(), anyLong(), anyLong(), any(), anyBoolean());
    }
    @Test void confirmingRemovalPostsZeroWithConfirmation() throws Exception {
        mvc.perform(post("/sales/10/remove").with(user("cashier").roles("CASHIER")).with(csrf())
                        .param("itemId", "30").param("confirmed", "true"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/sales/10"));
        verify(sales).quantity("cashier", 10, 30, "0", true);
    }
    @Test void ordinaryUpdateNeedsNoWarning() throws Exception {
        when(sales.quantity("cashier", 10, 30, "4", false)).thenReturn(new QuantityUpdate(new BigDecimal("4"), null, false));
        mvc.perform(post("/sales/10/quantity").with(user("cashier").roles("CASHIER")).with(csrf())
                        .param("itemId", "30").param("quantity", "4"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeCount(0));
    }
    @Test void managerCannotChangeCashierCartThroughQuantityEndpoint() throws Exception {
        when(accounts.findByUsername("manager")).thenReturn(Optional.of(
                new Account(2L, "manager", "unused", "Quản lý", "MANAGER", "ACTIVE", Set.of())));
        mvc.perform(post("/sales/10/quantity").with(user("manager").roles("MANAGER")).with(csrf())
                        .param("itemId", "30").param("quantity", "9")).andExpect(status().isForbidden());
        verify(sales, never()).quantity(any(), anyLong(), anyLong(), any(), anyBoolean());
    }
    @Test void csrfIsStillRequired() throws Exception {
        mvc.perform(post("/sales/10/quantity").with(user("cashier").roles("CASHIER"))
                        .param("itemId", "30").param("quantity", "9")).andExpect(status().isForbidden());
        verify(sales, never()).quantity(any(), anyLong(), anyLong(), any(), anyBoolean());
    }
}
