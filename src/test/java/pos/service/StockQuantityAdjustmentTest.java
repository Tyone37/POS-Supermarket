package pos.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pos.config.TransferSettings;
import pos.exception.BusinessException;
import pos.repository.PosRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StockQuantityAdjustmentTest {
    private PosRepository db;
    private SaleService sales;
    private Map<String, Object> product;
    private Map<String, Object> line;
    private Map<String, Object> order;
    private List<Map<String, Object>> items;

    @BeforeEach void setup() {
        db = mock(PosRepository.class);
        sales = new SaleService(db, new TransferSettings("970422", "123456", "DEMO"));
        when(db.account("cashier", true)).thenReturn(Optional.of(Map.of("id", 1L, "role_code", "CASHIER", "status", "ACTIVE")));
        order = new HashMap<>(Map.of("id", 10L, "shift_id", 20L, "status", "DRAFT", "discount_mode", "NONE"));
        when(db.order(10, true)).thenReturn(Optional.of(order));
        when(db.shift(20)).thenReturn(Optional.of(Map.of("id", 20L, "account_id", 1L, "status", "OPEN")));
        product = new HashMap<>(Map.of("id", 40L, "name", "P1", "status", "ACTIVE", "quantity_scale", 0,
                "sale_price", new BigDecimal("5000.00"), "stock_quantity", new BigDecimal("5"), "reserved_quantity", BigDecimal.ZERO));
        when(db.product(40, true)).thenReturn(Optional.of(product));
        line = new HashMap<>(Map.of("id", 30L, "product_id", 40L, "quantity", BigDecimal.TEN,
                "unit_price", new BigDecimal("5000.00"), "discount_amount", BigDecimal.ZERO,
                "line_total", new BigDecimal("50000.00")));
        items = new ArrayList<>(List.of(line));
        when(db.items(10)).thenAnswer(a -> List.copyOf(items));
        doAnswer(a -> {
            line.put("quantity", a.getArgument(1)); line.put("discount_amount", a.getArgument(2));
            line.put("line_total", a.getArgument(3)); return null;
        }).when(db).updateItemPromotion(eq(30L), any(), any(), any(), any(), any(), any());
        doAnswer(a -> {
            order.put("subtotal_amount", a.getArgument(1)); order.put("discount_amount", a.getArgument(2));
            order.put("total_amount", a.getArgument(3)); return null;
        }).when(db).totals(eq(10L), any(), any(), any());
        doAnswer(a -> { items.remove(line); return null; }).when(db).removeItem(30);
    }

    private void money(String expected, Object actual) {
        assertEquals(0, new BigDecimal(expected).compareTo((BigDecimal) actual));
    }
    private void noCartWrites() {
        verify(db, never()).removeItem(anyLong());
        verify(db, never()).updateItemPromotion(anyLong(), any(), any(), any(), any(), any(), any());
        verify(db, never()).totals(anyLong(), any(), any(), any());
    }

    @Test void decreaseStaleTenItemCartToFiveAndRecalculate25000() {
        var result = sales.quantity("cashier", 10, 30, "9", false);
        money("5", result.quantity()); money("5", line.get("quantity"));
        money("25000", order.get("total_amount"));
        assertFalse(result.confirmationRequired());
        assertTrue(result.message().contains("10 xuống 5"));
        verify(db).product(40, true);
        verify(db, never()).deductStock(anyLong(), any(), any());
        verify(db, never()).movement(any(), any());
    }
    @Test void reservedStockIsExcludedFromAvailableQuantity() {
        product.put("stock_quantity", new BigDecimal("8")); product.put("reserved_quantity", new BigDecimal("3"));
        sales.quantity("cashier", 10, 30, "9", false);
        money("5", line.get("quantity")); money("25000", order.get("total_amount"));
    }
    @Test void requestedReductionBelowStockIsKept() {
        var result = sales.quantity("cashier", 10, 30, "4", false);
        money("4", line.get("quantity")); money("20000", order.get("total_amount")); assertNull(result.message());
    }
    @Test void reductionExactlyAtStockNeedsNoAdjustmentNotice() {
        var result = sales.quantity("cashier", 10, 30, "5", false);
        money("5", result.quantity()); assertNull(result.message());
    }
    @Test void increaseBeyondStockIsRejectedAndDoesNotClamp() {
        assertThrows(BusinessException.class, () -> sales.quantity("cashier", 10, 30, "11", false));
        noCartWrites(); money("10", line.get("quantity"));
    }
    @Test void unchangedStaleQuantityCannotBypassStockValidation() {
        assertThrows(BusinessException.class, () -> sales.quantity("cashier", 10, 30, "10", false));
        noCartWrites();
    }
    @Test void soldOutReductionRequiresConfirmationAndKeepsLine() {
        product.put("stock_quantity", BigDecimal.ZERO); line.put("quantity", new BigDecimal("2"));
        var result = sales.quantity("cashier", 10, 30, "1", false);
        assertTrue(result.confirmationRequired()); assertTrue(result.message().contains("hết hàng"));
        money("2", line.get("quantity")); noCartWrites();
    }
    @Test void confirmationFlagOnPositiveQuantityCannotSilentlyDeleteSoldOutLine() {
        product.put("stock_quantity", BigDecimal.ZERO);
        assertTrue(sales.quantity("cashier", 10, 30, "9", true).confirmationRequired()); noCartWrites();
    }
    @Test void reservedAllStockAlsoRequiresConfirmation() {
        product.put("reserved_quantity", new BigDecimal("5"));
        assertTrue(sales.quantity("cashier", 10, 30, "9", false).confirmationRequired()); noCartWrites();
    }
    @Test void confirmedZeroDeletesLineAndRecalculatesEmptyCart() {
        product.put("stock_quantity", BigDecimal.ZERO);
        var result = sales.quantity("cashier", 10, 30, "0", true);
        assertFalse(result.confirmationRequired()); assertTrue(items.isEmpty()); money("0", order.get("total_amount"));
        verify(db).removeItem(30); verify(db, never()).deductStock(anyLong(), any(), any());
    }
    @Test void unconfirmedZeroStillCannotDelete() {
        assertThrows(BusinessException.class, () -> sales.quantity("cashier", 10, 30, "0", false)); noCartWrites();
    }
    @Test void fractionalAvailabilityUsesProductPrecision() {
        product.put("quantity_scale", 3); product.put("stock_quantity", new BigDecimal("5.234"));
        product.put("reserved_quantity", new BigDecimal("1.111"));
        sales.quantity("cashier", 10, 30, "9", false);
        money("4.123", line.get("quantity")); money("20615", order.get("total_amount"));
    }
    @Test void insufficientMinimumSaleUnitRequiresConfirmationInsteadOfInvalidFraction() {
        product.put("quantity_scale", 3); product.put("stock_quantity", new BigDecimal("0.500"));
        var adjusted = sales.quantity("cashier", 10, 30, "9", false);
        assertFalse(adjusted.confirmationRequired());
        money("0.500", line.get("quantity")); money("2500", order.get("total_amount"));

        product.put("quantity_scale", 0); product.put("stock_quantity", new BigDecimal("0.500"));
        line.put("quantity", new BigDecimal("5"));
        assertTrue(sales.quantity("cashier", 10, 30, "4", false).confirmationRequired());
    }
    @Test void automaticDiscountIsRecalculatedUsingAdjustedQuantity() {
        when(db.activePromotionForProduct(eq(40L), any())).thenReturn(Optional.of(Map.of("id", 7L,
                "code", "AUTO10", "name", "Giảm 10%", "discount_percent", BigDecimal.TEN)));
        sales.quantity("cashier", 10, 30, "9", false);
        money("2500", line.get("discount_amount")); money("22500", order.get("total_amount"));
    }
    @Test void orderPromotionCodeIsRecomputedAfterClampingStock() {
        order.put("discount_mode", "PROMOTION_CODE"); order.put("promotion_code_snapshot", "SAVE10");
        when(db.promotionByCode("SAVE10")).thenReturn(Optional.of(Map.of(
                "apply_scope", "ORDER", "discount_percent", BigDecimal.TEN, "min_quantity", 0,
                "lifecycle_status", "ENABLED",
                "starts_at", java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(60)),
                "ends_at", java.sql.Timestamp.from(java.time.Instant.now().plusSeconds(3600)))));
        sales.quantity("cashier", 10, 30, "9", false);
        money("5", line.get("quantity")); money("2500", line.get("discount_amount"));
        money("22500", order.get("total_amount"));
    }
    @Test void orderPromotionBelowMinimumQuantityIsClearedAfterClampingStock() {
        order.put("discount_mode", "PROMOTION_CODE"); order.put("promotion_code_snapshot", "SAVE10");
        when(db.promotionByCode("SAVE10")).thenReturn(Optional.of(Map.of(
                "apply_scope", "ORDER", "discount_percent", BigDecimal.TEN, "min_quantity", 6,
                "lifecycle_status", "ENABLED",
                "starts_at", java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(60)),
                "ends_at", java.sql.Timestamp.from(java.time.Instant.now().plusSeconds(3600)))));
        sales.quantity("cashier", 10, 30, "9", false);
        verify(db).orderDiscount(10, "NONE", null, null);
        money("25000", order.get("total_amount"));
    }
    @Test void closedShiftCannotBeModifiedEvenWhenStockChanged() {
        when(db.shift(20)).thenReturn(Optional.of(Map.of("id", 20L, "account_id", 1L, "status", "CLOSED")));
        assertThrows(BusinessException.class, () -> sales.quantity("cashier", 10, 30, "9", false)); noCartWrites();
    }
    @Test void stoppedProductWithEnoughStockRejectsReductionWithExactReason() {
        product.put("status", "STOPPED"); product.put("name", "Bánh thử 1"); line.put("quantity", new BigDecimal("4"));
        var error = assertThrows(BusinessException.class, () -> sales.quantity("cashier", 10, 30, "3", false));
        assertEquals("Sản phẩm Bánh thử 1 đã ngừng bán. Vui lòng xóa sản phẩm khỏi đơn hàng.", error.getMessage());
        money("4", line.get("quantity")); assertEquals("DRAFT", order.get("status")); noCartWrites();
    }
    @Test void stoppedStatusWinsWhenStockIsAlsoZero() {
        product.put("status", "STOPPED"); product.put("stock_quantity", BigDecimal.ZERO);
        var error = assertThrows(BusinessException.class, () -> sales.quantity("cashier", 10, 30, "9", false));
        assertTrue(error.getMessage().contains("ngừng bán")); noCartWrites();
    }
    @Test void stoppedProductCanBeRemovedAfterConfirmation() {
        product.put("status", "STOPPED"); sales.quantity("cashier", 10, 30, "0", true);
        assertTrue(items.isEmpty()); money("0", order.get("total_amount")); verify(db).removeItem(30);
    }
    @Test void stoppedProductStillRequiresConfirmationForRemoval() {
        product.put("status", "STOPPED");
        assertThrows(BusinessException.class, () -> sales.quantity("cashier", 10, 30, "0", false)); noCartWrites();
    }
    @Test void lineFromAnotherOrderCannotBeAdjusted() {
        assertThrows(BusinessException.class, () -> sales.quantity("cashier", 10, 99, "9", false)); noCartWrites();
    }
}
