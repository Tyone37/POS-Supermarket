package pos.automation;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import pos.dto.SalesReport;
import pos.repository.SalesReportRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Kiểm thử tự động cho US-BC-06: Đối chiếu báo cáo với hóa đơn nguồn (AC1..AC4).
 */
class Sprint3UsBc06InvoiceReconciliationTest extends Sprint3ReportSupport {

    @Test
    @DisplayName("US-BC-06 AC1 & AC3: Mở danh sách nguồn nhiều ca, phân trang, bộ lọc rỗng và cộng tổng khớp doanh thu")
    void moDanhSachNguonNhieuCaVaCongTongKhopDoanhThu() {
        LocalDate from = LocalDate.of(2026, 12, 8);
        LocalDate to = LocalDate.of(2026, 12, 9);
        SalesReport.Period period = periodOf(from, to);

        List<SalesReport.InvoiceRow> page0 = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        Timestamp t = Timestamp.from(Instant.parse("2026-12-08T02:00:00Z"));
        for (int i = 1; i <= 25; i++) {
            BigDecimal amt = new BigDecimal("10000.00");
            total = total.add(amt);
            page0.add(new SalesReport.InvoiceRow((long) i, "HD-" + i, t,
                    i % 2 == 0 ? "Thu ngân 2" : "Thu ngân 1",
                    i % 2 == 0 ? "CA-02" : "CA-01", amt));
        }
        List<SalesReport.InvoiceRow> page1 = List.of(
                new SalesReport.InvoiceRow(26L, "HD-26", t, "Thu ngân 3", "CA-03", new BigDecimal("50000.00")));
        total = total.add(new BigDecimal("50000.00"));

        when(reports.dailySales(period)).thenReturn(List.of(new SalesReport.DailySales(from, total, 26L)));
        when(reports.aggregate(period)).thenReturn(new SalesReportRepository.Aggregate(total, 26L));
        when(reports.invoices(period, 0, 25)).thenReturn(page0);
        when(reports.invoices(period, 25, 25)).thenReturn(page1);

        login("manager");
        open("/reports?from=2026-12-08&to=2026-12-09");
        driver.findElement(By.linkText("Đối chiếu hóa đơn")).click();
        wait.until(d -> d.getCurrentUrl().contains("/reports/invoices"));

        assertEquals("300.000 ₫", textOf("#report-revenue"));
        assertEquals("26", textOf("#report-count"));
        assertTrue(driver.getPageSource().contains("CA-01"));
        assertTrue(driver.getPageSource().contains("CA-02"));

        BigDecimal summed = sumCurrentInvoiceRows();
        int counted = driver.findElements(By.cssSelector("table tbody tr")).size();
        assertEquals(25, counted);

        driver.findElement(By.linkText("Trang sau")).click();
        wait.until(d -> d.getCurrentUrl().contains("page=1"));
        assertTrue(driver.getPageSource().contains("CA-03"));
        assertEquals("300.000 ₫", textOf("#report-revenue"));

        summed = summed.add(sumCurrentInvoiceRows());
        counted += driver.findElements(By.cssSelector("table tbody tr")).size();

        assertEquals(0, total.compareTo(summed));
        assertEquals(26, counted);

        // Bộ lọc rỗng trên /reports/invoices
        applyPeriod("2020-01-01", "2020-01-01");
        assertTrue(driver.getPageSource().contains("Không có hóa đơn hoàn tất trong kỳ"));
        assertTrue(driver.findElements(By.cssSelector("table tbody tr")).isEmpty());
    }

    @Test
    @DisplayName("US-BC-06 AC2: Mở chi tiết hóa đơn nguồn, đối chiếu dòng hàng và số tiền lịch sử")
    void moChiTietHoaDonDoiChieuDongHangVaLichSu() {
        LocalDate day = LocalDate.of(2026, 12, 8);
        SalesReport.Period period = periodOf(day, day);
        Timestamp issuedAt = Timestamp.from(Instant.parse("2026-12-08T02:15:00Z"));
        BigDecimal invoiceTotal = new BigDecimal("85000.00");

        when(reports.aggregate(period)).thenReturn(new SalesReportRepository.Aggregate(invoiceTotal, 1L));
        when(reports.invoices(period, 0, 25)).thenReturn(List.of(
                new SalesReport.InvoiceRow(12L, "HD-12", issuedAt, "Thu ngân 1", "CA-01", invoiceTotal)));

        Map<String, Object> invoiceMap = new LinkedHashMap<>();
        invoiceMap.put("id", 12L);
        invoiceMap.put("order_id", 100L);
        invoiceMap.put("invoice_no", "HD-12");
        invoiceMap.put("issued_at", issuedAt);
        invoiceMap.put("cashier_name", "Thu ngân 1");
        invoiceMap.put("cashier_account_id", 1L);
        invoiceMap.put("method", "CASH");
        invoiceMap.put("status", "ISSUED");
        invoiceMap.put("subtotal", new BigDecimal("100000.00"));
        invoiceMap.put("discount_amount", new BigDecimal("15000.00"));
        invoiceMap.put("total_amount", invoiceTotal);
        invoiceMap.put("amount_received", new BigDecimal("100000.00"));
        invoiceMap.put("change_amount", new BigDecimal("15000.00"));
        invoiceMap.put("bank_reference", null);

        Map<String, Object> lineItem = new LinkedHashMap<>();
        lineItem.put("product_name_snapshot", "Sữa tươi Vinamilk 1L");
        lineItem.put("product_code_snapshot", "SP001");
        lineItem.put("unit_code_snapshot", "HOP");
        lineItem.put("product_name", "Sữa tươi Vinamilk 1L");
        lineItem.put("product_code", "SP001");
        lineItem.put("unit_code", "HOP");
        lineItem.put("quantity", new BigDecimal("2"));
        lineItem.put("unit_price", new BigDecimal("50000.00"));
        lineItem.put("discount_amount", new BigDecimal("15000.00"));
        lineItem.put("line_total", invoiceTotal);

        when(posRepository.invoice(12L)).thenReturn(Optional.of(invoiceMap));
        when(posRepository.items(100L)).thenReturn(List.of(lineItem));

        login("manager");
        open("/reports/invoices?from=2026-12-08&to=2026-12-08");
        driver.findElement(By.linkText("HD-12")).click();
        wait.until(d -> d.getCurrentUrl().endsWith("/invoices/12"));

        String page = driver.getPageSource();
        assertTrue(page.contains("HD-12"));
        assertTrue(page.contains("Thu ngân 1"));
        assertTrue(page.contains("Sữa tươi Vinamilk 1L"));
        assertTrue(page.contains("85.000") || page.contains("85,000"));
    }

    @Test
    @DisplayName("US-BC-06 AC4: Chặn truy cập trực tiếp bằng CASHIER, ADMIN và người dùng chưa đăng nhập")
    void chanTruyCapTrucTiepKhongDuQuyen() {
        // Chưa đăng nhập -> chuyển về /login
        open("/reports/invoices?from=2026-12-08&to=2026-12-08");
        wait.until(d -> d.getCurrentUrl().contains("/login"));
        assertTrue(driver.getCurrentUrl().contains("/login"));

        // CASHIER bị chặn 403
        login("cashier");
        open("/reports");
        assertTrue(driver.findElements(By.id("report-revenue")).isEmpty());
        open("/reports/invoices?from=2026-12-08&to=2026-12-08");
        assertTrue(driver.findElements(By.id("report-revenue")).isEmpty());
        verifyNoInteractions(reports);

        // ADMIN bị chặn 403
        driver.manage().deleteAllCookies();
        login("admin");
        open("/reports");
        assertTrue(driver.findElements(By.id("report-revenue")).isEmpty());
        open("/reports/invoices?from=2026-12-08&to=2026-12-08");
        assertTrue(driver.findElements(By.id("report-revenue")).isEmpty());
        verifyNoInteractions(reports);
    }
}
