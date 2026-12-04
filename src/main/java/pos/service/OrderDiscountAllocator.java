package pos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Splits a whole-order discount across its sale lines without losing rounding remainder. */
final class OrderDiscountAllocator {
    private OrderDiscountAllocator() { }

    record Allocation(Map<String, Object> item, BigDecimal discount, BigDecimal total) { }

    static List<Allocation> allocate(List<Map<String, Object>> items, BigDecimal totalDiscount) {
        BigDecimal grossTotal = items.stream().map(OrderDiscountAllocator::gross)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = totalDiscount;
        BigDecimal capacity = grossTotal;
        var result = new ArrayList<Allocation>();
        for (var item : items) {
            BigDecimal gross = gross(item);
            capacity = capacity.subtract(gross);
            BigDecimal share = grossTotal.signum() == 0 ? BigDecimal.ZERO
                    : totalDiscount.multiply(gross).divide(grossTotal, 0, RoundingMode.HALF_UP).setScale(2);
            BigDecimal discount = share.max(remaining.subtract(capacity).max(BigDecimal.ZERO))
                    .min(gross).min(remaining);
            remaining = remaining.subtract(discount);
            result.add(new Allocation(item, discount, gross.subtract(discount)));
        }
        return List.copyOf(result);
    }

    private static BigDecimal gross(Map<String, Object> item) {
        return ((BigDecimal) item.get("quantity")).multiply((BigDecimal) item.get("unit_price"))
                .setScale(2, RoundingMode.HALF_UP);
    }
}
