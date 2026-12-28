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
 * SCRUM-49: mở trang ca với hóa đơn đã hoàn tất, kiểm tra doanh thu và phạm vi ca.
 * Dữ liệu: cashier 1, ca 20, tiền đầu ca theo từng ca thử, hóa đơn CASH/BANK_TRANSFER.
 * Mỗi GET đọc lại repository; tiền đầu ca không được tính vào doanh thu.
 */
class TomTatCa extends Sprint2Mvc {
    MockMvc http;

    @BeforeEach
    void prepareCashier() {
        cashier();
        http = mvc(pos());
    }

    @ParameterizedTest
    @CsvSource({"500000,0,0", "0,80000,0", "500000,80000,0", "500000,0,120000",
            "500000,80000,120000", "0,1,1", "1000000,80000,120000", "0,0,1",
            "0,1,0", "500000,120000,120000"})
    void tongHopDoanhThuTheoPhuongThuc(String opening, String cash, String bank) throws Exception {
        var shift = shift("OPEN", opening);
        when(db.latestShift(EMPLOYEE)).thenReturn(Optional.of(shift));
        var rows = receipts(cash, bank);
        when(db.completedShiftInvoices(SHIFT, CASHIER)).thenReturn(rows);
        assertEquals(new ShiftSummary(shift, rows, money(cash).add(money(bank)), money(cash)), summary());
        verify(db).completedShiftInvoices(SHIFT, CASHIER);
    }

    @ParameterizedTest
    @ValueSource(strings = {"NONE", "CLOSED", "CANCELLED"})
    void khongLayHoaDonKhiKhongCoCaMo(String state) throws Exception {
        var latest = state.equals("NONE") ? null : shift(state, "500000");
        when(db.latestShift(EMPLOYEE)).thenReturn(Optional.ofNullable(latest));
        var actual = summary();
        assertEquals(latest, actual.shift());
        assertEquals(0, actual.invoiceCount());
        assertEquals(0, actual.revenue().signum());
        verify(db, never()).completedShiftInvoices(anyLong(), anyLong());
    }

    @ParameterizedTest
    @CsvSource({"80000,0", "0,120000", "40000,40000", "80000,120000"})
    void taiLaiSauGiaoDichDungSoMoi(String cash, String bank) throws Exception {
        when(db.latestShift(EMPLOYEE)).thenReturn(Optional.of(shift("OPEN", "500000")));
        var rows = receipts(cash, bank);
        when(db.completedShiftInvoices(SHIFT, CASHIER)).thenReturn(List.of(), rows);
        assertEquals(0, summary().invoiceCount());
        var updated = summary();
        assertEquals(rows, updated.invoices());
        assertEquals(money(cash).add(money(bank)), updated.revenue());
        verify(db, times(2)).completedShiftInvoices(SHIFT, CASHIER);
    }

    private ShiftSummary summary() throws Exception {
        return (ShiftSummary) http.perform(as(get("/shifts"), "CASHIER"))
                .andExpect(status().isOk()).andExpect(view().name("pos/shifts"))
                .andReturn().getModelAndView().getModel().get("summary");
    }

    private List<ShiftInvoice> receipts(String cash, String bank) {
        var rows = new ArrayList<ShiftInvoice>();
        if (!cash.equals("0")) rows.add(new ShiftInvoice(90L, "HD-90", "Thu ngân", TIME, money(cash), "CASH"));
        if (!bank.equals("0")) rows.add(new ShiftInvoice(91L, "HD-91", "Thu ngân", TIME, money(bank), "BANK_TRANSFER"));
        return rows;
    }
}
