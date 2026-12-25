package pos.automation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openqa.selenium.By;

import pos.config.PosTime;
import pos.dto.SalesReport;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Kiểm thử tự động cho US-BC-01: Chọn ngày hoặc khoảng thời gian báo cáo (AC1..AC4).
 */
class Sprint3UsBc01ReportPeriodTest extends Sprint3ReportSupport {

    @Test
    @DisplayName("US-BC-01 AC1: Mặc định hôm nay và chọn một ngày đúng ranh giới đầu/cuối ngày giờ Việt Nam")
    void chonMotNgayVaBienDauCuoiNgay() {
        LocalDate day = LocalDate.of(2026, 12, 8);
        SalesReport.Period expectedPeriod = periodOf(day, day);
        when(reports.dailySales(expectedPeriod)).thenReturn(List.of(
                new SalesReport.DailySales(day, new BigDecimal("125000.00"), 2L)));

        login("manager");
        open("/reports");

        String today = LocalDate.now(PosTime.BUSINESS_ZONE).toString();
        assertEquals(today, valueOf("#report-from"));
        assertEquals(today, valueOf("#report-to"));

        applyPeriod("2026-12-08", "2026-12-08");

        assertEquals("2026-12-08", valueOf("#report-from"));
        assertEquals("2026-12-08", valueOf("#report-to"));
        assertEquals("125.000 ₫", textOf("#report-revenue"));
        assertEquals("2", textOf("#report-count"));
        verify(reports).dailySales(expectedPeriod);
    }

    @Test
    @DisplayName("US-BC-01 AC2: Chọn nhiều ngày và kiểm tra mọi thẻ, danh sách, sản phẩm bán chạy dùng cùng kỳ")
    void chonNhieuNgayDongBoCungKy() {
        LocalDate from = LocalDate.of(2026, 12, 1);
        LocalDate to = LocalDate.of(2026, 12, 7);
        SalesReport.Period period = periodOf(from, to);

        when(reports.dailySales(period)).thenReturn(List.of(
                new SalesReport.DailySales(LocalDate.of(2026, 12, 1), new BigDecimal("100000.00"), 2L),
                new SalesReport.DailySales(LocalDate.of(2026, 12, 5), new BigDecimal("200000.00"), 3L)));
        when(reports.countProducts(period)).thenReturn(1L);
        when(reports.topProducts(period, 0, 25)).thenReturn(List.of(
                new SalesReport.ProductRow(10L, "Sữa tươi Vinamilk 1L", new BigDecimal("5"), new BigDecimal("160000.00"))));

        login("manager");
        open("/reports");
        applyPeriod("2026-12-01", "2026-12-07");

        assertEquals("300.000 ₫", textOf("#report-revenue"));
        assertEquals("5", textOf("#report-count"));
        assertEquals("60.000 ₫", textOf("#report-average"));
        assertEquals(7, driver.findElements(By.cssSelector("#daily-revenue tbody tr")).size());
        assertTrue(textOf("#top-products").contains("Sữa tươi Vinamilk 1L"));

        String reconcileHref = driver.findElement(By.linkText("Đối chiếu hóa đơn")).getDomAttribute("href");
        assertEquals("/reports/invoices?from=2026-12-01&to=2026-12-07", reconcileHref);

        // Khoảng > 31 ngày: gom nhóm biểu đồ và phân trang bảng chi tiết từng ngày
        SalesReport.Period longPeriod = periodOf(LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 5));
        when(reports.dailySales(longPeriod)).thenReturn(List.of(
                new SalesReport.DailySales(LocalDate.of(2026, 12, 1), new BigDecimal("100000.00"), 2L)));
        applyPeriod("2026-12-01", "2027-01-05");
        assertTrue(driver.getPageSource().contains("Doanh thu theo nhóm ngày"));
        assertTrue(driver.getPageSource().contains("Trang 1 / 2"));
    }

    @ParameterizedTest(name = "US-BC-01 AC3: Từ chối kỳ ngày ngược hoặc sai định dạng from={0}, to={1}")
    @CsvSource({
            "2026-12-09,2026-12-08,Ngày bắt đầu phải bằng hoặc trước ngày kết thúc.",
            "2026-12-08,'',Vui lòng nhập đủ hai ngày hợp lệ.",
            "'',2026-12-08,Vui lòng nhập đủ hai ngày hợp lệ.",
            "2026-02-29,2026-12-08,Vui lòng nhập đủ hai ngày hợp lệ.",
            "2026-04-31,2026-12-08,Vui lòng nhập đủ hai ngày hợp lệ.",
            "2026/12/08,2026-12-08,Vui lòng nhập đủ hai ngày hợp lệ.",
            "9999-01-01,9999-01-01,Vui lòng nhập đủ hai ngày hợp lệ."
    })
    void tuChoiKhoangNgayNguocVaKhongHopLe(String from, String to, String expectedError) {
        login("manager");
        open("/reports?from=" + from + "&to=" + to);

        assertTrue(driver.getPageSource().contains(expectedError));
        assertTrue(driver.findElements(By.id("report-revenue")).isEmpty());
        verifyNoInteractions(reports);
    }

    @Test
    @DisplayName("US-BC-01 AC4: Chọn kỳ không có hóa đơn hiển thị trạng thái rỗng và các chỉ số bằng 0")
    void chonKyKhongCoHoaDon() {
        login("manager");
        open("/reports?from=2020-01-01&to=2020-01-03");

        assertTrue(driver.getPageSource().contains("Không có hóa đơn hoàn tất trong kỳ"));
        assertTrue(driver.getPageSource().contains("Không có sản phẩm bán trong kỳ."));
        assertEquals("0 ₫", textOf("#report-revenue"));
        assertEquals("0", textOf("#report-count"));
        assertEquals("0 ₫", textOf("#report-average"));
        assertEquals(3, driver.findElements(By.cssSelector("#daily-revenue tbody tr")).size());
    }
}
