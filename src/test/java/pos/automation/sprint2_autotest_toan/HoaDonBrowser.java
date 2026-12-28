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
 * SCRUM-45/46 trên Chrome: nhập mã, chọn bộ lọc, phân trang và kiểm tra bản in.
 * Fixture có hóa đơn tiền mặt/chuyển khoản, đã phát hành/đã hủy của hai người lập.
 * Bản in lấy snapshot giá, dòng hàng và giảm giá. Không gửi dữ liệu ra máy in.
 * 34 ca: SCRUM-45 tra cứu hóa đơn (18), SCRUM-46 xem trước bản in (16).
 */
class HoaDonBrowser extends Sprint2Browser {
    private static final String SEARCH = "main form[action='/invoices']";

    // SCRUM-45 · Lọc hóa đơn từ biểu mẫu (14 ca)
    @ParameterizedTest(name = "[{index}] Tra hóa đơn: {0}, {1}, {2}, {3}")
    @CsvSource({
            "manager,'','','',3",
            "cashier,'','','',2",
            "admin,'','','',3",
            "manager,HD-A,'','',1",
            "manager,HD-Z,'','',0",
            "manager,'',CASH,'',2",
            "manager,'',BANK_TRANSFER,'',1",
            "manager,'','',ISSUED,2",
            "manager,'','',VOID,1",
            "manager,HD-A,CASH,ISSUED,1",
            "manager,HD-A,BANK_TRANSFER,ISSUED,0",
            "cashier,HD-B,'','',0",
            "admin,HD-B,BANK_TRANSFER,ISSUED,1",
            "cashier,HD-C,CASH,VOID,1"
    })
    void locHoaDonBangForm(String role, String code, String method, String state, int expected) {
        fixtureSearch(List.of(new Receipt(1, "HD-A", "CASH", "ISSUED", 1),
                new Receipt(2, "HD-B", "BANK_TRANSFER", "ISSUED", 8),
                new Receipt(3, "HD-C", "CASH", "VOID", 1)));
        login(role);
        open("/invoices");
        if (!code.isEmpty()) fill("#code", " " + code + " ");
        if (!method.isEmpty()) choose("#method", method);
        if (!state.isEmpty()) choose("#status", state);
        click(SEARCH + " button[type=submit]");
        wait.until(driver -> java.net.URI.create(driver.getCurrentUrl()).getRawQuery() != null);
        assertEquals(expected, browser.findElements(By.cssSelector("main tbody tr")).size());
        if (expected == 0) contains("main", "Không có hóa đơn phù hợp");
        if (expected == 1 && !code.isBlank()) contains("main tbody", code);
        verify(invoices, atLeastOnce()).search(eq(new InvoiceSearch.Query(code, method, state,
                role.equals("cashier") ? 1L : null, 0)), eq(21));
    }

    // SCRUM-45 · Phân trang hóa đơn (4 ca)
    @ParameterizedTest(name = "[{index}] Tra hóa đơn: phân trang với {0} hóa đơn")
    @ValueSource(ints = {
            0,
            1,
            20,
            21
    })
    void phanTrangHoaDon(int total) {
        fixtureSearch(java.util.stream.IntStream.rangeClosed(1, total)
                .mapToObj(id -> new Receipt(id, "HD-" + id, "CASH", "ISSUED", 1)).toList());
        login("manager");
        open("/invoices");
        assertEquals(Math.min(20, total), browser.findElements(By.cssSelector("main tbody tr")).size());
        if (total == 21) {
            click("a[href*='page=1']");
            contains("main tbody", "HD-21");
            assertEquals(1, browser.findElements(By.cssSelector("main tbody tr")).size());
            click("a[href*='page=0']");
            wait.until(driver -> driver.getCurrentUrl().contains("page=0"));
            assertEquals(20, browser.findElements(By.cssSelector("main tbody tr")).size());
        } else {
            assertTrue(browser.findElements(By.cssSelector("a[href*='page=1']")).isEmpty());
        }
    }

    // SCRUM-46 · Đối chiếu dữ liệu trên bản in (16 ca)
    @ParameterizedTest(name = "[{index}] Bản in: {0}, {1}, giảm {2}, SL {3}")
    @CsvSource({
            "cashier,CASH,0,1,ISSUED",
            "cashier,CASH,500,2,ISSUED",
            "cashier,CASH,1500,3,ISSUED",
            "cashier,CASH,0,4,VOID",
            "cashier,BANK_TRANSFER,0,1,ISSUED",
            "cashier,BANK_TRANSFER,500,2,ISSUED",
            "manager,CASH,0,1,ISSUED",
            "manager,CASH,500,2,ISSUED",
            "manager,CASH,1500,3,VOID",
            "manager,BANK_TRANSFER,0,1,ISSUED",
            "manager,BANK_TRANSFER,500,2,VOID",
            "manager,BANK_TRANSFER,1000,4,ISSUED",
            "admin,CASH,0,1,ISSUED",
            "admin,CASH,1500,3,VOID",
            "admin,BANK_TRANSFER,0,2,ISSUED",
            "admin,BANK_TRANSFER,500,2,VOID"
    })
    void banInHienDungDuLieuDaLuu(String role, String method, int discount, int quantity, String state) {
        long total = 5000L * quantity - discount;
        var invoice = new HashMap<String, Object>(Map.of(
                "issued_by", 1L, "order_id", 10L, "invoice_no", "HD-IN-22", "issued_at", TIME,
                "cashier_name", "Thu ngân", "method", method, "status", state,
                "subtotal_amount", money("" + quantity * 5000L),
                "discount_amount", money("" + discount), "total_amount", money("" + total)));
        invoice.put("amount_received", money("" + total));
        invoice.put("change_amount", money("0"));
        if (method.equals("BANK_TRANSFER")) invoice.put("bank_reference", "REF-IN-22");
        when(db.invoice(22L)).thenReturn(Optional.of(invoice));
        when(db.invoiceItems(10L)).thenReturn(List.of(Map.of("product_code_snapshot", "SP40",
                "product_name_snapshot", "Bánh thử", "unit_code_snapshot", "CAI",
                "quantity", money("" + quantity), "unit_price", money("5000"),
                "discount_amount", money("" + discount), "line_total", money("" + total))));
        login(role);
        open("/invoices/22/print");
        contains(".invoice-heading", "HD-IN-22");
        contains("tbody", "Bánh thử");
        assertEquals("" + quantity, text("tbody td:nth-child(2)"));
        contains("dd.grand-total", vnd(total) + ",00");
        contains("body", method.equals("CASH") ? "Tiền mặt" : "REF-IN-22");
        assertEquals(state.equals("VOID"), !browser.findElements(By.cssSelector(".void-mark")).isEmpty());
        assertTrue(browser.findElement(By.cssSelector("[data-print-invoice]")).isDisplayed());
    }

    private void fixtureSearch(List<Receipt> rows) {
        when(invoices.search(any(), anyInt())).thenAnswer(call -> {
            InvoiceSearch.Query q = call.getArgument(0);
            int limit = call.getArgument(1);
            return rows.stream().filter(r -> q.code().isEmpty() || r.code().contains(q.code()))
                    .filter(r -> q.method().isEmpty() || r.method().equals(q.method()))
                    .filter(r -> q.status().isEmpty() || r.state().equals(q.status()))
                    .filter(r -> q.issuedBy() == null || r.issuer() == q.issuedBy())
                    .skip(q.offset()).limit(limit)
                    .map(r -> new InvoiceSearch.Row(r.id(), r.code(), TIME, "Thu ngân",
                            r.method(), r.state(), money("5000"))).toList();
        });
    }

    private record Receipt(long id, String code, String method, String state, long issuer) {
    }
}
