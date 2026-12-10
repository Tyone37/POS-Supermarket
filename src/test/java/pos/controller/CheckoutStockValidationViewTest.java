package pos.controller;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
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
import pos.dto.CheckoutIssue;
import pos.dto.Forms;
import pos.entity.Account;
import pos.exception.BusinessException;
import pos.repository.AccountRepository;
import pos.service.*;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = PosController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE, classes = UiViewAdvice.class))
@Import({SecurityConfig.class, CustomUserDetailsService.class, PosTime.class, TransferSettings.class})
class CheckoutStockValidationViewTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private AccountRepository accounts;
    @MockitoBean private SaleService sales;
    @MockitoBean private CatalogService catalog;
    @MockitoBean private ShiftService shifts;
    @MockitoBean private AccountAdminService accountAdmin;
    private Map<String, Object> order;

    @BeforeEach void setup() {
        when(accounts.findByUsername("cashier")).thenReturn(Optional.of(
                new Account(1L, "cashier", "unused", "Thu ngân", "CASHIER", "ACTIVE", Set.of())));
        order = new HashMap<>(Map.of("id", 10L, "order_no", "DH10", "status", "DRAFT", "shift_open", true,
                "discount_mode", "NONE", "subtotal_amount", new BigDecimal("50000"), "discount_amount", BigDecimal.ZERO,
                "total_amount", new BigDecimal("50000")));
        when(sales.view("cashier", 10)).thenAnswer(a -> order);
        when(sales.items("cashier", 10)).thenReturn(List.of(line()));
    }
    private Map<String, Object> line() {
        var line = new HashMap<String, Object>();
        line.put("id", 30L); line.put("product_name_snapshot", "P1"); line.put("quantity", BigDecimal.TEN);
        line.put("quantity_scale", 0); line.put("unit_code_snapshot", "CAI"); line.put("unit_price", new BigDecimal("5000"));
        line.put("discount_amount", BigDecimal.ZERO); line.put("line_total", new BigDecimal("50000"));
        line.put("promotion_id", null); line.put("promotion_code_snapshot", null); line.put("promotion_name_snapshot", null);
        return line;
    }
    private List<CheckoutIssue> issues() {
        return List.of(new CheckoutIssue(31L, "P2", new BigDecimal("6"), new BigDecimal("2"), "Tồn kho khả dụng không đủ."),
                new CheckoutIssue(32L, "P3", BigDecimal.ONE, BigDecimal.ZERO, "Tồn kho khả dụng không đủ."));
    }
    @Test void shortageRedirectsToCartAndIncludesEveryIssue() throws Exception {
        var issues = issues(); when(sales.checkoutIssues("cashier", 10)).thenReturn(issues);
        mvc.perform(get("/sales/10/checkout").with(user("cashier").roles("CASHIER")))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/sales/10"))
                .andExpect(flash().attribute("checkoutIssues", issues));
        verify(sales, never()).payments(anyString(), anyLong());
        verify(sales, never()).pay(anyString(), anyLong(), any());
    }
    @Test void redirectedCartShowsP2P3RequestedAndAvailableQuantities() throws Exception {
        mvc.perform(get("/sales/10").with(user("cashier").roles("CASHIER")).flashAttr("checkoutIssues", issues()))
                .andExpect(status().isOk()).andExpect(view().name("pos/sale"))
                .andExpect(content().string(containsString("Chưa thể thanh toán")))
                .andExpect(content().string(containsString("P2"))).andExpect(content().string(containsString("P3")))
                .andExpect(content().string(containsString("Trong giỏ: 6, khả dụng: 2")))
                .andExpect(content().string(containsString("Trong giỏ: 1, khả dụng: 0")));
    }
    @Test void cartRendersOnlyOneDiscountFormAndOneLogoutDialog() throws Exception {
        String html = mvc.perform(get("/sales/10").with(user("cashier").roles("CASHIER")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(1L, Pattern.compile("action=\"/sales/10/discount/direct\"").matcher(html).results().count());
        assertEquals(1L, Pattern.compile("id=\"logout-confirmation\"").matcher(html).results().count());
    }
    @Test void adjustedCartOpensCheckoutWith25000Total() throws Exception {
        order.put("total_amount", new BigDecimal("25000")); order.put("subtotal_amount", new BigDecimal("25000"));
        var line = line(); line.put("quantity", new BigDecimal("5")); line.put("line_total", new BigDecimal("25000"));
        when(sales.items("cashier", 10)).thenReturn(List.of(line));
        mvc.perform(get("/sales/10/checkout").with(user("cashier").roles("CASHIER")))
                .andExpect(status().isOk()).andExpect(view().name("pos/checkout"))
                .andExpect(content().string(containsString("25.000")));
        verify(sales).checkoutIssues("cashier", 10);
    }
    @Test void stoppedProductUpdateReturnsCashierToCartWithExactMessage() throws Exception {
        String message = "Sản phẩm Bánh thử 1 đã ngừng bán. Vui lòng xóa sản phẩm khỏi đơn hàng.";
        when(sales.quantity("cashier", 10, 30, "3", false)).thenThrow(new BusinessException(message));
        mvc.perform(post("/sales/10/quantity").with(user("cashier").roles("CASHIER")).with(csrf())
                        .param("itemId", "30").param("quantity", "3"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/sales/10"))
                .andExpect(flash().attribute("error", message));
        assertDraft();
    }
    @Test void rejectedTransferKeepsTheBankMethodSelected() throws Exception {
        when(sales.pay(eq("cashier"), eq(10L), any(Forms.Payment.class)))
                .thenThrow(new BusinessException("Cần kiểm tra giao dịch ngân hàng."));

        String html = mvc.perform(post("/sales/10/pay").with(user("cashier").roles("CASHIER")).with(csrf())
                        .param("method", "BANK_TRANSFER").param("received", "50000")
                        .param("requestKey", "payment-key-123").param("reference", "FT123"))
                .andExpect(status().isBadRequest()).andExpect(view().name("pos/checkout"))
                .andReturn().getResponse().getContentAsString();

        assertTrue(Pattern.compile("<input[^>]*id=\"checkout-method-bank\"[^>]*checked=\"checked\"[^>]*>")
                .matcher(html).find());
    }
    private void assertDraft() { org.junit.jupiter.api.Assertions.assertEquals("DRAFT", order.get("status")); }
    @Test void stoppedProductErrorAppearsOnCartWithoutChangingQuantity() throws Exception {
        String message = "Sản phẩm Bánh thử 1 đã ngừng bán. Vui lòng xóa sản phẩm khỏi đơn hàng.";
        mvc.perform(get("/sales/10").with(user("cashier").roles("CASHIER")).flashAttr("error", message))
                .andExpect(status().isOk()).andExpect(content().string(containsString(message)));
        verify(sales, never()).quantity(anyString(), anyLong(), anyLong(), anyString(), anyBoolean());
    }
    @Test void closedShiftRedirectsBeforeStockValidation() throws Exception {
        order.put("shift_open", false);
        mvc.perform(get("/sales/10/checkout").with(user("cashier").roles("CASHIER")))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/shifts"));
        verify(sales, never()).checkoutIssues(anyString(), anyLong());
    }
    @Test void paidInvoicePreviewIsNotBlockedByLaterStockChanges() throws Exception {
        order.put("status", "PAID"); order.put("shift_open", false);
        mvc.perform(get("/sales/10/checkout").with(user("cashier").roles("CASHIER")))
                .andExpect(status().isOk()).andExpect(view().name("pos/checkout"));
        verify(sales, never()).checkoutIssues(anyString(), anyLong());
    }
    @Test void latePaymentStockFailureAlsoReturnsToCart() throws Exception {
        when(sales.pay(eq("cashier"), eq(10L), any(Forms.Payment.class))).thenThrow(new BusinessException("Tồn không đủ"));
        when(sales.checkoutIssues("cashier", 10)).thenReturn(issues());
        mvc.perform(post("/sales/10/pay").with(user("cashier").roles("CASHIER")).with(csrf())
                        .param("method", "CASH").param("received", "50000").param("requestKey", "payment-key-123"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/sales/10"))
                .andExpect(flash().attribute("checkoutIssues", issues()));
    }
}
