package pos.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import pos.config.TransferSettings;
import pos.exception.BusinessException;
import pos.repository.PosRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CheckoutStockValidationTest {
    private PosRepository db;
    private SaleService sales;
    private List<Map<String, Object>> items;
    private List<Map<String, Object>> products;
    private Map<String, Object> order;

    private Map<String, Object> item(long id, String name, String quantity) {
        return new HashMap<>(Map.of("id", id + 100, "product_id", id, "product_name_snapshot", name,
                "quantity", new BigDecimal(quantity)));
    }
    private Map<String, Object> product(long id, String stock) {
        return new HashMap<>(Map.of("id", id, "name", "P" + id, "status", "ACTIVE", "stock_quantity", new BigDecimal(stock),
                "reserved_quantity", BigDecimal.ZERO));
    }
    @BeforeEach void setup() {
        db = mock(PosRepository.class); sales = new SaleService(db, new TransferSettings("970422", "123", "DEMO"));
        when(db.account("cashier", true)).thenReturn(Optional.of(Map.of("id", 1L, "role_code", "CASHIER", "status", "ACTIVE")));
        order = new HashMap<>(Map.of("id", 10L, "shift_id", 20L, "status", "DRAFT"));
        when(db.order(10, true)).thenReturn(Optional.of(order));
        when(db.shift(20)).thenReturn(Optional.of(Map.of("id", 20L, "account_id", 1L, "status", "OPEN")));
        items = new ArrayList<>(List.of(item(1, "P1", "2"), item(2, "P2", "6"), item(3, "P3", "1")));
        products = new ArrayList<>(List.of(product(1, "10"), product(2, "2"), product(3, "0")));
        when(db.items(10)).thenAnswer(a -> List.copyOf(items));
        when(db.product(anyLong(), eq(false))).thenAnswer(a -> products.stream()
                .filter(p -> ((Long) p.get("id")).equals(a.getArgument(0))).findFirst());
    }
    private void money(String expected, BigDecimal value) { assertEquals(0, new BigDecimal(expected).compareTo(value)); }
    private void noWrites() {
        verify(db, never()).updateItemPromotion(anyLong(), any(), any(), any(), any(), any(), any());
        verify(db, never()).totals(anyLong(), any(), any(), any());
        verify(db, never()).removeItem(anyLong());
        verify(db, never()).deductStock(anyLong(), any(), any());
        verify(db, never()).markPaid(anyLong(), any());
    }
    @Test void checksAllLinesAndReportsOnlyP2AndP3WithExactQuantities() {
        var result = sales.checkoutIssues("cashier", 10);
        assertEquals(List.of("P2", "P3"), result.stream().map(i -> i.productName()).toList());
        money("6", result.get(0).requestedQuantity()); money("2", result.get(0).availableQuantity());
        money("1", result.get(1).requestedQuantity()); money("0", result.get(1).availableQuantity());
        for (long id : List.of(1L, 2L, 3L)) verify(db).product(id, false);
        noWrites();
    }
    @Test void singleLineTenWithAvailableFiveCannotProceed() {
        items.clear(); items.add(item(1, "P1", "10")); products.getFirst().put("stock_quantity", new BigDecimal("5"));
        var result = sales.checkoutIssues("cashier", 10); assertEquals(1, result.size());
        money("10", result.getFirst().requestedQuantity()); money("5", result.getFirst().availableQuantity()); noWrites();
    }
    @Test void afterCashierAdjustsTenToFiveValidationAllowsCheckout() {
        items.clear(); items.add(item(1, "P1", "5")); products.getFirst().put("stock_quantity", new BigDecimal("5"));
        assertTrue(sales.checkoutIssues("cashier", 10).isEmpty()); noWrites();
    }
    @Test void exactlyEnoughStockForEveryLineAllowsCheckout() {
        products.get(1).put("stock_quantity", new BigDecimal("6")); products.get(2).put("stock_quantity", BigDecimal.ONE);
        assertTrue(sales.checkoutIssues("cashier", 10).isEmpty()); noWrites();
    }
    @Test void availabilityExcludesReservedStock() {
        products.get(1).put("stock_quantity", new BigDecimal("8")); products.get(1).put("reserved_quantity", new BigDecimal("6"));
        money("2", sales.checkoutIssues("cashier", 10).getFirst().availableQuantity()); noWrites();
    }
    @Test void stoppedStatusIsPrioritizedOverInsufficientStock() {
        products.get(1).put("status", "STOPPED"); products.get(1).put("stock_quantity", BigDecimal.ZERO);
        assertTrue(sales.checkoutIssues("cashier", 10).getFirst().reason().contains("ngừng bán")); noWrites();
    }
    @Test void stoppedProductWithEnoughStockAlsoBlocksCheckout() {
        products.getFirst().put("status", "STOPPED");
        assertEquals(3, sales.checkoutIssues("cashier", 10).size()); noWrites();
    }
    @Test void missingProductIsReportedWithoutSkippingOtherIssues() {
        products.remove(1); var result = sales.checkoutIssues("cashier", 10);
        assertEquals(2, result.size()); assertTrue(result.getFirst().reason().contains("không còn tồn tại"));
        money("0", result.getFirst().availableQuantity()); noWrites();
    }
    @Test void everyRequestReadsCurrentStock() {
        items.clear(); items.add(item(1, "P1", "5"));
        assertTrue(sales.checkoutIssues("cashier", 10).isEmpty());
        products.getFirst().put("stock_quantity", BigDecimal.ONE);
        money("1", sales.checkoutIssues("cashier", 10).getFirst().availableQuantity()); noWrites();
    }
    @Test void quantitiesRemainUnchangedWhenIssuesAreFound() {
        var before = items.stream().map(HashMap::new).toList(); sales.checkoutIssues("cashier", 10);
        assertEquals(before, items); noWrites();
    }
    @Test void decimalAvailabilityIsReportedWithoutRoundingUp() {
        products.get(1).put("stock_quantity", new BigDecimal("2.125"));
        money("2.125", sales.checkoutIssues("cashier", 10).getFirst().availableQuantity());
    }
    @Test void closedShiftCannotStartCheckoutValidation() {
        when(db.shift(20)).thenReturn(Optional.of(Map.of("account_id", 1L, "status", "CLOSED")));
        assertThrows(BusinessException.class, () -> sales.checkoutIssues("cashier", 10)); noWrites();
    }
    @Test void anotherCashiersOrderIsDenied() {
        when(db.shift(20)).thenReturn(Optional.of(Map.of("account_id", 99L, "status", "OPEN")));
        assertThrows(AccessDeniedException.class, () -> sales.checkoutIssues("cashier", 10)); noWrites();
    }
    @Test void completedOrderCannotBeRevalidatedAsAnEditableCart() {
        order.put("status", "PAID"); assertThrows(BusinessException.class, () -> sales.checkoutIssues("cashier", 10)); noWrites();
    }
}
