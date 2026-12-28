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
 * SCRUM-46: GET bản xem trước nhiệt, kiểm tra số tiền và thông tin dòng đã lưu.
 * Dữ liệu: hóa đơn HD-22 do cashier lập, một dòng snapshot, các phương thức/trạng thái khác nhau.
 * Kiểm tra model bản in và HTTP; không mở hộp thoại hoặc gửi lệnh tới máy in.
 */
class InHoaDon extends Sprint2Mvc {
    private MockMvc http;

    @BeforeEach
    void prepareAccounts() {
        var accounts = mock(AccountRepository.class);
        for (String role : List.of("CASHIER", "MANAGER", "ADMIN")) {
            String username = role.toLowerCase(Locale.ROOT);
            when(accounts.findByUsername(username)).thenReturn(Optional.of(
                    new Account(1L, username, "fixture", "Thu ngân", role, "ACTIVE", Set.of())));
        }
        http = mvc(new InvoicePrintController(new InvoicePrintService(accounts, db)));
    }

    @ParameterizedTest
    @CsvSource({"CASHIER,CASH,ISSUED,500", "CASHIER,BANK_TRANSFER,ISSUED,0",
            "MANAGER,CASH,ISSUED,0", "MANAGER,BANK_TRANSFER,ISSUED,1500",
            "ADMIN,CASH,VOID,1500", "ADMIN,BANK_TRANSFER,VOID,0",
            "MANAGER,CASH,VOID,0", "CASHIER,CASH,VOID,100"})
    void banInDungSnapshot(String role, String method, String state, String discount) throws Exception {
        var total = money("10000").subtract(money(discount));
        var invoice = new HashMap<String, Object>(Map.of(
                "issued_by", 1L, "order_id", 10L, "invoice_no", "HD-22", "issued_at", TIME,
                "cashier_name", "Thu ngân", "method", method, "status", state, "subtotal_amount", money("10000"),
                "discount_amount", money(discount), "total_amount", total));
        invoice.put("amount_received", total);
        invoice.put("change_amount", money("0"));
        if (method.equals("BANK_TRANSFER")) invoice.put("bank_reference", "REF-001");
        when(db.invoice(22L)).thenReturn(Optional.of(invoice));
        when(db.invoiceItems(10L)).thenReturn(List.of(Map.of("product_code_snapshot", "SP40",
                "product_name_snapshot", "Bánh thử 1", "unit_code_snapshot", "CAI", "quantity", money("2"),
                "unit_price", money("5000"), "discount_amount", money(discount), "line_total", total)));
        var invoiceModel = http.perform(as(get("/invoices/22/print").param("paper", "THERMAL"), role))
                .andExpect(view().name("pos/invoice-print")).andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("invoice");
        assertEquals(new InvoicePrint(22L, "HD-22", TIME, "Thu ngân", method, state,
                (String) invoice.get("bank_reference"), money("10000"), money(discount), total, total, money("0"),
                List.of(new InvoicePrint.Line("SP40", "Bánh thử 1", "CAI", money("2"), money("5000"),
                        money(discount), total))), invoiceModel);
        verify(db).invoice(22L);
        verify(db).invoiceItems(10L);
        verifyNoMoreInteractions(db);
    }

    @ParameterizedTest
    @CsvSource({"0,THERMAL", "-1,THERMAL", "abc,THERMAL", "22,A4", "22,LETTER", "22,thermal"})
    void duLieuDuongDanSaiKhongDocHoaDon(String id, String paper) throws Exception {
        http.perform(as(get("/invoices/{id}/print", id).param("paper", paper), "MANAGER"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(db);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CASHIER", "MANAGER"})
    void hoaDonKhongTonTaiKhongDocDongHang(String role) throws Exception {
        http.perform(as(get("/invoices/22/print"), role)).andExpect(status().isBadRequest());
        verify(db).invoice(22L);
        verifyNoMoreInteractions(db);
    }
}
