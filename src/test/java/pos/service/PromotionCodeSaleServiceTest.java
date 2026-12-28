package pos.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import pos.config.TransferSettings;
import pos.repository.PosRepository;

class PromotionCodeSaleServiceTest {
    private PosRepository db;
    private SaleService sales;
    private Map<String, Object> order;
    private List<Map<String, Object>> items;
    private Map<String, Object> promotion;

    private Map<String, Object> item(long id, long product, String price) {
        return new HashMap<>(Map.of("id", id, "product_id", product, "quantity", BigDecimal.ONE,
                "unit_price", new BigDecimal(price), "discount_amount", BigDecimal.ZERO, "line_total", new BigDecimal(price)));
    }

    @BeforeEach void setup() {
        db = mock(PosRepository.class);
        sales = new SaleService(db, new TransferSettings("970422", "012311234", "DEMO"), new BCryptPasswordEncoder());
        when(db.account("cashier", true)).thenReturn(Optional.of(Map.of("id", 1L, "status", "ACTIVE", "role_code", "CASHIER")));
        order = new HashMap<>(Map.of("id", 10L, "shift_id", 20L, "status", "DRAFT", "discount_mode", "NONE"));
        when(db.order(10, true)).thenReturn(Optional.of(order));
        when(db.shift(20)).thenReturn(Optional.of(Map.of("id", 20L, "account_id", 1L, "status", "OPEN")));
        items = new ArrayList<>(List.of(item(101, 1, "30000"), item(102, 2, "70000")));
        when(db.items(10)).thenAnswer(a -> List.copyOf(items));
        promotion = promo("ENABLED", Timestamp.from(Instant.now().minusSeconds(3600)),
                Timestamp.from(Instant.now().plusSeconds(3600)));
        when(db.promotionByCode("SALE10")).thenReturn(Optional.of(promotion));
        doAnswer(a -> {
            var row = items.stream().filter(i -> ((Long) i.get("id")).equals(a.getArgument(0))).findFirst().orElseThrow();
            row.put("quantity", a.getArgument(1)); row.put("discount_amount", a.getArgument(2));
            row.put("line_total", a.getArgument(3)); row.put("promotion_id", a.getArgument(4)); return null;
        }).when(db).updateItemPromotion(anyLong(), any(), any(), any(), any(), any(), any());
        doAnswer(a -> { order.put("discount_mode", a.getArgument(1)); order.put("promotion_code_snapshot", a.getArgument(2)); return null; })
                .when(db).orderDiscount(anyLong(), any(), any(), any());
        doAnswer(a -> { order.put("subtotal_amount", a.getArgument(1)); order.put("discount_amount", a.getArgument(2)); order.put("total_amount", a.getArgument(3)); return null; })
                .when(db).totals(anyLong(), any(), any(), any());
    }

    private Map<String, Object> promo(String status, Timestamp start, Timestamp end) {
        return new HashMap<>(Map.of("id", 7L, "code", "SALE10", "apply_scope", "ORDER",
                "discount_percent", BigDecimal.TEN, "min_quantity", 0, "lifecycle_status", status,
                "starts_at", start, "ends_at", end));
    }

    private void apply() { sales.applyPromotionCode("cashier", 10, " sale10 ", true); }
    private void money(String expected, Object actual) {
        assertEquals(0, new BigDecimal(expected).compareTo((BigDecimal) actual));
    }

    @Test void orderPromotionCodeIsCanonicalizedAndAppliedToWholeOrder() {
        apply();
        assertEquals("PROMOTION_CODE", order.get("discount_mode"));
        assertEquals("SALE10", order.get("promotion_code_snapshot"));
        money("10000", order.get("discount_amount")); money("90000", order.get("total_amount"));
    }

    @Test void productPromotionCannotBeAppliedAsWholeOrderCode() {
        promotion.put("apply_scope", "PRODUCT");
        assertThrows(pos.exception.BusinessException.class, this::apply);
        verify(db, never()).orderDiscount(anyLong(), any(), any(), any());
    }

    @Test void expiredOrderPromotionCodeIsRejected() {
        promotion.put("ends_at", Timestamp.from(Instant.now().minusSeconds(1)));
        assertThrows(pos.exception.BusinessException.class, this::apply);
        verify(db, never()).orderDiscount(anyLong(), any(), any(), any());
    }

    @Test void existingDiscountRequiresConfirmationBeforeReplacement() {
        items.getFirst().put("promotion_id", 9L);
        assertThrows(pos.exception.BusinessException.class,
                () -> sales.applyPromotionCode("cashier", 10, "SALE10", false));
        verify(db, never()).orderDiscount(anyLong(), any(), any(), any());
    }
}
