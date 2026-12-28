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
 * SCRUM-45: bind bộ lọc HTTP, giới hạn phạm vi và phân trang kết quả.
 * Dữ liệu: hóa đơn HD-01 tiền mặt, ba vai trò và dữ liệu trang có tối đa 21 dòng.
 * Kiểm tra query nhận ở repository và model trả về của controller.
 */
class TraCuuHoaDon extends Sprint2Mvc {
    private final InvoiceSearchRepository invoices = mock(InvoiceSearchRepository.class);
    private MockMvc http;

    @BeforeEach
    void setupSearch() {
        var accounts = mock(AccountRepository.class);
        for (String role : List.of("CASHIER", "MANAGER", "ADMIN")) {
            String username = role.toLowerCase(Locale.ROOT);
            when(accounts.findByUsername(username)).thenReturn(Optional.of(
                    new Account(1L, username, "fixture", "Test", role, "ACTIVE", Set.of())));
        }
        http = mvc(new InvoiceSearchController(new InvoiceSearchService(accounts, invoices)));
    }

    @ParameterizedTest
    @CsvSource({"CASHIER,'','','',0", "MANAGER,HD-01,'','',0", "ADMIN,'',CASH,'',0",
            "CASHIER,'','',VOID,0", "MANAGER,HD-01,BANK_TRANSFER,'',1",
            "ADMIN,HD-01,'',ISSUED,2", "CASHIER,'',BANK_TRANSFER,ISSUED,1",
            "MANAGER,HD-01,CASH,ISSUED,3"})
    void guiDungDieuKienVaPhamVi(String role, String code, String method, String state, int page) throws Exception {
        http.perform(as(get("/invoices").param("code", " " + code + " ").param("method", method)
                        .param("status", state).param("page", "" + page), role))
                .andExpect(status().isOk()).andExpect(view().name("pos/invoices"));
        verify(invoices).search(new InvoiceSearch.Query(code, method, state,
                "CASHIER".equals(role) ? 1L : null, page * 20), 21);
    }

    @ParameterizedTest
    @CsvSource({"method,CARD", "status,PAID", "page,-1", "page,abc", "page,107374183",
            "code,1234567890123456789012345678901"})
    void khongTruyVanKhiBoLocSai(String field, String value) throws Exception {
        http.perform(as(get("/invoices").param(field, value), "MANAGER")).andExpect(status().isBadRequest());
        verifyNoInteractions(invoices);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 20, 21})
    void modelGiuThuTuVaChiHienHaiMuoiDong(int count) throws Exception {
        var rows = java.util.stream.LongStream.rangeClosed(1, count).mapToObj(id ->
                new InvoiceSearch.Row(id, "HD-" + id, TIME, "Thu ngân", "CASH", "ISSUED", money("5000")))
                .toList();
        when(invoices.search(new InvoiceSearch.Query("", "", "", null, 0), 21)).thenReturn(rows);
        var result = http.perform(as(get("/invoices"), "MANAGER")).andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("result");
        assertEquals(new InvoiceSearch.Result(rows.stream().limit(20).toList(), 0, count == 21), result);
    }
}
