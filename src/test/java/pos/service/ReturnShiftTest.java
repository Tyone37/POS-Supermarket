package pos.service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pos.dto.ShiftInvoice;
import pos.exception.BusinessException;
import pos.repository.PosRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReturnShiftTest {
    private final PosRepository db = mock(PosRepository.class);
    private final Instant now = Instant.parse("2026-12-08T04:00:00Z");
    private final ShiftClosingService closing = new ShiftClosingService(db, Clock.fixed(now, ZoneOffset.UTC));

    @BeforeEach
    void openCashierShift() {
        when(db.account("cashier", true)).thenReturn(Optional.of(
                Map.of("id", 1L, "role_code", "CASHIER", "status", "ACTIVE")));
        when(db.employee(1)).thenReturn(Optional.of(Map.of("id", 10L)));
        var shift = Map.<String, Object>of("id", 30L, "account_id", 1L, "shift_no", "CA-30", "status", "OPEN",
                "opening_cash", new BigDecimal("500000.00"), "opened_at", Timestamp.from(now.minusSeconds(3600)));
        when(db.latestShift(10)).thenReturn(Optional.of(shift));
        when(db.shift(30)).thenReturn(Optional.of(shift));
        when(db.completedCashRefunds(30, 1)).thenReturn(new BigDecimal("10000.00"));
        when(db.completedShiftInvoices(30, 1)).thenReturn(List.of(
                new ShiftInvoice(99L, "HD-99", "Thu ngân", Timestamp.from(now),
                        new BigDecimal("70000.00"), "EXCHANGE", new BigDecimal("20000.00"))));
    }

    @Test
    void closingCountsFullExchangeRevenueButOnlyActualCashDifference() {
        var preview = closing.preview("cashier", "510000");
        assertEquals(new BigDecimal("70000.00"), preview.revenue());
        assertEquals(new BigDecimal("20000.00"), preview.cashSales());
        assertEquals(new BigDecimal("10000.00"), preview.cashRefunds());
        assertEquals(new BigDecimal("510000.00"), preview.expectedCash());
        assertEquals(0, preview.difference().signum());
    }

    @Test
    void shiftSummaryDoesNotTreatReturnCreditAsCash() {
        var summary = new ShiftService(db).summary("cashier");
        assertEquals(new BigDecimal("70000.00"), summary.revenue());
        assertEquals(new BigDecimal("20000.00"), summary.cashRevenue());
    }

    @Test
    void pendingBankWorkBlocksClosingEvenAfterThePreviewWasReviewed() {
        var reviewed = closing.preview("cashier", "510000");
        when(db.returnNeedsBankResolution(30)).thenReturn(true);
        assertThrows(BusinessException.class, () -> closing.close("cashier", reviewed));
        verify(db, never()).closeShift(any(), any());
    }
}
