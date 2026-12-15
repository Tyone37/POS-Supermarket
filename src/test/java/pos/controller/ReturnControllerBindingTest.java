package pos.controller;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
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
import pos.dto.Returns;
import pos.entity.Account;
import pos.repository.AccountRepository;
import pos.service.CustomUserDetailsService;
import pos.service.ReturnService;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

@WebMvcTest(controllers = ReturnController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = UiViewAdvice.class))
@Import({SecurityConfig.class, CustomUserDetailsService.class, PosTime.class})
class ReturnControllerBindingTest {
    private static final long INVOICE_ID = 41;
    private static final long RECEIPT_ID = 12;
    private static final String INVOICE_NO = "HD-000041";
    private static final String REASON = "Khách đổi sản phẩm";
    private static final String REQUEST_KEY = "7ae7b62e-3714-4e1a-af59-83cbed455b48";
    private static final String CREATE_PATH = "/returns/41";
    private static final String DETAIL_PATH = "/returns/41/12";

    @Autowired private MockMvc mvc;
    @MockitoBean private AccountRepository accounts;
    @MockitoBean private ReturnService returns;

    @BeforeEach
    void activeAccounts() {
        when(accounts.findByUsername("cashier")).thenReturn(Optional.of(
                new Account(1L, "cashier", "unused", "Thu ngân", "CASHIER", "ACTIVE", Set.of())));
        when(accounts.findByUsername("manager")).thenReturn(Optional.of(
                new Account(2L, "manager", "unused", "Quản lý", "MANAGER", "ACTIVE", Set.of())));
    }

    @Test
    void cashierCanRequestReplacementNamesAndCodes() throws Exception {
        when(returns.suggestReplacements("cashier", "chocopie")).thenReturn(List.of(
                new ReturnService.ReplacementSuggestion("SP-080", "Bánh Chocopie", null)));

        mvc.perform(get("/returns/replacement-products").param("q", "chocopie")
                        .with(user("cashier").roles("CASHIER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Bánh Chocopie"))
                .andExpect(jsonPath("$[0].code").value("SP-080"));
    }

    @Test
    void managerCannotUseCashierReplacementSearch() throws Exception {
        mvc.perform(get("/returns/replacement-products").param("q", "chocopie")
                        .with(user("manager").roles("MANAGER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(returns);
    }

    @Test
    void createsDraftFromIndexedReturnAndReplacementFields() throws Exception {
        var expected = expectedDraft(REQUEST_KEY, null);
        when(returns.create("cashier", INVOICE_ID, expected)).thenReturn(RECEIPT_ID);

        mvc.perform(draft(post(CREATE_PATH), "71").param("requestKey", REQUEST_KEY))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(DETAIL_PATH))
                .andExpect(flash().attribute("message", "Đã gửi phiếu cho quản lý duyệt."));

        verify(returns).create("cashier", INVOICE_ID, expected);
        verifyNoMoreInteractions(returns);
    }

    @Test
    void editsDraftWithTheBoundVersionAndNestedFields() throws Exception {
        mvc.perform(draft(post(DETAIL_PATH + "/edit"), "71").param("version", "3").param("requestKey", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(DETAIL_PATH));

        verify(returns).edit("cashier", INVOICE_ID, RECEIPT_ID, expectedDraft("", 3));
        verifyNoMoreInteractions(returns);
    }

    @Test
    void invalidNestedItemIdReturnsTheFormWithoutCreatingADraft() throws Exception {
        var source = new Returns.Source(INVOICE_ID, INVOICE_NO, 19L,
                Timestamp.from(Instant.parse("2026-12-07T17:00:00Z")), new BigDecimal("50000"), BigDecimal.ZERO);
        var lookup = new Returns.Lookup(source, List.of());
        when(returns.lookup("cashier", INVOICE_NO)).thenReturn(lookup);
        when(returns.list("cashier", false)).thenReturn(List.of());

        mvc.perform(draft(post(CREATE_PATH), "not-a-number").param("requestKey", REQUEST_KEY))
                .andExpect(status().isOk())
                .andExpect(view().name("pos/returns"))
                .andExpect(model().attribute("error", "Số lượng hoặc dữ liệu phiếu chưa hợp lệ. Vui lòng kiểm tra lại."))
                .andExpect(model().attribute("lookup", lookup));

        verify(returns).list("cashier", false);
        verify(returns).lookup("cashier", INVOICE_NO);
        verifyNoMoreInteractions(returns);
    }

    @Test
    void rejectsAnInvalidVersionBeforeCompletingTheReturn() throws Exception {
        mvc.perform(post(DETAIL_PATH + "/complete").with(user("cashier").roles("CASHIER")).with(csrf())
                        .param("version", "not-a-number").param("cashReceived", "100000").param("verified", "true"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(returns);
    }

    @ParameterizedTest
    @CsvSource({"/returns,cashier,CASHIER,true", "/returns/approvals,manager,MANAGER,false"})
    void authenticatedNavigationUsesThePrincipalAndRole(String path, String username, String role, boolean cashier)
            throws Exception {
        when(returns.list(username, !cashier)).thenReturn(List.of());

        mvc.perform(get(path).with(user(username).roles(role))
                        .flashAttr("uiDisplayName", "Người dùng").flashAttr("uiInitials", "ND"))
                .andExpect(status().isOk())
                .andExpect(view().name("pos/returns"))
                .andExpect(model().attribute("username", username))
                .andExpect(model().attribute("canCashier", cashier))
                .andExpect(model().attribute("canManager", !cashier));

        verify(returns).list(username, !cashier);
        verifyNoMoreInteractions(returns);
    }

    @Test
    void unauthenticatedNavigationRedirectsToLogin() throws Exception {
        mvc.perform(get("/returns"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        verifyNoInteractions(returns);
    }

    @ParameterizedTest
    @CsvSource({"/returns/approvals/41/12/approve,cashier,CASHIER", "/returns/41/12/complete,manager,MANAGER",
            "/returns/approvals/41/12/reject,cashier,CASHIER"})
    void forbidsActionsOutsideTheAuthenticatedRole(String path, String username, String role) throws Exception {
        mvc.perform(post(path).with(user(username).roles(role)).with(csrf()).param("version", "3"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(returns);
    }

    @Test
    void managerCanRejectCurrentDraftWithReason() throws Exception {
        String path = "/returns/approvals/41/12";
        when(returns.detail("manager", INVOICE_ID, RECEIPT_ID, true))
                .thenReturn(detail(Returns.Status.DRAFT, false, false));

        mvc.perform(get(path).with(user("manager").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/returns/approvals/41/12/reject\"")))
                .andExpect(content().string(containsString("name=\"rejectionReason\"")));
        mvc.perform(post(path + "/reject").with(user("manager").roles("MANAGER")).with(csrf())
                        .param("version", "3").param("rejectionReason", "Hộp đã mở"))
                .andExpect(redirectedUrl(path));
        verify(returns).reject("manager", INVOICE_ID, RECEIPT_ID, 3, "Hộp đã mở");
    }

    @Test
    void cashierSeesRejectionReasonWithoutCompletionControls() throws Exception {
        when(returns.detail("cashier", INVOICE_ID, RECEIPT_ID, false))
                .thenReturn(detail(Returns.Status.REJECTED, false, false));

        mvc.perform(get(DETAIL_PATH).with(user("cashier").roles("CASHIER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Đã từ chối")))
                .andExpect(content().string(containsString("Hộp đã mở")))
                .andExpect(content().string(not(containsString("action=\"/returns/41/12/complete\""))));
    }

    @Test
    void requiresCsrfForCashierCompletion() throws Exception {
        mvc.perform(post(DETAIL_PATH + "/complete").with(user("cashier").roles("CASHIER")).param("version", "3"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(returns);
    }

    @Test
    void rendersApprovedExchangeWithItsCashLegAndBoundVersion() throws Exception {
        when(returns.detail("cashier", INVOICE_ID, RECEIPT_ID, false))
                .thenReturn(detail(Returns.Status.APPROVED, false, false));

        mvc.perform(get(DETAIL_PATH).with(user("cashier").roles("CASHIER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sữa tươi · SP-71")))
                .andExpect(content().string(containsString("Bánh quy · SP-42")))
                .andExpect(content().string(containsString("20.000 VNĐ")))
                .andExpect(content().string(not(containsString("20.000,00 VNĐ"))))
                .andExpect(content().string(containsString("data-exchange-money")))
                .andExpect(content().string(containsString("/js/exchange-money-input.js")))
                .andExpect(content().string(containsString("action=\"/returns/41/12/complete\"")))
                .andExpect(content().string(containsString("name=\"version\" value=\"3\"")))
                .andExpect(content().string(containsString("name=\"cashReceived\"")))
                .andExpect(content().string(not(containsString("name=\"bankReference\""))));
    }

    @Test
    void rendersBankReconciliationForAnotherManagerWithoutTransferInstruction() throws Exception {
        when(returns.detail("manager", INVOICE_ID, RECEIPT_ID, true))
                .thenReturn(detail(Returns.Status.BANK_PENDING, true, false));

        mvc.perform(get("/returns/approvals/41/12").with(user("manager").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/returns/approvals/41/12/confirm-bank\"")))
                .andExpect(content().string(containsString("action=\"/returns/approvals/41/12/release-bank\"")))
                .andExpect(content().string(containsString("Đối chiếu lịch sử ngân hàng với quản lý đã duyệt")))
                .andExpect(content().string(not(containsString("trước khi chuyển đúng số tiền hoàn"))))
                .andExpect(content().string(not(containsString("action=\"/returns/41/12/complete\""))));
    }

    @Test
    void rendersCompletedReceiptWithReplacementInvoiceAndNoMutationForm() throws Exception {
        when(returns.detail("cashier", INVOICE_ID, RECEIPT_ID, false))
                .thenReturn(detail(Returns.Status.COMPLETED, false, false));

        mvc.perform(get(DETAIL_PATH).with(user("cashier").roles("CASHIER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/invoices/99\"")))
                .andExpect(content().string(containsString("BANK-REF-12")))
                .andExpect(content().string(not(containsString("action=\"/returns/41/12/complete\""))))
                .andExpect(content().string(not(containsString("action=\"/returns/41/12/cancel\""))));
    }

    private Returns.Detail detail(Returns.Status status, boolean canConfirm, boolean canInitiate) {
        return detail(status, canConfirm, canInitiate, "20000");
    }

    @Test
    void fractionalCashDueIsDisplayedWithoutRoundingAwayCents() throws Exception {
        when(returns.detail("cashier", INVOICE_ID, RECEIPT_ID, false))
                .thenReturn(detail(Returns.Status.APPROVED, false, false, "20000.50"));
        mvc.perform(get(DETAIL_PATH).with(user("cashier").roles("CASHIER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("20.000,50 VNĐ")));
    }

    private Returns.Detail detail(Returns.Status status, boolean canConfirm, boolean canInitiate, String cashDue) {
        var original = new Returns.OriginalLine(71, 21, "SP-71", "Sữa tươi", "Hộp", 0,
                new BigDecimal("2"), new BigDecimal("50000"));
        var settlement = new Returns.Settlement(new BigDecimal("50000"), BigDecimal.ZERO,
                new BigDecimal(cashDue), BigDecimal.ZERO, BigDecimal.ZERO);
        var receipt = new Returns.Receipt(RECEIPT_ID, INVOICE_ID, INVOICE_NO, "TH-12", "Thu ngân", 3,
                status, REASON, new BigDecimal("50000"), new BigDecimal("70000"), settlement,
                status == Returns.Status.COMPLETED ? 99L : null, 2L, "Quản lý",
                status == Returns.Status.COMPLETED ? "BANK-REF-12" : null,
                status == Returns.Status.COMPLETED ? Timestamp.from(Instant.parse("2026-12-08T04:00:00Z")) : null,
                status == Returns.Status.REJECTED ? "Hộp đã mở" : null,
                status == Returns.Status.REJECTED ? "Quản lý" : null,
                status == Returns.Status.REJECTED ? Timestamp.from(Instant.parse("2026-12-08T04:00:00Z")) : null);
        return new Returns.Detail(receipt,
                List.of(new Returns.ReturnLine(original, new BigDecimal("2"), new BigDecimal("50000"))),
                List.of(new Returns.Replacement(22, "SP-42", "Bánh quy", "8938505977102", "Hộp",
                        BigDecimal.ONE, new BigDecimal("70000"), new BigDecimal("70000"))),
                canConfirm, canInitiate);
    }

    private MockHttpServletRequestBuilder draft(MockHttpServletRequestBuilder request, String firstItemId) {
        return request.with(user("cashier").roles("CASHIER")).with(csrf())
                .flashAttr("uiDisplayName", "Thu ngân").flashAttr("uiInitials", "TN")
                .param("invoiceNo", INVOICE_NO).param("reason", REASON)
                .param("lines[0].orderItemId", firstItemId).param("lines[0].quantity", "1.500")
                .param("lines[0].resale", "true").param("lines[0].sealed", "true").param("lines[0].unexpired", "true")
                .param("lines[1].orderItemId", "72").param("lines[1].quantity", "0")
                .param("replacements[0].code", "SP-42").param("replacements[0].quantity", "1")
                .param("replacements[1].code", "8938505977102").param("replacements[1].quantity", "0.5");
    }

    private Returns.DraftInput expectedDraft(String requestKey, Integer version) {
        return new Returns.DraftInput(requestKey, INVOICE_NO, version, REASON,
                List.of(new Returns.LineInput(71L, "1.500", true, true, true),
                        new Returns.LineInput(72L, "0", null, null, null)),
                List.of(new Returns.ReplacementInput("SP-42", "1"), new Returns.ReplacementInput("8938505977102", "0.5")));
    }
}
