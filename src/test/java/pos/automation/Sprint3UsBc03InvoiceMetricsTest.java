package pos.automation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import pos.dto.SalesReport;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Kiểm thử tự động cho US-BC-03: Xem số hóa đơn và giá trị trung bình (AC1..AC3).
 */
class Sprint3UsBc03InvoiceMetricsTest extends Sprint3ReportSupport {

    @ParameterizedTest(name = "US-BC-03 AC1 & AC2: Doanh thu {0} / {1} hóa đơn -> Giá trị trung bình {2}")
    @CsvSource({
            "64000.00,1,'64.000 ₫'",
            "90000.00,2,'45.000 ₫'",
            "100000.00,3,'33.333,33 ₫'",
            "200000.00,3,'66.666,67 ₫'",
            "100.01,2,'50,01 ₫'",
            "0.00,0,'0 ₫'"
    })
    void doiChieuSoHoaDonVaGiaTriTrungBinh(String revenue, long count, String expectedAvg) {
        LocalDate day = LocalDate.of(2026, 12, 8);
        if (count > 0) {
            when(reports.dailySales(periodOf(day, day))).thenReturn(List.of(
                    new SalesReport.DailySales(day, new BigDecimal(revenue), count)));
        }

        login("manager");
        open("/reports?from=2026-12-08&to=2026-12-08");

        assertEquals(String.valueOf(count), textOf("#report-count"));
        assertEquals(expectedAvg, textOf("#report-average"));
    }

    @Test
    @DisplayName("US-BC-03 AC3: Đổi bộ lọc liên tục và đối chiếu đồng bộ số hóa đơn, trung bình, doanh thu")
    void doiBoLocLienTucDongBoBaChiSo() {
        LocalDate d1 = LocalDate.of(2026, 12, 8);
        LocalDate d2 = LocalDate.of(2026, 12, 9);
        when(reports.dailySales(periodOf(d1, d1))).thenReturn(List.of(
                new SalesReport.DailySales(d1, new BigDecimal("90000.00"), 2L)));
        when(reports.dailySales(periodOf(d1, d2))).thenReturn(List.of(
                new SalesReport.DailySales(d1, new BigDecimal("90000.00"), 2L),
                new SalesReport.DailySales(d2, new BigDecimal("210000.00"), 3L)));

        login("manager");
        open("/reports");

        applyPeriod("2026-12-08", "2026-12-08");
        assertEquals("90.000 ₫", textOf("#report-revenue"));
        assertEquals("2", textOf("#report-count"));
        assertEquals("45.000 ₫", textOf("#report-average"));

        applyPeriod("2026-12-08", "2026-12-09");
        assertEquals("300.000 ₫", textOf("#report-revenue"));
        assertEquals("5", textOf("#report-count"));
        assertEquals("60.000 ₫", textOf("#report-average"));

        applyPeriod("2020-01-01", "2020-01-01");
        assertEquals("0 ₫", textOf("#report-revenue"));
        assertEquals("0", textOf("#report-count"));
        assertEquals("0 ₫", textOf("#report-average"));

        applyPeriod("2026-12-08", "2026-12-08");
        assertEquals("90.000 ₫", textOf("#report-revenue"));
        assertEquals("2", textOf("#report-count"));
        assertEquals("45.000 ₫", textOf("#report-average"));
    }
}
