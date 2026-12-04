package pos.automation.sprint2_autotest_toan;

import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.openqa.selenium.By;
import pos.dto.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * SCRUM-52 trên Chrome: chọn bộ lọc lịch sử ca, xem chi tiết và kiểm tra quyền.
 * Dữ liệu: hai thu ngân, hai quầy, ca mở và đóng, một hóa đơn đã chốt.
 * 17 ca: SCRUM-52 lọc, xem chi tiết và phân quyền lịch sử ca.
 */
class LichSuCaBrowser extends Sprint2Browser {
    private static final ShiftHistory.Row OPEN = new ShiftHistory.Row(20L, "CA-20", "OPEN", 1L,
            "Thu ngân A", "NV01", 4L, "Quầy 4", TIME, null);
    private static final ShiftHistory.Row CLOSED = new ShiftHistory.Row(21L, "CA-21", "CLOSED", 7L,
            "Thu ngân B", "NV07", 5L, "Quầy 5", TIME, TIME);

    @BeforeEach
    void fixtureHistory() {
        when(history.cashiers()).thenReturn(List.of(new ShiftHistory.Choice(1L, "Thu ngân A"),
                new ShiftHistory.Choice(7L, "Thu ngân B")));
        when(history.registers()).thenReturn(List.of(new ShiftHistory.Choice(4, "Quầy 4"),
                new ShiftHistory.Choice(5, "Quầy 5")));
        when(history.search(any(), anyInt())).thenAnswer(call -> {
            ShiftHistory.Query query = call.getArgument(0);
            return java.util.stream.Stream.of(OPEN, CLOSED)
                    .filter(row -> query.cashierId() == null || row.cashierId() == query.cashierId())
                    .filter(row -> query.registerId() == null || row.registerId() == query.registerId())
                    .filter(row -> query.status().isBlank() || row.status().equals(query.status()))
                    .toList();
        });
        when(history.detail(20L)).thenReturn(Optional.of(new ShiftHistory.Detail(OPEN, money("500000"),
                null, null, null, null, null, null)));
        when(history.detail(21L)).thenReturn(Optional.of(new ShiftHistory.Detail(CLOSED, money("500000"),
                money("80000"), money("80000"), money("0"), money("580000"), money("570000"), money("-10000"))));
        when(history.invoices(21L, 0, 21)).thenReturn(List.of(
                new ShiftInvoice(91L, "HD-91", "Thu ngân B", TIME, money("80000"), "CASH")));
    }

    // SCRUM-52 · Lọc lịch sử ca (11 ca)
    @ParameterizedTest(name = "[{index}] Lịch sử ca: thu ngân {0}, quầy {1}, trạng thái {2}")
    @CsvSource({
            "'','','',2",
            "1,'','',1",
            "7,'','',1",
            "'',4,'',1",
            "'',5,'',1",
            "'','',OPEN,1",
            "'','',CLOSED,1",
            "1,4,OPEN,1",
            "7,5,CLOSED,1",
            "1,5,OPEN,0",
            "7,4,CLOSED,0"
    })
    void locCaTuGiaoDien(String cashier, String register, String state, int count) {
        login("manager");
        open("/shifts/history");
        if (!cashier.isEmpty()) choose("#cashierId", cashier);
        if (!register.isEmpty()) choose("#registerId", register);
        if (!state.isEmpty()) choose("#status", state);
        click("main form button[type=submit]");
        wait.until(driver -> java.net.URI.create(driver.getCurrentUrl()).getRawQuery() != null);
        assertEquals(count, browser.findElements(By.cssSelector("main tbody tr")).size());
        if (count == 0) contains("main", "Không có ca phù hợp");
        verify(history, atLeastOnce()).search(eq(new ShiftHistory.Query(null, null,
                cashier.isEmpty() ? null : Long.valueOf(cashier),
                register.isEmpty() ? null : Long.valueOf(register), state, 0)), eq(21));
    }

    // SCRUM-52 · Đối chiếu chi tiết ca (4 ca)
    @ParameterizedTest(name = "[{index}] Xem chi tiết ca {1} với {0}")
    @CsvSource({
            "manager,20",
            "manager,21",
            "admin,20",
            "admin,21"
    })
    void chiTietCaDungDuLieu(String user, int id) {
        login(user);
        open("/shifts/history");
        click("main tbody a[href='/shifts/history/" + id + "']");
        contains("main h1", "CA-" + id);
        if (id == 20) contains("main", "Đang mở");
        else {
            contains("main", "Đã kết thúc");
            contains("main", "570.000");
            contains("main", "HD-91");
        }
    }

    // SCRUM-52 · Giới hạn quyền Thu ngân (2 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-52 · Giới hạn quyền Thu ngân - {arguments}")
    @ValueSource(strings = {
            "/shifts/history",
            "/shifts/history/21"
    })
    void thuNganKhongXemLichSuToanHeThong(String path) {
        login("cashier");
        open(path);
        assertTrue(browser.getPageSource().contains("403") || browser.getPageSource().contains("Forbidden"));
        verifyNoInteractions(history);
    }
}
