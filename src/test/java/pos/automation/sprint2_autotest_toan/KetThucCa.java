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
 * SCRUM-50: nhập tiền thực tế, xem đối soát, xác nhận và kiểm tra dữ liệu đổi giữa hai bước.
 * Dữ liệu: ca 20 mở với 500.000đ, doanh thu CASH/BANK_TRANSFER, đồng hồ chốt cố định.
 * Xác minh snapshot gửi xuống repository, token phiên và không ghi ca ở bước xem trước.
 */
class KetThucCa extends Sprint2Mvc {
    private static final java.time.Instant CLOSED_AT = OPENED.plusSeconds(3600);
    private MockMvc http;

    @BeforeEach
    void prepareShift() {
        cashier();
        var open = shift("OPEN", "500000");
        when(db.latestShift(EMPLOYEE)).thenReturn(Optional.of(open));
        when(db.shift(SHIFT)).thenReturn(Optional.of(open));
        when(db.completedCashRefunds(SHIFT, CASHIER)).thenReturn(money("0"));
        http = mvc(new ShiftClosingController(new ShiftClosingService(db,
                java.time.Clock.fixed(CLOSED_AT, java.time.ZoneOffset.UTC))));
    }

    @ParameterizedTest
    @CsvSource({"0,0,500000,0", "80000,0,580000,0", "0,120000,500000,0",
            "80000,120000,580000,0", "80000,120000,570000,-10000",
            "80000,120000,590000,10000", "100000,0,0,-600000", "0,0,999999,499999"})
    void xemTruocTinhDuKienVaChenhLech(String cash, String bank, String actual, String difference) throws Exception {
        var rows = new ArrayList<ShiftInvoice>();
        if (!cash.equals("0")) rows.add(new ShiftInvoice(90L, "HD-90", "Thu ngân", TIME, money(cash), "CASH"));
        if (!bank.equals("0")) rows.add(new ShiftInvoice(91L, "HD-91", "Thu ngân", TIME, money(bank), "BANK_TRANSFER"));
        when(db.completedShiftInvoices(SHIFT, CASHIER)).thenReturn(rows);
        var page = preview(new org.springframework.mock.web.MockHttpSession(), actual);
        var figures = (ShiftClosePreview) page.get("closing");
        assertEquals(money("500000").add(money(cash)), figures.expectedCash());
        assertEquals(money(cash).add(money(bank)), figures.revenue());
        assertEquals(0, money(difference).compareTo(figures.difference()));
        verify(db, never()).closeShift(any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-1", "abc", "1.23", "10000000000000000", "1,000"})
    void tienThucTeSaiKhongDongCa(String actual) throws Exception {
        var session = new org.springframework.mock.web.MockHttpSession();
        http.perform(as(post("/shifts/close").session(session).param("actualCash", actual), "CASHIER"))
                .andExpect(status().isBadRequest()).andExpect(view().name("pos/shift-close"));
        assertNull(session.getAttribute("pendingShiftClose"));
        verify(db, never()).closeShift(any(), any());
    }

    @ParameterizedTest
    @CsvSource({"VALID,302", "WRONG_TOKEN,400", "UNCHECKED,400", "NEW_SALE,302"})
    void xacNhanChiGhiKhiTokenVaSoLieuConDung(String mode, int statusCode) throws Exception {
        var session = new org.springframework.mock.web.MockHttpSession();
        var page = preview(session, "500000");
        String token = (String) page.get("confirmationToken");
        if (mode.equals("NEW_SALE")) {
            when(db.completedShiftInvoices(SHIFT, CASHIER)).thenReturn(List.of(
                    new ShiftInvoice(90L, "HD-90", "Thu ngân", TIME, money("1000"), "CASH")));
        }
        var response = http.perform(as(post("/shifts/close/confirm").session(session)
                .param("confirmationToken", mode.equals("WRONG_TOKEN") ? "wrong" : token)
                .param("confirmed", "" + !mode.equals("UNCHECKED")), "CASHIER"))
                .andExpect(status().is(statusCode));
        if (mode.equals("VALID")) {
            response.andExpect(redirectedUrl("/shifts"));
            verify(db).closeShift(eq((ShiftClosePreview) page.get("closing")), eq(java.sql.Timestamp.from(CLOSED_AT)));
        } else {
            verify(db, never()).closeShift(any(), any());
            if (mode.equals("NEW_SALE")) response.andExpect(redirectedUrl("/shifts/close"));
        }
    }

    private Map<String, Object> preview(org.springframework.mock.web.MockHttpSession session, String actual)
            throws Exception {
        return http.perform(as(post("/shifts/close").session(session).param("actualCash", actual), "CASHIER"))
                .andExpect(status().isOk()).andExpect(view().name("pos/shift-close-confirm"))
                .andReturn().getModelAndView().getModel();
    }
}
