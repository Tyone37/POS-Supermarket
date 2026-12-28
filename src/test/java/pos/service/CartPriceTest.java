package pos.service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pos.config.TransferSettings;
import pos.dto.Forms;
import pos.exception.BusinessException;
import pos.repository.PosRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CartPriceTest {
    private final PosRepository db = mock(PosRepository.class);
    private final SaleService sales = new SaleService(db, new TransferSettings("970422", "123456", "DEMO"));
    private final Map<String, Object> order = new HashMap<>(Map.of("id", 10L, "shift_id", 20L,
            "status", "DRAFT", "discount_mode", "NONE", "subtotal_amount", money(104000),
            "discount_amount", BigDecimal.ZERO, "total_amount", money(104000)));
    private final Map<String, Object> item = new HashMap<>(Map.of("id", 30L, "product_id", 16L,
            "quantity", BigDecimal.valueOf(4), "unit_price", money(26000), "sale_price", money(25000),
            "discount_amount", BigDecimal.ZERO, "line_total", money(104000)));
    private final Map<String, Object> product = new HashMap<>(Map.of("id", 16L, "status", "ACTIVE",
            "sale_price", money(25000), "stock_quantity", BigDecimal.TEN, "reserved_quantity", BigDecimal.ZERO,
            "quantity_scale", 0));

    private static BigDecimal money(int amount) { return BigDecimal.valueOf(amount).setScale(2); }

    @BeforeEach void setup() {
        when(db.account("cashier", true)).thenReturn(Optional.of(Map.of("id", 1L, "role_code", "CASHIER", "status", "ACTIVE")));
        when(db.shift(20)).thenReturn(Optional.of(Map.of("account_id", 1L, "status", "OPEN")));
        when(db.order(eq(10L), anyBoolean())).thenReturn(Optional.of(order));
        when(db.items(10)).thenReturn(List.of(item));
        when(db.product(16, true)).thenReturn(Optional.of(product));
        when(db.productsByCode("SP016")).thenReturn(List.of(product));
        doAnswer(call -> {
            item.put("unit_price", call.getArgument(1));
            item.put("quantity", call.getArgument(2));
            item.put("discount_amount", BigDecimal.ZERO);
            item.put("line_total", call.getArgument(3));
            return null;
        }).when(db).repriceItem(eq(30L), any(), any(), any());
        doAnswer(call -> {
            item.put("discount_amount", call.getArgument(2));
            item.put("line_total", call.getArgument(3));
            return null;
        }).when(db).updateItemPromotion(eq(30L), any(), any(), any(), any(), any(), any());
        doAnswer(call -> {
            order.put("subtotal_amount", call.getArgument(1));
            order.put("discount_amount", call.getArgument(2));
            order.put("total_amount", call.getArgument(3));
            return null;
        }).when(db).totals(eq(10L), any(), any(), any());
    }

    @ParameterizedTest @CsvSource({"25000,100000", "27500,110000", "26000,104000"})
    void openingDraftRepricesAllFourUnits(int price, int total) {
        item.put("sale_price", money(price));
        assertEquals(money(total), sales.view("cashier", 10).get("total_amount"));
        assertEquals(money(price), item.get("unit_price"));
        assertEquals(money(total), item.get("line_total"));
    }

    @ParameterizedTest @CsvSource({"3,75000", "5,125000", "4,100000"})
    void quantityUsesLockedPrice(String quantity, int total) {
        sales.quantity("cashier", 10, 30, quantity, false);
        assertEquals(money(total), order.get("total_amount"));
        assertEquals(money(25000), item.get("unit_price"));
    }

    @Test void scanningAgainRepricesExistingUnitsToo() {
        sales.add("cashier", 10, "SP016");
        assertEquals(money(125000), order.get("total_amount"));
        assertEquals(BigDecimal.valueOf(5), item.get("quantity"));
    }

    @Test void automaticDiscountUsesNewPrice() {
        when(db.activePromotionForProduct(eq(16L), any())).thenReturn(Optional.of(Map.of(
                "id", 1L, "code", "KM10", "name", "KM", "discount_percent", BigDecimal.TEN)));
        sales.view("cashier", 10);
        assertEquals(money(10000), order.get("discount_amount"));
        assertEquals(money(90000), order.get("total_amount"));
    }

    @ParameterizedTest @ValueSource(strings = {"PAID", "CANCELLED"})
    void historicalPricesAreFrozen(String status) {
        order.put("status", status);
        sales.view("cashier", 10);
        verify(db, never()).repriceItem(anyLong(), any(), any(), any());
        assertEquals(money(104000), order.get("total_amount"));
    }

    @ParameterizedTest @CsvSource({"CASH,110000,25000", "CASH,120000,28000", "BANK_TRANSFER,104000,25000"})
    void changeAfterCheckoutBlocksPayment(String method, String received, int price) {
        product.put("sale_price", money(price));
        var form = new Forms.Payment(method, received, "FT123", "pay-key-123", true, money(104000));
        var error = assertThrows(BusinessException.class, () -> sales.pay("cashier", 10, form));
        assertTrue(error.getMessage().contains("Giá bán"), error.getMessage());
        verify(db, never()).deductStock(anyLong(), any(), any());
        verify(db, never()).markPaid(anyLong(), any());
        verify(db, never()).createInvoice(anyLong(), anyLong(), anyLong(), anyString(), any());
    }

    @Test void lastProductChangedDoesNotDeductFirstProduct() {
        Map<String, Object> first = Map.of("id", 11L, "product_id", 1L, "quantity", BigDecimal.ONE,
                "unit_price", money(5000), "discount_amount", BigDecimal.ZERO, "line_total", money(5000));
        var other = new HashMap<>(product);
        other.put("id", 1L);
        other.put("sale_price", money(5000));
        when(db.product(1, true)).thenReturn(Optional.of(other));
        when(db.items(10)).thenReturn(List.of(first, item));
        order.put("subtotal_amount", money(109000));
        order.put("total_amount", money(109000));
        var form = new Forms.Payment("CASH", "110000", null, "pay-key-123", false, money(109000));
        var error = assertThrows(BusinessException.class, () -> sales.pay("cashier", 10, form));
        assertTrue(error.getMessage().contains("Giá bán"));
        verify(db).product(1, true);
        verify(db, never()).deductStock(anyLong(), any(), any());
        verify(db, never()).createPayment(anyLong(), any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest @ValueSource(strings = {"DIRECT_ORDER", "DIRECT_ITEM"})
    void changedPriceInvalidatesManualDiscount(String mode) {
        order.put("discount_mode", mode);
        item.put("discount_amount", money(5000));
        item.put("line_total", money(99000));
        sales.view("cashier", 10);
        verify(db).orderDiscount(10, "NONE", null, null);
        assertEquals(money(100000), order.get("total_amount"));
    }

    @Test void staleTabMustReconfirmThenCashIsSettledAtNewTotal() {
        sales.view("cashier", 10);
        var stale = new Forms.Payment("CASH", "110000", null, "pay-key-123", false, money(104000));
        var error = assertThrows(BusinessException.class, () -> sales.pay("cashier", 10, stale));
        assertTrue(error.getMessage().contains("Tổng tiền"));
        verify(db, never()).deductStock(anyLong(), any(), any());
        sales.pay("cashier", 10, new Forms.Payment("CASH", "110000", null, "pay-key-456", false, money(100000)));
        verify(db).createPayment(eq(10L), eq("CASH"), eq("SUCCESS"), eq(money(100000)), any(),
                eq(money(10000)), eq("pay-key-456"), isNull(), eq(1L), any());
    }
}
