package pos.automation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import pos.dto.SalesReport;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Kiểm thử tự động cho US-BC-02: Xem tổng doanh thu (AC1..AC4).
 */
class Sprint3UsBc02TotalRevenueTest extends Sprint3ReportSupport {

    @Test
    @DisplayName("US-BC-02 AC1: Đối chiếu tổng doanh thu với nhiều hóa đơn hoàn tất trong kỳ")
    void tongDoanhThuNhieuHoaDonTrongKy() {
        LocalDate d1 = LocalDate.of(2026, 12, 8);
        LocalDate d2 = LocalDate.of(2026, 12, 9);
        when(reports.dailySales(periodOf(d1, d2))).thenReturn(List.of(
                new SalesReport.DailySales(d1, new BigDecimal("100000.00"), 2L),
                new SalesReport.DailySales(d2, new BigDecimal("150000.00"), 3L)));

        login("manager");
        open("/reports?from=2026-12-08&to=2026-12-09");

        assertEquals("250.000 ₫", textOf("#report-revenue"));
        assertEquals("5", textOf("#report-count"));
    }

    @Test
    @DisplayName("US-BC-02 AC2: Hóa đơn ngoài kỳ không được cộng khi thu hẹp khoảng thời gian")
    void khongCongHoaDonNgoaiKy() {
        LocalDate d1 = LocalDate.of(2026, 12, 8);
        LocalDate d2 = LocalDate.of(2026, 12, 9);
        when(reports.dailySales(periodOf(d1, d2))).thenReturn(List.of(
                new SalesReport.DailySales(d1, new BigDecimal("50000.00"), 1L),
                new SalesReport.DailySales(d2, new BigDecimal("70000.00"), 1L)));
        when(reports.dailySales(periodOf(d1, d1))).thenReturn(List.of(
                new SalesReport.DailySales(d1, new BigDecimal("50000.00"), 1L)));

        login("manager");
        open("/reports?from=2026-12-08&to=2026-12-09");
        assertEquals("120.000 ₫", textOf("#report-revenue"));

        applyPeriod("2026-12-08", "2026-12-08");
        assertEquals("50.000 ₫", textOf("#report-revenue"));
    }

    @Test
    @DisplayName("US-BC-02 AC3: Chọn kỳ rỗng hiển thị tổng doanh thu 0 ₫")
    void kyRongHienThiKhongDong() {
        login("manager");
        open("/reports?from=2020-05-01&to=2020-05-05");

        assertEquals("0 ₫", textOf("#report-revenue"));
        assertTrue(driver.getPageSource().contains("Không có hóa đơn hoàn tất trong kỳ"));
    }

    @Test
    @DisplayName("US-BC-02 AC4: Hóa đơn có giảm giá giữ đúng tiền sau giảm, hiển thị thập phân và ghi chú nghiệp vụ")
    void doanhThuSauGiamGiaVaGhiChuNghiepVu() {
        LocalDate day = LocalDate.of(2026, 12, 10);
        when(reports.dailySales(periodOf(day, day))).thenReturn(List.of(
                new SalesReport.DailySales(day, new BigDecimal("30750.50"), 2L)));

        login("manager");
        open("/reports?from=2026-12-10&to=2026-12-10");

        assertEquals("30.750,50 ₫", textOf("#report-revenue"));
        assertTrue(driver.getPageSource().contains("Tiền bán hàng sau giảm, chưa trừ trả hàng và hoàn tiền"));
    }
}
