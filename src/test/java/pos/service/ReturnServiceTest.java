package pos.service;

import static java.util.Optional.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import pos.dto.Returns;
import pos.dto.Returns.DraftInput;
import pos.dto.Returns.LineInput;
import pos.dto.Returns.OriginalLine;
import pos.dto.Returns.Replacement;
import pos.dto.Returns.ReturnLine;
import pos.dto.Returns.Source;
import pos.dto.Returns.Status;
import pos.dto.Returns.Used;
import pos.dto.ShiftInvoice;
import pos.entity.RefundPaymentEntity;
import pos.entity.ReturnItemEntity;
import pos.entity.ReturnReceiptEntity;
import pos.exception.BusinessException;
import pos.repository.PosRepository;
import pos.repository.ReturnRepository;

class ReturnServiceTest {
    private static final long INVOICE = 10L;
    private static final long ORDER = 11L;
    private static final long RECEIPT = 12L;
    private static final long SHIFT = 13L;
    private static final long CASHIER = 21L;
    private static final long MANAGER = 22L;
    private static final long LINE = 30L;
    private static final long PRODUCT = 31L;
    private static final long REPLACEMENT = 32L;
    private static final Instant SALE_TIME = Instant.parse("2026-11-30T09:00:00Z");
    private static final Instant DAY_AFTER = SALE_TIME.plusSeconds(86_400);
    private static final String KEY = "request-abcd";

    private final ReturnRepository returns = mock(ReturnRepository.class);
    private final PosRepository pos = mock(PosRepository.class);
    private final ReturnService service = serviceAt(DAY_AFTER);
    private final OriginalLine original = new OriginalLine(LINE, PRODUCT, "P1", "Gạo", "KG", 3,
            decimal("2.000"), decimal("100.00"));
    private final ReturnItemEntity returned = new ReturnItemEntity(RECEIPT,
            new ReturnLine(original, decimal("1.000"), decimal("50.00")));

    @BeforeEach
    void availableSourceAndOpenShift() {
        when(pos.account("cashier", true)).thenReturn(of(account(CASHIER, "CASHIER", "ACTIVE")));
        when(pos.account("manager", true)).thenReturn(of(account(MANAGER, "MANAGER", "ACTIVE")));
        when(pos.account("manager", false)).thenReturn(of(account(MANAGER, "MANAGER", "ACTIVE")));
        when(pos.accountById(CASHIER)).thenReturn(of(account(CASHIER, "CASHIER", "ACTIVE")));
        when(pos.shift(SHIFT)).thenReturn(of(Map.of("id", SHIFT, "status", "OPEN", "account_id", CASHIER,
                "opening_cash", decimal("150.00"))));
        when(pos.completedCashRefunds(SHIFT, CASHIER)).thenReturn(decimal("0.00"));
        when(pos.pendingCashRefunds(SHIFT, RECEIPT)).thenReturn(decimal("0.00"));
        when(pos.employee(CASHIER)).thenReturn(of(Map.of("id", 5L)));
        when(pos.latestShift(5L)).thenReturn(of(Map.of("id", SHIFT)));
        when(pos.product(PRODUCT, true)).thenReturn(of(product(PRODUCT, "P1", "Gạo", "10.00", "8.000")));
        when(returns.lockSource(INVOICE)).thenReturn(of(source("0.00")));
        when(returns.originalLines(ORDER)).thenReturn(List.of(original));
        when(returns.items(RECEIPT)).thenReturn(List.of(returned));
    }

    @Test
    void suggestionsMatchVietnameseNamesAndMixedCaseBarcodesForActiveProducts() {
        when(pos.account("cashier", false)).thenReturn(of(account(CASHIER, "CASHIER", "ACTIVE")));
        when(pos.products(null)).thenReturn(List.of(
                Map.of("status", "ACTIVE", "name", "Bánh Chocopie", "code", "SP-080", "barcode", "BHX-B080"),
                Map.of("status", "STOPPED", "name", "Bánh Chocopie cũ", "code", "SP-081", "barcode", "BHX-B081")));

        var expected = List.of(new ReturnService.ReplacementSuggestion("SP-080", "Bánh Chocopie", null));
        assertEquals(expected, service.suggestReplacements("cashier", "banh chocopie"));
        assertEquals(expected, service.suggestReplacements("cashier", "bhx-b080"));
        assertTrue(service.suggestReplacements("cashier", "BHX-B081").isEmpty());
    }

    @Test
    void managerRejectsDraftWithReasonWithoutRefundOrInventoryMovement() {
        var receipt = receipt("50.00", "0.00", "0.00");
        when(returns.receipt(INVOICE, RECEIPT)).thenReturn(of(receipt));

        service.reject("manager", INVOICE, RECEIPT, receipt.version(), "  Hộp đã mở  ");

        assertEquals(Status.REJECTED, receipt.status());
        assertEquals("Hộp đã mở", receipt.rejectionReason());
        assertEquals(MANAGER, receipt.rejectedBy());
        assertEquals(Timestamp.from(DAY_AFTER), receipt.rejectedAt());
        assertNull(receipt.approvedBy());
        verify(returns, never()).openRefund(any(), any(), any(), any());
        verify(returns, never()).restock(any(), any(), any());
        verify(returns, never()).adjustReservation(anyLong(), any(), any());
    }

    @Test
    void rejectsWithoutReasonOrWithStaleVersionAndCannotRejectAnApprovedReceipt() {
        var receipt = receipt("50.00", "0.00", "0.00");
        when(returns.receipt(INVOICE, RECEIPT)).thenReturn(of(receipt));
        int version = receipt.version();

        assertThrows(BusinessException.class, () -> service.reject("manager", INVOICE, RECEIPT, version, "   "));
        assertThrows(BusinessException.class, () -> service.reject("manager", INVOICE, RECEIPT, version + 1, "Hộp đã mở"));
        assertEquals(Status.DRAFT, receipt.status());
        receipt.approve(MANAGER, Timestamp.from(DAY_AFTER), false);
        assertThrows(BusinessException.class, () -> service.reject("manager", INVOICE, RECEIPT, version, "Hộp đã mở"));
        assertEquals(Status.APPROVED, receipt.status());
        assertNull(receipt.rejectionReason());
    }

    @Test
    void duplicateDraftRequestReturnsSameReceiptWithoutReplacingItsLines() {
        var input = draft(new LineInput(LINE, "1", true, true, true));
        doAnswer(invocation -> {
            ReturnReceiptEntity entity = invocation.getArgument(0);
            ReflectionTestUtils.setField(entity, "id", RECEIPT);
            when(returns.existing(INVOICE, CASHIER, KEY)).thenReturn(of(entity));
            return null;
        }).when(returns).save(any());

        assertEquals(RECEIPT, service.create("cashier", INVOICE, input));
        assertEquals(RECEIPT, service.create("cashier", INVOICE, input));
        assertThrows(BusinessException.class, () -> service.create("cashier", INVOICE,
                draft(new LineInput(LINE, "2", true, true, true))));

        verify(returns, times(1)).save(any());
        verify(returns, times(1)).replaceLines(eq(RECEIPT), any(), eq(List.of()));
        verify(returns, never()).restock(any(), any(), any());
    }

    @Test
    void draftRejectsMissingInspectionAndQuantityGreaterThanHistoricalRemaining() {
        assertThrows(BusinessException.class, () -> service.create("cashier", INVOICE,
                draft(new LineInput(LINE, "1", true, false, true))));
        when(returns.completedLines(INVOICE)).thenReturn(Map.of(LINE, new Used(decimal("1.500"), decimal("75.00"))));
        assertThrows(BusinessException.class, () -> service.create("cashier", INVOICE,
                draft(new LineInput(LINE, "0.501", true, true, true))));
        verify(returns, never()).save(any());
    }

    @Test
    void approvalChecksLiveManagerAndCashierOwnershipBeforeMutation() {
        var receipt = receipt("50.00", "0.00", "0.00");
        when(pos.account("manager", false)).thenReturn(of(account(MANAGER, "MANAGER", "LOCKED")));
        assertThrows(AccessDeniedException.class, () -> service.approve("manager", INVOICE, RECEIPT, 1));
        when(pos.account("other", true)).thenReturn(of(account(23L, "CASHIER", "ACTIVE")));
        assertThrows(AccessDeniedException.class, () -> service.finish("other", INVOICE, RECEIPT, 1, null, true));
        assertEquals(Status.DRAFT, receipt.status());
        verify(returns, never()).openRefund(any(), any(), any(), any());
    }

    @Test
    void editingApprovedVersionRequiresManagerToReviewTheNewVersion() {
        var receipt = receipt("50.00", "0.00", "0.00");
        service.approve("manager", INVOICE, RECEIPT, 1);
        service.edit("cashier", INVOICE, RECEIPT, new DraftInput(null, "HD-RETURN", 1, "Đổi gạo",
                List.of(new LineInput(LINE, "0.500", true, true, true)), List.of()));

        assertEquals(Status.DRAFT, receipt.status());
        assertEquals(2, receipt.version());
        assertNull(receipt.approvedVersion());
        assertThrows(BusinessException.class, () -> service.approve("manager", INVOICE, RECEIPT, 1));
        assertThrows(BusinessException.class, () -> service.finish("cashier", INVOICE, RECEIPT, 2, null, true));
        verify(returns, never()).restock(any(), any(), any());
    }

    @Test
    void cashCompletionLocksInvoiceThenShiftAndPostsEachEffectOnceAcrossRetries() {
        var receipt = receipt("50.00", "0.00", "0.00");
        service.approve("manager", INVOICE, RECEIPT, 1);
        var refund = refund("CASH", "50.00");
        when(returns.openRefund(eq(receipt), eq("CASH"), eq(decimal("50.00")), any())).thenReturn(refund);
        clearInvocations(returns, pos);

        service.finish("cashier", INVOICE, RECEIPT, 1, null, true);
        when(pos.shift(SHIFT)).thenReturn(of(Map.of("id", SHIFT, "status", "CLOSED", "account_id", CASHIER)));
        service.finish("cashier", INVOICE, RECEIPT, 1, null, true);

        assertEquals(Status.COMPLETED, receipt.status());
        assertEquals(CASHIER, ReflectionTestUtils.getField(refund, "confirmedBy"));
        var sequence = inOrder(returns, pos);
        sequence.verify(returns).lockSource(INVOICE);
        sequence.verify(pos).shift(SHIFT);
        sequence.verify(returns).completedLines(INVOICE);
        sequence.verify(returns).openRefund(eq(receipt), eq("CASH"), eq(decimal("50.00")), any());
        sequence.verify(returns).restock(eq(returned), eq(original), any());
        verify(returns, times(1)).restock(any(), any(), any());
        verify(returns, times(1)).openRefund(any(), any(), any(), any());
        verify(pos, never()).markPaid(anyLong(), any());
    }

    @Test
    void previousConcurrentReturnMakesApprovedQuantityStaleUnderTheInvoiceLock() {
        var receipt = receipt("50.00", "0.00", "0.00");
        service.approve("manager", INVOICE, RECEIPT, 1);
        when(returns.completedLines(INVOICE)).thenReturn(Map.of(LINE, new Used(decimal("1.500"), decimal("75.00"))));

        assertThrows(BusinessException.class, () -> service.finish("cashier", INVOICE, RECEIPT, 1, null, true));
        assertEquals(Status.APPROVED, receipt.status());
        verify(returns, never()).openRefund(any(), any(), any(), any());
        verify(returns, never()).restock(any(), any(), any());
        assertEquals(Isolation.READ_COMMITTED,
                ReturnService.class.getAnnotation(Transactional.class).isolation());
    }

    @Test
    void cashierCannotFinishIfCurrentShiftClosedSinceApproval() {
        var receipt = receipt("50.00", "0.00", "0.00");
        service.approve("manager", INVOICE, RECEIPT, 1);
        when(pos.shift(SHIFT)).thenReturn(of(Map.of("id", SHIFT, "status", "CLOSED", "account_id", CASHIER)));

        assertThrows(BusinessException.class, () -> service.finish("cashier", INVOICE, RECEIPT, 1, null, true));
        assertEquals(Status.APPROVED, receipt.status());
        verify(returns, never()).openRefund(any(), any(), any(), any());
    }

    @Test
    void mixedBankConfirmationSurvivesWindowExpiryAndHasSeparateCashAndBankComponents() {
        when(returns.lockSource(INVOICE)).thenReturn(of(source("60.00")));
        var receipt = receipt("50.00", "30.00", "0.00");
        var bank = refund("BANK_TRANSFER", "30.00");
        when(returns.openRefund(eq(receipt), eq("BANK_TRANSFER"), eq(decimal("30.00")), any())).thenReturn(bank);
        when(returns.bankRefund(RECEIPT)).thenReturn(of(bank));
        var cash = refund("CASH", "20.00");
        when(returns.openRefund(eq(receipt), eq("CASH"), eq(decimal("20.00")), any())).thenReturn(cash);
        when(returns.cashReservation(RECEIPT)).thenReturn(of(cash));
        when(pos.account("other-manager", false)).thenReturn(of(account(23L, "MANAGER", "ACTIVE")));
        when(pos.account("other-manager", true)).thenReturn(of(account(23L, "MANAGER", "ACTIVE")));
        service.approve("manager", INVOICE, RECEIPT, 1);
        assertEquals(Status.BANK_PENDING, receipt.status());
        assertThrows(BusinessException.class, () -> service.finish("cashier", INVOICE, RECEIPT, 1, null, true));
        var afterDeadline = serviceAt(SALE_TIME.plusSeconds(8 * 86_400));
        afterDeadline.confirmBank("other-manager", INVOICE, RECEIPT, 1, "out-123", true);
        afterDeadline.confirmBank("manager", INVOICE, RECEIPT, 1, "OUT-123", true);
        assertThrows(BusinessException.class, () -> afterDeadline.confirmBank("manager", INVOICE, RECEIPT, 1, "NEW-ID", true));
        assertEquals(Status.BANK_PAID, receipt.status());
        assertEquals("OUT-123", bank.bankReference());
        verify(returns, never()).restock(any(), any(), any());

        afterDeadline.finish("cashier", INVOICE, RECEIPT, 1, null, true);
        afterDeadline.finish("cashier", INVOICE, RECEIPT, 1, null, true);

        assertEquals(Status.COMPLETED, receipt.status());
        assertEquals(CASHIER, ReflectionTestUtils.getField(cash, "confirmedBy"));
        assertEquals(MANAGER, receipt.approvedBy());
        assertEquals(23L, ReflectionTestUtils.getField(bank, "confirmedBy"));
        verify(returns, times(1)).openRefund(eq(receipt), eq("CASH"), eq(decimal("20.00")), any());
        verify(returns, times(1)).restock(any(), any(), any());
    }

    @Test
    void bankReservationKeepsReplacementStockAndMayOnlyBeReleasedAfterVerifyingNoTransfer() {
        when(returns.lockSource(INVOICE)).thenReturn(of(source("100.00")));
        var receipt = receipt("50.00", "50.00", "30.00");
        var bank = refund("BANK_TRANSFER", "20.00");
        when(returns.bankRefund(RECEIPT)).thenReturn(of(bank));
        replacement("30.00", "2.000");

        service.approve("manager", INVOICE, RECEIPT, 1);

        var sequence = inOrder(returns, pos);
        sequence.verify(pos).product(PRODUCT, true);
        sequence.verify(pos).product(REPLACEMENT, true);
        sequence.verify(returns).adjustReservation(eq(REPLACEMENT), eq(decimal("1.000")), any());
        sequence.verify(returns).openRefund(eq(receipt), eq("BANK_TRANSFER"), eq(decimal("20.00")), any());
        assertThrows(BusinessException.class, () -> service.releaseBank("manager", INVOICE, RECEIPT, 1, false));
        service.releaseBank("manager", INVOICE, RECEIPT, 1, true);
        assertEquals(Status.DRAFT, receipt.status());
        assertEquals(2, receipt.version());
        assertEquals("FAILED", ReflectionTestUtils.getField(bank, "status"));
        assertEquals(MANAGER, ReflectionTestUtils.getField(bank, "releasedBy"));
        verify(returns).adjustReservation(eq(REPLACEMENT), eq(decimal("-1.000")), any());
        verify(returns, never()).restock(any(), any(), any());
    }

    private void prepareExchangeInvoice() {
        when(pos.createOrder(eq(SHIFT), anyString(), eq("exchange:12"), any())).thenReturn(40L);
        var replacementOrderLine = Map.<String, Object>of("id", 41L, "product_id", REPLACEMENT,
                "quantity", decimal("1.000"), "product_code_snapshot", "P2");
        when(pos.invoiceItems(40L)).thenReturn(List.of(replacementOrderLine));
        when(pos.createPayment(eq(40L), eq("EXCHANGE"), eq("SUCCESS"), any(), any(), any(), anyString(),
                isNull(), eq(CASHIER), any())).thenReturn(42L);
        when(pos.createInvoice(eq(40L), eq(42L), eq(CASHIER), anyString(), any())).thenReturn(43L);
    }

    @ParameterizedTest(name = "cash {0}, verified {1}, accepted {2}")
    @CsvSource({"304999,true,false", "305000,true,true", "305001,true,false",
            "305000,false,false", "'',true,false", "-1,true,false"})
    void verifiesExchangeCashBeforePosting(String received, boolean verified, boolean accepted) {
        var line = new OriginalLine(LINE, PRODUCT, "P1", "Gạo", "KG", 3,
                decimal("1.000"), decimal("115000.00"));
        var item = new ReturnItemEntity(RECEIPT, new ReturnLine(line, decimal("1.000"), decimal("115000.00")));
        when(returns.lockSource(INVOICE)).thenReturn(of(new Source(INVOICE, "HD-RETURN", ORDER,
                Timestamp.from(SALE_TIME), decimal("115000.00"), decimal("0.00"))));
        when(returns.originalLines(ORDER)).thenReturn(List.of(line));
        when(returns.items(RECEIPT)).thenReturn(List.of(item));
        var receipt = receipt("115000.00", "0.00", "420000.00");
        replacement("420000.00", "2.000");
        prepareExchangeInvoice();
        service.approve("manager", INVOICE, RECEIPT, 1);

        if (accepted) {
            service.finish("cashier", INVOICE, RECEIPT, 1, received, verified);
            assertEquals(Status.COMPLETED, receipt.status());
            verify(returns).restock(eq(item), eq(line), any());
            verify(pos).deductStock(eq(REPLACEMENT), eq(decimal("1.000")), any());
            verify(pos).createPayment(eq(40L), eq("EXCHANGE"), eq("SUCCESS"), eq(decimal("305000.00")),
                    eq(decimal("305000.00")), eq(BigDecimal.ZERO), eq("exchange:12"), isNull(), eq(CASHIER), any());
            verify(pos).createInvoice(eq(40L), eq(42L), eq(CASHIER), anyString(), any());
            return;
        }

        var error = assertThrows(BusinessException.class,
                () -> service.finish("cashier", INVOICE, RECEIPT, 1, received, verified));
        assertEquals(verified ? "Nhập đúng số tiền mặt chênh lệch của phiếu."
                : "Thu ngân phải xác nhận tiền mặt thực tế.", error.getMessage());
        assertEquals(Status.APPROVED, receipt.status());
        verify(returns, never()).restock(any(), any(), any());
        verify(returns, never()).openRefund(any(), any(), any(), any());
        verify(pos, never()).deductStock(anyLong(), any(), any());
        verify(pos, never()).createOrder(anyLong(), any(), any(), any());
        verify(pos, never()).createPayment(anyLong(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(pos, never()).createInvoice(anyLong(), anyLong(), anyLong(), any(), any());
    }

    @Test
    void exchangeCreatesFullInvoiceWithOnlyCashDifferenceAsTender() {
        var receipt = receipt("50.00", "0.00", "80.00");
        replacement("80.00", "2.000");
        prepareExchangeInvoice();

        service.approve("manager", INVOICE, RECEIPT, 1);
        assertThrows(BusinessException.class, () -> service.finish("cashier", INVOICE, RECEIPT, 1, "80.00", true));
        service.finish("cashier", INVOICE, RECEIPT, 1, "30.00", true);

        assertEquals(Status.COMPLETED, receipt.status());
        verify(pos).totals(40L, decimal("80.00"), BigDecimal.ZERO, decimal("80.00"));
        verify(pos).createPayment(eq(40L), eq("EXCHANGE"), eq("SUCCESS"), eq(decimal("30.00")),
                eq(decimal("30.00")), eq(BigDecimal.ZERO), eq("exchange:12"), isNull(), eq(CASHIER), any());
        verify(returns).recordExchange(RECEIPT, 43L,
                new Returns.Settlement(decimal("50.00"), decimal("0.00"), decimal("30.00"), decimal("0.00"), decimal("0.00")));
        verify(pos).deductStock(eq(REPLACEMENT), eq(decimal("1.000")), any());
        verify(returns, never()).openRefund(any(), any(), any(), any());
    }

    @Test
    void unavailableReplacementStopsBeforeCashOrInventoryEffects() {
        var receipt = receipt("50.00", "0.00", "80.00");
        replacement("80.00", "2.000");
        service.approve("manager", INVOICE, RECEIPT, 1);
        when(pos.product(REPLACEMENT, true)).thenReturn(of(product(REPLACEMENT, "P2", "Sữa", "80.00", "0.000")));

        var failure = assertThrows(BusinessException.class,
                () -> service.finish("cashier", INVOICE, RECEIPT, 1, "30.00", true));
        assertTrue(failure.getMessage().contains("tồn kho"));
        assertEquals(Status.APPROVED, receipt.status());
        verify(returns, never()).restock(any(), any(), any());
        verify(returns, never()).openRefund(any(), any(), any(), any());
        verify(pos, never()).createOrder(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void drawerAvailabilityAccountsForReservationsFromOtherInvoicesBeforeCashPayout() {
        var receipt = receipt("50.00", "0.00", "0.00");
        service.approve("manager", INVOICE, RECEIPT, 1);
        when(pos.completedCashRefunds(SHIFT, CASHIER)).thenReturn(decimal("26.00"));
        when(pos.pendingCashRefunds(SHIFT, RECEIPT)).thenReturn(decimal("75.00"));

        var failure = assertThrows(BusinessException.class,
                () -> service.finish("cashier", INVOICE, RECEIPT, 1, null, true));

        assertTrue(failure.getMessage().contains("Tiền mặt khả dụng"));
        assertEquals(Status.APPROVED, receipt.status());
        verify(returns, never()).openRefund(any(), any(), any(), any());
        verify(returns, never()).restock(any(), any(), any());
    }

    @Test
    void mixedBankRefundCannotBeReservedWhenItsCashPortionIsUnavailable() {
        when(returns.lockSource(INVOICE)).thenReturn(of(source("60.00")));
        var receipt = receipt("50.00", "30.00", "0.00");
        when(pos.pendingCashRefunds(SHIFT, RECEIPT)).thenReturn(decimal("131.00"));

        assertThrows(BusinessException.class, () -> service.approve("manager", INVOICE, RECEIPT, 1));

        assertEquals(Status.DRAFT, receipt.status());
        verify(returns, never()).openRefund(any(), any(), any(), any());
        verify(returns, never()).adjustReservation(anyLong(), any(), any());
    }

    @Test
    void cashAvailabilityUsesOnlyTheExchangeCashLeg() {
        var receipt = receipt("50.00", "0.00", "0.00");
        service.approve("manager", INVOICE, RECEIPT, 1);
        var exchangeInvoice = new ShiftInvoice(9L, "HD-9", "Thu ngân", Timestamp.from(DAY_AFTER),
                decimal("90.00"), "EXCHANGE", decimal("30.00"));
        when(pos.completedShiftInvoices(SHIFT, CASHIER)).thenReturn(List.of(exchangeInvoice));
        when(pos.completedCashRefunds(SHIFT, CASHIER)).thenReturn(decimal("131.00"));

        assertThrows(BusinessException.class, () -> service.finish("cashier", INVOICE, RECEIPT, 1, null, true));
        assertEquals(Status.APPROVED, receipt.status());
        verify(returns, never()).openRefund(any(), any(), any(), any());
    }

    @Test
    void zeroValueReturnRestocksWithoutCreatingPayment() {
        var free = new OriginalLine(LINE, PRODUCT, "P1", "Gạo", "KG", 3, decimal("2.000"), decimal("0.00"));
        var freePiece = new ReturnItemEntity(RECEIPT, new ReturnLine(free, decimal("1.000"), decimal("0.00")));
        when(returns.lockSource(INVOICE)).thenReturn(of(new Source(INVOICE, "HD-FREE", ORDER, Timestamp.from(SALE_TIME),
                decimal("0.00"), decimal("0.00"))));
        when(returns.originalLines(ORDER)).thenReturn(List.of(free));
        when(returns.items(RECEIPT)).thenReturn(List.of(freePiece));
        var receipt = receipt("0.00", "0.00", "0.00");

        service.approve("manager", INVOICE, RECEIPT, 1);
        service.finish("cashier", INVOICE, RECEIPT, 1, null, false);

        assertEquals(Status.COMPLETED, receipt.status());
        verify(returns).restock(eq(freePiece), eq(free), any());
        verify(returns, never()).openRefund(any(), any(), any(), any());
    }

    private ReturnService serviceAt(Instant time) {
        return new ReturnService(returns, pos, Clock.fixed(time, ZoneOffset.UTC));
    }

    private Source source(String bankFunding) {
        return new Source(INVOICE, "HD-RETURN", ORDER, Timestamp.from(SALE_TIME), decimal("100.00"), decimal(bankFunding));
    }

    private DraftInput draft(LineInput line) {
        return new DraftInput(KEY, "HD-RETURN", null, "Khách mua nhầm", List.of(line), List.of());
    }

    private ReturnReceiptEntity receipt(String amount, String bank, String replacementTotal) {
        var entity = new ReturnReceiptEntity("PT-12", INVOICE, CASHIER, SHIFT, KEY, "hash", Timestamp.from(DAY_AFTER));
        ReflectionTestUtils.setField(entity, "id", RECEIPT);
        entity.revise("Khách mua nhầm", decimal(amount), decimal(bank), decimal(replacementTotal));
        when(returns.receipt(INVOICE, RECEIPT)).thenReturn(of(entity));
        return entity;
    }

    private RefundPaymentEntity refund(String method, String amount) {
        return new RefundPaymentEntity(RECEIPT, SHIFT, method, decimal(amount), "REFUND-12", Timestamp.from(DAY_AFTER));
    }

    private void replacement(String price, String stock) {
        when(returns.replacements(RECEIPT)).thenReturn(List.of(new Replacement(REPLACEMENT, "P2", "Sữa", "P2-BAR",
                "KG", decimal("1.000"), decimal(price), decimal(price))));
        when(pos.product(REPLACEMENT, true)).thenReturn(of(product(REPLACEMENT, "P2", "Sữa", price, stock)));
    }

    private static Map<String, Object> product(long id, String code, String name, String price, String stock) {
        return Map.of("id", id, "code", code, "name", name, "barcode", code + "-BAR", "unit_code", "KG",
                "quantity_scale", 3, "sale_price", decimal(price), "stock_quantity", decimal(stock),
                "reserved_quantity", decimal("0.000"), "status", "ACTIVE");
    }

    private static Map<String, Object> account(long id, String role, String status) {
        return Map.of("id", id, "status", status, "role_code", role);
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}
