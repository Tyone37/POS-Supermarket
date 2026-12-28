package pos.automation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.openqa.selenium.By;

import static org.junit.jupiter.api.Assertions.*;

class Sprint2AutomaticPromotionTest extends Sprint2Support {
    private static final String PROMOTION_CODE = "AUTO10";
    private static final String ALTERNATE_CODE = "AUTO-ALT";

    @ParameterizedTest(name = "TU-34-01/02 · {0}")
    @MethodSource("cartPromotions")
    void recalculatesAutomaticPromotionInCart(CartScenario scenario, int quantity, int subtotal, int discount,
                                              int total, String promotionCode) {
        Instant now = Instant.now();
        switch (scenario) {
            case UPCOMING -> futurePromotionFixture();
            case ENDED -> insertPromotion(1, PROMOTION_CODE, "10", now.minusSeconds(7200), now.minusSeconds(3600),
                    "ENABLED", "PRODUCT", 1);
            case CANCELED -> insertPromotion(1, PROMOTION_CODE, "10", now.minusSeconds(3600), now.plusSeconds(3600),
                    "CANCELED", "PRODUCT", 1);
            case UNLINKED -> insertPromotion(1, PROMOTION_CODE, "10", now.minusSeconds(3600), now.plusSeconds(3600),
                    "ENABLED", "PRODUCT", 2);
            case ORDER_SCOPE -> insertPromotion(1, PROMOTION_CODE, "10", now.minusSeconds(3600), now.plusSeconds(3600),
                    "ENABLED", "ORDER", null);
            default -> promotionFixture();
        }
        boolean mixedCart = scenario == CartScenario.MIXED_PRODUCTS;
        cart(mixedCart);
        if (scenario == CartScenario.REPEAT_SCAN) {
            assertCart(100000, 10000, 90000);
            assertLine(1, 1, 10000, 90000, PROMOTION_CODE);
            scan("AUTO-P1");
        }

        assertCart(subtotal, discount, total);
        assertLine(1, quantity, discount, total - (mixedCart ? 50000 : 0), promotionCode);
        if (mixedCart) assertLine(2, 1, 0, 50000, null);
        assertNoSaleRecorded();
    }

    private enum CartScenario { ACTIVE, REPEAT_SCAN, MIXED_PRODUCTS, UNLINKED, UPCOMING, ENDED, CANCELED, ORDER_SCOPE }

    static Stream<Arguments> cartPromotions() {
        return Stream.of(
                Arguments.of(CartScenario.ACTIVE, 1, 100000, 10000, 90000, PROMOTION_CODE),
                Arguments.of(CartScenario.REPEAT_SCAN, 2, 200000, 20000, 180000, PROMOTION_CODE),
                Arguments.of(CartScenario.MIXED_PRODUCTS, 1, 150000, 10000, 140000, PROMOTION_CODE),
                Arguments.of(CartScenario.UNLINKED, 1, 100000, 0, 100000, null),
                Arguments.of(CartScenario.UPCOMING, 1, 100000, 0, 100000, null),
                Arguments.of(CartScenario.ENDED, 1, 100000, 0, 100000, null),
                Arguments.of(CartScenario.CANCELED, 1, 100000, 0, 100000, null),
                Arguments.of(CartScenario.ORDER_SCOPE, 1, 100000, 0, 100000, null));
    }

    @Test
    @DisplayName("TU-34-05 · removing a discounted item removes its discount from the cart")
    void removesDiscountWithDeletedCartLine() {
        promotionFixture();
        cart(true);
        assertCart(150000, 10000, 140000);
        assertLine(1, 1, 10000, 90000, PROMOTION_CODE);

        element(".cart-line a.remove[aria-label='Xóa Automation P1']").click();
        assertTrue(element("h1").getText().contains("Xóa Automation P1 khỏi đơn"));
        submit("form[action='/sales/" + orderId + "/remove']");

        assertCart(50000, 0, 50000);
        assertLine(2, 1, 0, 50000, null);
        assertEquals(List.of("Automation P2"), driver.findElements(By.cssSelector(".cart-line .name")).stream()
                .map(line -> line.getText()).toList());
        assertEquals(List.of(2L), db.queryForList("select product_id from order_items where order_id=?", Long.class, orderId));
        assertNoSaleRecorded();
    }

    @ParameterizedTest(name = "TU-34 · existing overlapping offers {0}")
    @CsvSource({"higher percent wins, 5, 10000, 90000, AUTO10", "highest ID breaks a tie, 10, 10000, 90000, AUTO-ALT",
            "higher later offer wins, 12.34, 12340, 87660, AUTO-ALT"})
    void selectsOneAutomaticOffer(String scenario, String alternatePercent, int discount, int total, String winner) {
        promotionFixture();
        alternatePromotion(alternatePercent);
        cart(false);

        assertCart(100000, discount, total);
        assertLine(1, 1, discount, total, winner);
        assertEquals(1, driver.findElements(By.cssSelector(".cart-line .price .badge")).size(), scenario);
        assertNoSaleRecorded();
    }

    @ParameterizedTest(name = "{0} · {1} requires a fresh checkout confirmation")
    @MethodSource("invalidatedCheckouts")
    void rejectsStaleCheckoutThenPaysUpdatedTotal(String caseId, CheckoutChange change,
                                                  int newDiscount, int newTotal, String newCode) {
        promotionFixture();
        if (change == CheckoutChange.EXPIRY_WITH_FALLBACK) alternatePromotion("5");
        cart(true);
        assertCart(150000, 10000, 140000);
        checkout();
        assertCheckoutTotal(140000);

        if (change == CheckoutChange.MANAGER_CANCELLATION) {
            cancelThroughManager();
        } else {
            // Expire the disposable fixture while the cashier's checkout document stays open.
            db.update("update promotions set ends_at=? where id=1", utc(Instant.now().minusSeconds(60)));
        }
        pay("140000");

        assertTrue(element(".notice.danger").getText().contains("Khuyến mãi đã thay đổi hiệu lực"), caseId);
        assertCheckoutTotal(newTotal);
        assertNoSaleRecorded();
        go("/sales/" + orderId);
        assertCart(150000, newDiscount, newTotal);
        assertLine(1, 1, newDiscount, newTotal - 50000, newCode);
        assertLine(2, 1, 0, 50000, null);

        checkout();
        pay(Integer.toString(newTotal));
        assertPaid(150000, newDiscount, newTotal, newTotal, 0, 1, 1);
    }

    private enum CheckoutChange { EXPIRY, MANAGER_CANCELLATION, EXPIRY_WITH_FALLBACK }

    static Stream<Arguments> invalidatedCheckouts() {
        return Stream.of(
                Arguments.of("TU-34-22", CheckoutChange.EXPIRY, 0, 150000, null),
                Arguments.of("TU-34-23", CheckoutChange.MANAGER_CANCELLATION, 0, 150000, null),
                Arguments.of("TU-34-22", CheckoutChange.EXPIRY_WITH_FALLBACK, 5000, 145000, ALTERNATE_CODE));
    }

    @ParameterizedTest(name = "TU-34 · {0}% discount remains on paid invoice after cancellation")
    @CsvSource({"10, 10000, 90000, 100000, 10000", "100, 100000, 0, 0, 0"})
    void preservesCompletedSaleAfterCancellation(String percent, int discount, int total, int received, int change) {
        Instant now = Instant.now();
        insertPromotion(1, PROMOTION_CODE, percent, now.minusSeconds(3600), now.plusSeconds(3600),
                "ENABLED", "PRODUCT", 1);
        cart(false);
        assertCart(100000, discount, total);
        checkout();
        assertCheckoutTotal(total);
        pay(Integer.toString(received));
        assertPaid(100000, discount, total, received, change, 1, 0);
        String invoiceUrl = driver.getCurrentUrl();

        cancelThroughManager();
        driver.navigate().refresh();
        assertEquals(invoiceUrl, driver.getCurrentUrl());
        assertPaid(100000, discount, total, received, change, 1, 0);
        assertEquals(PROMOTION_CODE, db.queryForObject("""
                select promotion_code_snapshot from order_items where order_id=? and product_id=1
                """, String.class, orderId));
    }

    @Test
    @DisplayName("TU-34-21 · issued invoice retains original prices after a catalog price change")
    void preservesInvoiceAfterCatalogPriceChange() {
        promotionFixture();
        cart(false);
        assertCart(100000, 10000, 90000);
        checkout();
        pay("90000");
        assertPaid(100000, 10000, 90000, 90000, 0, 1, 0);
        String invoiceUrl = driver.getCurrentUrl();

        var cashier = driver;
        driver = browser();
        login("auto_manager");
        go("/products/1/edit");
        fill("#price", "120000");
        submit("form[action='/products/1']");
        assertTrue(element(".notice.success").getText().contains("Đã cập nhật sản phẩm"));
        assertDecimal(120000, db.queryForObject("select sale_price from products where id=1", BigDecimal.class), "New catalog price");

        driver = cashier;
        driver.get(invoiceUrl);
        assertPaid(100000, 10000, 90000, 90000, 0, 1, 0);
        var line = element("main table tbody tr");
        assertEquals("Automation P1", line.findElement(By.cssSelector("td strong")).getText());
        List<String> displayedAmounts = line.findElements(By.cssSelector("td.number")).stream()
                .map(cell -> digits(cell.getText())).toList();
        assertEquals(List.of("1", "100000", "10000", "90000"), displayedAmounts);
        var snapshot = db.queryForMap("""
                select unit_price,discount_amount,line_total from order_items where order_id=? and product_id=1
                """, orderId);
        assertAll(
                () -> assertDecimal(100000, snapshot.get("unit_price"), "Historical unit price"),
                () -> assertDecimal(10000, snapshot.get("discount_amount"), "Historical discount"),
                () -> assertDecimal(90000, snapshot.get("line_total"), "Historical line total"));
    }

    private void assertCart(int subtotal, int discount, int total) {
        cartTotal(Integer.toString(total));
        money("subtotal_amount", Integer.toString(subtotal));
        money("discount_amount", Integer.toString(discount));
    }

    private void assertLine(int product, int quantity, int discount, int total, String code) {
        var row = db.queryForMap("""
                select quantity,unit_price,discount_amount,line_total,promotion_code_snapshot,promotion_id
                from order_items where order_id=? and product_id=?
                """, orderId, product);
        var line = driver.findElements(By.cssSelector(".cart-items .cart-line")).stream()
                .filter(item -> item.findElement(By.cssSelector(".name")).getText().equals("Automation P" + product))
                .findFirst().orElseThrow();
        List<String> labels = line.findElements(By.cssSelector(".price .badge")).stream()
                .map(badge -> badge.getText().replaceAll("[.,]", "")).toList();
        assertAll(
                () -> assertDecimal(quantity, row.get("quantity"), "Quantity"),
                () -> assertDecimal(product == 1 ? 100000 : 50000, row.get("unit_price"), "Original unit price"),
                () -> assertDecimal(discount, row.get("discount_amount"), "Line discount"),
                () -> assertDecimal(total, row.get("line_total"), "Line total"),
                () -> assertEquals(code, row.get("promotion_code_snapshot")),
                () -> assertEquals(code == null ? null : PROMOTION_CODE.equals(code) ? 1L : 2L,
                        row.get("promotion_id") == null ? null : ((Number) row.get("promotion_id")).longValue()),
                () -> assertEquals(code == null ? List.of() : List.of("-" + discount + " VNĐ (" + code + ")"), labels));
    }

    private void assertCheckoutTotal(int expected) {
        assertEquals(Integer.toString(expected), digits(element(".payment-total .money-value").getText()));
    }

    private void assertNoSaleRecorded() {
        unpaid();
        assertStock(2, 100);
        assertEquals(0, db.queryForObject("select count(*) from inventory_movements where movement_type='SALE'", Integer.class));
    }

    private void assertPaid(int subtotal, int discount, int total, int received, int change, int p1Quantity, int p2Quantity) {
        element("main[data-current-page='invoices']");
        assertEquals(Integer.toString(total), digits(element("dl.spaced dd strong .money-value").getText()));
        var invoice = db.queryForMap("select status,subtotal_amount,discount_amount,total_amount from invoices where order_id=?", orderId);
        var payment = db.queryForMap("select status,method,amount_due,amount_received,change_amount from payments where order_id=?", orderId);
        assertAll(
                () -> assertEquals("PAID", db.queryForObject("select status from orders where id=?", String.class, orderId)),
                () -> assertEquals("ISSUED", invoice.get("status")),
                () -> assertDecimal(subtotal, invoice.get("subtotal_amount"), "Invoice subtotal"),
                () -> assertDecimal(discount, invoice.get("discount_amount"), "Invoice discount"),
                () -> assertDecimal(total, invoice.get("total_amount"), "Invoice total"),
                () -> assertEquals("SUCCESS", payment.get("status")),
                () -> assertEquals("CASH", payment.get("method")),
                () -> assertDecimal(total, payment.get("amount_due"), "Payment due"),
                () -> assertDecimal(received, payment.get("amount_received"), "Payment received"),
                () -> assertDecimal(change, payment.get("change_amount"), "Cash change"),
                () -> assertStock(1, 100 - p1Quantity),
                () -> assertStock(2, 100 - p2Quantity));
        List<BigDecimal> movements = db.queryForList("""
                select m.quantity_delta from inventory_movements m join order_items oi on oi.id=m.order_item_id
                where oi.order_id=? and m.movement_type='SALE' order by oi.product_id
                """, BigDecimal.class, orderId);
        assertEquals(p2Quantity == 0 ? 1 : 2, movements.size());
        assertDecimal(-p1Quantity, movements.getFirst(), "Inventory movement for P1");
        if (p2Quantity > 0) assertDecimal(-p2Quantity, movements.get(1), "Inventory movement for P2");
    }

    private void cancelThroughManager() {
        var cashier = driver;
        driver = browser();
        login("auto_manager");
        go("/promotions/1");
        element("a[href='/promotions/1/cancel']").click();
        submit("form[action='/promotions/1/cancel']");
        assertEquals("Đã hủy", element(".pagehead .badge").getText());
        assertEquals("CANCELED", db.queryForObject("select lifecycle_status from promotions where id=1", String.class));
        driver = cashier;
    }

    private void alternatePromotion(String percent) {
        Instant now = Instant.now();
        insertPromotion(2, ALTERNATE_CODE, percent, now.minusSeconds(3600), now.plusSeconds(3600), "ENABLED", "PRODUCT", 1);
    }

    private void insertPromotion(int id, String code, String percent, Instant start, Instant end,
                                 String lifecycle, String scope, Integer product) {
        db.update("""
                insert into promotions(id,code,name,discount_percent,starts_at,ends_at,lifecycle_status,canceled_at,apply_scope,min_quantity)
                values(?,?,?,?,?,?,?,?,?,?)
                """, id, code, "Automation " + code, new BigDecimal(percent), utc(start), utc(end), lifecycle,
                "CANCELED".equals(lifecycle) ? utc(Instant.now()) : null, scope, "ORDER".equals(scope) ? 1 : 0);
        if (product != null) db.update("insert into promotion_products(promotion_id,product_id) values(?,?)", id, product);
    }

    private void assertStock(int product, int stock) {
        assertDecimal(stock, db.queryForObject("select stock_quantity from products where id=?", BigDecimal.class, product),
                "Stock of product " + product);
    }

    private static void assertDecimal(int expected, Object actual, String label) {
        assertEquals(0, BigDecimal.valueOf(expected).compareTo((BigDecimal) actual), label + " was " + actual);
    }

    private static String digits(String visible) {
        return visible.replaceAll("[^0-9]", "");
    }
}
