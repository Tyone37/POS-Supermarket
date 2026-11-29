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
 * SCRUM-52: lọc lịch sử ca theo ngày Việt Nam, phân trang và xem chi tiết.
 * Dữ liệu: ca CA-20, tài khoản Quản lý, quầy 4, hóa đơn HD-90 và số tiền đã chốt.
 * Kiểm tra offset, khoảng UTC chuyển từ HTTP và snapshot trả ra ở model.
 */
class LichSuCa extends Sprint2Mvc {
    private final ShiftHistoryRepository history = mock(ShiftHistoryRepository.class);
    private MockMvc http;

    @BeforeEach
    void prepareHistory() {
        var accounts = mock(AccountRepository.class);
        when(accounts.findByUsername("manager")).thenReturn(Optional.of(
                new Account(2L, "manager", "fixture", "Quản lý", "MANAGER", "ACTIVE", Set.of())));
        http = mvc(new ShiftHistoryController(new ShiftHistoryService(accounts, history)));
    }

    @ParameterizedTest
    @CsvSource({"false,false,false,false,'',0", "true,false,false,false,'',1",
            "false,true,false,false,'',0", "true,true,false,false,'',0", "false,false,true,false,'',0",
            "false,false,false,true,'',0", "false,false,false,false,OPEN,0", "true,true,true,true,CLOSED,2"})
    void chuyenBoLocHttpSangTruyVan(boolean from, boolean to, boolean cashierId, boolean register,
                                   String state, int page) throws Exception {
        var request = get("/shifts/history").param("status", state).param("page", "" + page);
        if (from) request.param("fromDate", "2026-11-25");
        if (to) request.param("toDate", "2026-11-25");
        if (cashierId) request.param("cashierId", "1");
        if (register) request.param("registerId", "4");
        http.perform(as(request, "MANAGER")).andExpect(status().isOk()).andExpect(view().name("pos/shift-history"));
        var start = from ? java.sql.Timestamp.from(java.time.Instant.parse("2026-11-24T17:00:00Z")) : null;
        var end = to ? java.sql.Timestamp.from(java.time.Instant.parse("2026-11-25T17:00:00Z")) : null;
        verify(history).search(new ShiftHistory.Query(start, end, cashierId ? 1L : null,
                register ? 4L : null, state, page * 20), 21);
    }

    @ParameterizedTest
    @CsvSource({"fromDate,not-a-date", "fromDate,2027-12-30", "cashierId,0", "registerId,-1",
            "status,DRAFT", "page,-1"})
    void boLocKhongHopLeKhongTruyVan(String field, String value) throws Exception {
        http.perform(as(get("/shifts/history").param("toDate", "2026-11-25").param(field, value), "MANAGER"))
                .andExpect(status().isBadRequest());
        verify(history, never()).search(any(), anyInt());
    }

    @ParameterizedTest
    @CsvSource({"OPEN,0,0", "CLOSED,0,1", "CLOSED,1,21"})
    void chiTietGiuSoTienDaChotVaHoaDonDungTrang(String state, int page, int count) throws Exception {
        boolean closed = state.equals("CLOSED");
        var row = new ShiftHistory.Row(SHIFT, "CA-20", state, CASHIER, "Thu ngân",
                "NV01", 4L, "Quầy 4", TIME, closed ? TIME : null);
        var detail = new ShiftHistory.Detail(row, money("500000"), closed ? money("80000") : null,
                closed ? money("80000") : null, closed ? money("0") : null, closed ? money("580000") : null,
                closed ? money("570000") : null, closed ? money("-10000") : null);
        when(history.detail(SHIFT)).thenReturn(Optional.of(detail));
        var invoices = java.util.stream.LongStream.range(90, 90 + count).mapToObj(id ->
                new ShiftInvoice(id, "HD-" + id, "Thu ngân", TIME, money("5000"), "CASH")).toList();
        when(history.invoices(SHIFT, page * 20, 21)).thenReturn(invoices);
        var result = http.perform(as(get("/shifts/history/20").param("page", "" + page), "MANAGER"))
                .andExpect(status().isOk()).andExpect(view().name("pos/shift-history-detail"))
                .andReturn().getModelAndView().getModel();
        assertEquals(detail, result.get("detail"));
        assertEquals(new ShiftHistory.Page<>(invoices.stream().limit(20).toList(), page, count == 21),
                result.get("invoices"));
    }
}
