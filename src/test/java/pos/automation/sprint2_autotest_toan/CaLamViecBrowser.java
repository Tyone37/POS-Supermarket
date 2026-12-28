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
 * SCRUM-49/50/51 trên Chrome: xem doanh thu, kết thúc ca và gửi thao tác từ trang cũ.
 * Dữ liệu: ca 20 có tiền đầu ca 500.000đ, hóa đơn CASH/BANK_TRANSFER, đơn nháp 10.
 * Trạng thái ca và số liệu được mô phỏng qua repository, không ghi vào MySQL.
 * 53 ca: SCRUM-49 tóm tắt ca (17), SCRUM-50 đối soát ca (18), SCRUM-51 khóa giao dịch (18).
 */
class CaLamViecBrowser extends Sprint2Browser {
    // SCRUM-49 · Tính doanh thu ca đang mở (11 ca)
    @ParameterizedTest(name = "[{index}] Tóm tắt ca với doanh thu tiền mặt {0}, chuyển khoản {1}")
    @CsvSource({
            "0,0",
            "80000,0",
            "0,120000",
            "80000,120000",
            "120000,120000",
            "1,0",
            "0,1",
            "1,1",
            "5000,3000",
            "499999,1",
            "1000000,990000"
    })
    void tongHopCaDangMo(long cash, long bank) {
        prepareShift("OPEN");
        when(db.completedShiftInvoices(20L, 1L)).thenReturn(receipts(cash, bank));
        login("cashier");
        contains("main article.featured .money-value", vnd(cash + bank));
        if (cash == 0 && bank == 0) contains("main", "Chưa có hóa đơn trong ca");
        else assertEquals(receipts(cash, bank).size(), browser.findElements(By.cssSelector("main tbody a")).size());
    }

    // SCRUM-49 · Không tính doanh thu khi không có ca mở (2 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-49 · Không tính doanh thu khi không có ca mở - {arguments}")
    @ValueSource(strings = {
            "NONE",
            "CLOSED"
    })
    void caKhongMoKhongTinhDoanhThu(String state) {
        if (state.equals("CLOSED")) prepareShift(state);
        login("cashier");
        contains("main", "Chưa có ca đang mở");
        contains("main article.featured .money-value", "0");
        verify(db, never()).completedShiftInvoices(anyLong(), anyLong());
    }

    // SCRUM-49 · Tải lại sau khi phát sinh giao dịch (4 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-49 · Tải lại sau khi phát sinh giao dịch - {arguments}")
    @CsvSource({
            "1000,0",
            "0,2000",
            "1000,2000",
            "99999,99999"
    })
    void taiLaiTrangCaThayGiaoDichMoi(long cash, long bank) {
        prepareShift("OPEN");
        login("cashier");
        contains("main", "Chưa có hóa đơn trong ca");
        when(db.completedShiftInvoices(20L, 1L)).thenReturn(receipts(cash, bank));
        browser.navigate().refresh();
        pause();
        contains("main article.featured .money-value", vnd(cash + bank));
    }

    // SCRUM-50 · Tính tiền dự kiến và chênh lệch (10 ca)
    @ParameterizedTest(name = "[{index}] Đối soát tiền mặt {0}, chuyển khoản {1}, thực tế {2}")
    @CsvSource({
            "0,0,500000,0",
            "80000,0,580000,0",
            "0,120000,500000,0",
            "80000,120000,580000,0",
            "80000,120000,570000,-10000",
            "80000,120000,590000,10000",
            "0,0,0,-500000",
            "100000,0,0,-600000",
            "0,0,999999,499999",
            "10000,20000,509999,-1"
    })
    void xemDuKienVaChenhLech(long cash, long bank, long actual, long difference) {
        prepareShift("OPEN");
        when(db.completedShiftInvoices(20L, 1L)).thenReturn(receipts(cash, bank));
        confirmPreview("" + actual);
        assertEquals(vnd(500000 + cash) + " VNĐ", figure("Tiền mặt dự kiến"));
        assertEquals(vnd(cash + bank) + " VNĐ", figure("Doanh thu sau giảm"));
        assertEquals(vnd(difference) + " VNĐ", figure("Chênh lệch"));
        verify(db, never()).closeShift(any(), any());
    }

    // SCRUM-50 · Từ chối tiền thực tế không hợp lệ (4 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-50 · Từ chối tiền thực tế không hợp lệ - {arguments}")
    @ValueSource(strings = {
            "",
            "-1",
            "1.5",
            "10000000000000000"
    })
    void trinhDuyetChanTienKhongHopLe(String amount) {
        prepareShift("OPEN");
        login("cashier");
        click("main a[href='/shifts/close']");
        fill("#actualCash", amount);
        click("main form button[type=submit]");
        assertEquals("true", "" + browser.executeScript("return !document.querySelector('#actualCash').validity.valid"));
        verify(db, never()).closeShift(any(), any());
    }

    // SCRUM-50 · Xác nhận hoặc quay lại (4 ca)
    @ParameterizedTest(name = "[{index}] SCRUM-50 · Xác nhận hoặc quay lại - {arguments}")
    @ValueSource(strings = {
            "CLOSE",
            "BACK",
            "EDIT",
            "SALE_CHANGED"
    })
    void ketThucHoacQuayLaiTuBanXacNhan(String action) {
        prepareShift("OPEN");
        doAnswer(call -> {
            prepareShift("CLOSED");
            return null;
        }).when(db).closeShift(any(), any());
        confirmPreview("500000");
        switch (action) {
            case "BACK" -> click("main a[href='/shifts']");
            case "EDIT" -> click("main a[href='/shifts/close']");
            default -> {
                if (action.equals("SALE_CHANGED")) {
                    when(db.completedShiftInvoices(20L, 1L)).thenReturn(receipts(1000, 0));
                }
                click("main form[action='/shifts/close/confirm'] button");
            }
        }
        if (action.equals("CLOSE")) {
            contains("main", "Đã kết thúc ca");
            verify(db).closeShift(any(), any());
        } else {
            verify(db, never()).closeShift(any(), any());
            if (action.equals("SALE_CHANGED")) contains("main", "Số liệu ca đã thay đổi");
        }
    }

    // SCRUM-51 · Điều hướng khi truy cập ca đã đóng (6 ca)
    @ParameterizedTest(name = "[{index}] Ca đóng chặn {0}")
    @ValueSource(strings = {
            "/sales",
            "/sales/workspace",
            "/sales/10",
            "/sales/10/checkout",
            "/sales/10/remove/30",
            "/sales/10/cancel"
    })
    void dieuHuongVeCaKhiCaDong(String path) {
        prepareShift("CLOSED");
        prepareOrder();
        login("cashier");
        open(path);
        assertTrue(browser.getCurrentUrl().endsWith("/shifts"));
        contains("main", "Mở ca mới");
        verify(db, never()).deductStock(anyLong(), any(), any());
    }

    // SCRUM-51 · Chặn thay đổi đơn từ trang xác nhận cũ (4 ca)
    @ParameterizedTest(name = "[{index}] Trang xác nhận cũ {0}, reload {1}")
    @CsvSource({
            "/remove/30,false",
            "/cancel,false",
            "/remove/30,true",
            "/cancel,true"
    })
    void tabXacNhanCuKhongSuaDonKhiCaDaDong(String path, boolean reload) {
        prepareShift("OPEN");
        prepareOrder();
        login("cashier");
        open("/sales/10" + path);
        prepareShift("CLOSED");
        if (reload) {
            browser.navigate().refresh();
            pause();
            assertTrue(browser.getCurrentUrl().endsWith("/shifts"));
        } else {
            if (path.equals("/cancel")) fill("main [name=reason]", "Hủy ca thử");
            click("main form button[type=submit]");
            contains("main [role=alert]", "Ca đã kết thúc");
        }
        verify(db, never()).removeItem(anyLong());
        verify(db, never()).totals(anyLong(), any(), any(), any());
    }

    // SCRUM-51 · Chặn gửi thanh toán từ tab cũ (8 ca)
    @ParameterizedTest(name = "[{index}] Thanh toán muộn {0}, tiền {1}")
    @CsvSource({
            "CASH,5000",
            "CASH,10000",
            "CASH,20000",
            "BANK_TRANSFER,5000",
            "BANK_TRANSFER,10000",
            "BANK_TRANSFER,20000",
            "FAILED,CASH",
            "FAILED,BANK_TRANSFER"
    })
    void chanThanhToanTuFormCu(String method, String value) {
        prepareShift("OPEN");
        prepareOrder();
        login("cashier");
        open("/sales/10/checkout");
        prepareShift("CLOSED");
        switch (method) {
            case "CASH" -> {
                fill("#cashReceived", value);
                click("#cash-form button[type=submit]");
            }
            case "BANK_TRANSFER" -> {
                click("details.transfer-tender > summary");
                fill("#bankReceived", value);
                fill("#reference", "REF-BROWSER");
                click("#verified");
                click("form:has(#bankReceived) button[type=submit]");
            }
            default -> {
                choose("#failedMethod", value);
                click("form:has(#failedMethod) button[type=submit]");
            }
        }
        contains("main [role=alert]", "Ca đã kết thúc");
        verify(db, never()).deductStock(anyLong(), any(), any());
        verify(db, never()).paymentByKey(anyString());
    }

    private void confirmPreview(String actual) {
        login("cashier");
        click("main a[href='/shifts/close']");
        fill("#actualCash", actual);
        click("main form button[type=submit]");
        contains("main h1", "Xác nhận kết thúc ca");
    }

    private String figure(String label) {
        return text(By.xpath("//dt[normalize-space()='" + label + "']/following-sibling::dd[1]"));
    }

    private void prepareOrder() {
        var order = Map.<String, Object>of("id", 10L, "shift_id", 20L, "status", "DRAFT",
                "order_no", "DH-10", "subtotal_amount", money("5000"),
                "discount_amount", money("0"), "total_amount", money("5000"));
        when(db.order(10L, true)).thenAnswer(call -> Optional.of(new HashMap<>(order)));
        var line = new HashMap<String, Object>(Map.of("id", 30L, "product_name_snapshot", "Bánh thử",
                "quantity", money("1"), "line_total", money("5000")));
        line.put("promotion_id", null);
        when(db.items(10L)).thenReturn(List.of(line));
    }

    private List<ShiftInvoice> receipts(long cash, long bank) {
        var rows = new ArrayList<ShiftInvoice>();
        if (cash > 0) rows.add(new ShiftInvoice(91L, "HD-CASH", "Thu ngân", TIME, money("" + cash), "CASH"));
        if (bank > 0) rows.add(new ShiftInvoice(92L, "HD-BANK", "Thu ngân", TIME, money("" + bank), "BANK_TRANSFER"));
        return rows;
    }
}
