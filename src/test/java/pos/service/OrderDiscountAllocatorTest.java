package pos.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OrderDiscountAllocatorTest {
    private Map<String, Object> item(long id, String qty, String price) {
        return Map.of("id", id, "quantity", new BigDecimal(qty), "unit_price", new BigDecimal(price));
    }

    @Test void splitsDiscountProportionallyAndPreservesTheExactRemainder() {
        var rows = OrderDiscountAllocator.allocate(
                List.of(item(1, "1", "30000"), item(2, "1", "70000")), new BigDecimal("10001"));
        assertEquals(new BigDecimal("3000.00"), rows.get(0).discount());
        assertEquals(new BigDecimal("7001.00"), rows.get(1).discount());
        assertEquals(new BigDecimal("89999.00"), rows.stream().map(OrderDiscountAllocator.Allocation::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test void capsDiscountAtLineGross() {
        var rows = OrderDiscountAllocator.allocate(List.of(item(1, "1", "100"), item(2, "1", "900")),
                new BigDecimal("100"));
        assertEquals(new BigDecimal("10.00"), rows.get(0).discount());
        assertEquals(new BigDecimal("90.00"), rows.get(1).discount());
    }
}
