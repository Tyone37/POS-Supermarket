package pos.automation;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.Select;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("Giảm giá và mã khuyến mãi tại quầy thu ngân")
class Sprint2OrderDiscountTest extends Sprint2Support {
    private static final String PROMOTION_FORM = "main[data-cart] form[action$='/discount/promotion-code']";
    private static final String DIRECT_FORM = "main[data-cart] form[action$='/discount/direct']";
    private static final String MANAGER = "auto_manager";

    @ParameterizedTest(name = "TU-38-01/21 [{index}] {0}")
    @CsvSource(textBlock = """
            Mã chính xác và trả đủ, AUTO10, 0, 135000, 0
            Mã viết thường và trả tiền thừa, auto10, 1, 150000, 15000
            Mã có khoảng trắng và đúng số lượng tối thiểu, ' AUTO10 ', 2, 140000, 5000
            """)
    void paysUsingValidPromotionCode(String scenario, String code, int minimum, int received, int change) {
        orderPromotionFixture();
        db.update("update promotions set min_quantity=? where id=1", minimum);
        cart(true);
        submitPromotionCode(code);

        cartTotal("135000");
        money("discount_amount", "15000");
        assertDiscountState("PROMOTION_CODE", "AUTO10", null);
        assertEquals(0, new BigDecimal("10000").compareTo(db.queryForObject(
                "select discount_amount from order_items where order_id=? and product_id=1", BigDecimal.class, orderId)));
        assertEquals(0, new BigDecimal("5000").compareTo(db.queryForObject(
                "select discount_amount from order_items where order_id=? and product_id=2", BigDecimal.class, orderId)));

        checkout();
        pay(Integer.toString(received));
        waitFor().until(d -> d.getCurrentUrl().matches(".*/invoices/\\d+$"));
        assertAll(
                () -> assertEquals("PAID", db.queryForObject("select status from orders where id=?", String.class, orderId)),
                () -> assertEquals("135.000", element(".receipt-paper dd strong .money-value").getText()),
                () -> assertEquals(1, db.queryForObject("select count(*) from invoices where order_id=? "
                        + "and subtotal_amount=150000 and discount_amount=15000 and total_amount=135000", Integer.class, orderId)),
                () -> assertEquals(1, db.queryForObject("select count(*) from payments where order_id=? and method='CASH' "
                        + "and status='SUCCESS' and amount_due=135000 and amount_received=? and change_amount=?",
                        Integer.class, orderId, received, change)),
                () -> assertEquals(2, db.queryForObject("select count(*) from products where id in (1,2) "
                        + "and stock_quantity=99", Integer.class)));
    }

    @ParameterizedTest(name = "[{index}] Mã toàn đơn bị từ chối ({0})")
    @CsvSource(textBlock = """
            UNKNOWN, AUTO-MISSING, Không tìm thấy mã khuyến mãi toàn đơn
            TOO_LONG, ABCDEFGHIJKLMNOPQRSTU, không vượt quá 20 ký tự
            EXPIRED, AUTO10, chưa đến hạn hoặc đã hết hiệu lực
            FUTURE, AUTO10, chưa đến hạn hoặc đã hết hiệu lực
            CANCELED, AUTO10, chưa đến hạn hoặc đã hết hiệu lực
            BELOW_MINIMUM, AUTO10, cần tối thiểu 3 sản phẩm
            """)
    void rejectsInvalidPromotionCode(String state, String code, String expectedError) {
        orderPromotionFixture();
        cart(true);
        switch (state) {
            case "UNKNOWN", "TOO_LONG" -> { }
            case "EXPIRED" -> expirePromotion();
            case "FUTURE" -> {
                var now = Instant.now();
                db.update("update promotions set starts_at=?, ends_at=? where id=1",
                        utc(now.plusSeconds(86400)), utc(now.plusSeconds(172800)));
            }
            case "CANCELED" -> cancelPromotionAsManager();
            case "BELOW_MINIMUM" -> db.update("update promotions set min_quantity=3 where id=1");
            default -> fail("Unknown promotion fixture: " + state);
        }
        submitPromotionCode(code);

        assertRejectedWithoutDiscount(expectedError);
    }

    @Test
    @DisplayName("Không nhận mã khuyến mãi sản phẩm làm mã toàn đơn")
    void rejectsProductPromotionCode() {
        promotionFixture();
        cart(true);
        cartTotal("140000");
        submitPromotionCode("AUTO10");

        assertAll(() -> assertError("Không tìm thấy mã khuyến mãi toàn đơn"),
                () -> cartTotal("140000"),
                () -> money("discount_amount", "10000"),
                () -> assertNull(db.queryForObject("select coupon_code_snapshot from orders where id=?", String.class, orderId)),
                this::unpaid);
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @CsvSource({"TU-38-27 mã hết hạn sau khi mở thanh toán, false", "TU-38-28 mã bị hủy sau khi mở thanh toán, true"})
    void rejectsStaleCheckoutPrice(String scenario, boolean canceled) {
        orderPromotionFixture();
        cart(true);
        applyPromotionCode();
        checkout();
        if (canceled) {
            cancelPromotionAsManager();
        } else {
            expirePromotion();
        }

        pay("135000");
        assertError("Đã gỡ mã và tính lại đơn");
        invalidated("150000");
        assertDiscountState("NONE", null, null);

        checkout();
        pay("150000");
        waitFor().until(d -> d.getCurrentUrl().matches(".*/invoices/\\d+$"));
        assertEquals(1, db.queryForObject("select count(*) from invoices where order_id=? "
                + "and discount_amount=0 and total_amount=150000", Integer.class, orderId));
    }

    @ParameterizedTest(name = "TU-38-12 [{index}] {0} {1} → giảm {2}")
    @CsvSource({"AMOUNT, 5000, 5000, 145000", "AMOUNT, 15000, 15000, 135000",
            "PERCENT, 2.5, 3750, 146250", "PERCENT, 10, 15000, 135000"})
    void appliesDirectDiscountWithinCashierLimit(String type, String value, String discount, String total) {
        cart(true);
        submitDirectDiscount(type, value, null, null);

        assertDirectDiscount(discount, total, null);
    }

    @ParameterizedTest(name = "TU-38-18 [{index}] {0} {1} có quản lý phê duyệt")
    @CsvSource({"AMOUNT, 20000, 20000, 130000", "PERCENT, 12.5, 18750, 131250"})
    void appliesDirectDiscountWithManagerApproval(String type, String value, String discount, String total) {
        cart(true);
        submitDirectDiscount(type, value, MANAGER, PASSWORD);

        assertDirectDiscount(discount, total, 2L);
    }

    @ParameterizedTest(name = "TU-38-17/19 [{index}] {0}")
    @MethodSource("rejectedApprovals")
    void rejectsDirectDiscountWithoutValidApproval(String scenario, String type, String value,
                                                   String manager, String password, String expectedError) {
        cart(true);
        submitDirectDiscount(type, value, manager, password);

        assertRejectedWithoutDiscount(expectedError);
    }

    static Stream<Arguments> rejectedApprovals() {
        return Stream.of(
                arguments("Thiếu phê duyệt khi vượt 1 VNĐ", "AMOUNT", "15001", null, null, "vượt hạn mức 10%"),
                arguments("Thiếu phê duyệt ngay trên 10%", "PERCENT", "10.01", null, null, "vượt hạn mức 10%"),
                arguments("Thiếu mật khẩu quản lý", "AMOUNT", "20000", MANAGER, null, "Cần Quản lý ca phê duyệt"),
                arguments("Sai mật khẩu quản lý", "AMOUNT", "20000", MANAGER, "incorrect-password", "Mật khẩu phê duyệt"),
                arguments("Sai mật khẩu khi giảm theo phần trăm", "PERCENT", "12.5", MANAGER, "incorrect-password", "Mật khẩu phê duyệt"),
                arguments("Tài khoản thu ngân không thể duyệt", "PERCENT", "12.5", "auto_cashier", PASSWORD, "không có quyền Quản lý"));
    }

    @ParameterizedTest(name = "[{index}] Từ chối giá trị giảm {0} {1} dù có phê duyệt")
    @CsvSource({"AMOUNT, 150001, làm số tiền phải trả bị âm", "PERCENT, 100.01, lớn hơn 0 đến 100"})
    void rejectsDirectDiscountAboveOrderValue(String type, String value, String expectedError) {
        cart(true);
        submitDirectDiscount(type, value, MANAGER, PASSWORD);

        assertRejectedWithoutDiscount(expectedError);
    }

    @ParameterizedTest(name = "{0}/TU-38-22 Giảm {2} theo dòng và lưu hóa đơn")
    @CsvSource({"TU-38-13, 1, PERCENT, 5, 5000, 95000, 145000",
            "TU-38-14, 2, AMOUNT, 2000, 2000, 48000, 148000"})
    void paysWithDirectItemDiscount(String scenario, long productId, String type, String value,
                                    String discount, int lineTotal, String total) {
        cart(true);
        var itemId = db.queryForObject("select id from order_items where order_id=? and product_id=?",
                Long.class, orderId, productId);
        fillDirectDiscount(type, value, itemId);
        submit(DIRECT_FORM);

        assertAll(() -> cartTotal(total), () -> money("discount_amount", discount),
                () -> assertDiscountState("DIRECT_ITEM", null, null),
                () -> assertEquals(1, db.queryForObject("select count(*) from order_items where id=? "
                        + "and discount_amount=? and line_total=?", Integer.class, itemId, Integer.parseInt(discount), lineTotal)),
                () -> assertEquals(1, db.queryForObject("select count(*) from order_items where order_id=? and id<>? "
                        + "and discount_amount=0 and line_total=quantity*unit_price", Integer.class, orderId, itemId)));
        payAndVerifyDiscountInvoice(discount, total);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"TU-38-23 Giữ mã khi chưa xác nhận thay thế, false",
            "TU-38-24 Thay mã bằng giảm giá trực tiếp khi xác nhận, true"})
    void replacesOrderPromotionOnlyWhenConfirmed(String scenario, boolean confirmed) {
        orderPromotionFixture();
        cart(true);
        applyPromotionCode();
        fillDirectDiscount("PERCENT", "5", null);
        if (confirmed) element(DIRECT_FORM + " input[name='confirmed']").click();
        submit(DIRECT_FORM);

        if (confirmed) {
            assertDirectDiscount("7500", "142500", null);
            payAndVerifyDiscountInvoice("7500", "142500");
        } else {
            assertAll(() -> assertError("Vui lòng xác nhận thay thế"),
                    () -> cartTotal("135000"), () -> money("discount_amount", "15000"),
                    () -> assertDiscountState("PROMOTION_CODE", "AUTO10", null), this::unpaid);
        }
    }

    private void submitPromotionCode(String code) {
        fill(PROMOTION_FORM + " input[name='promotionCode']", code);
        submit(PROMOTION_FORM);
    }

    private void submitDirectDiscount(String type, String value, String manager, String password) {
        fillDirectDiscount(type, value, null);
        if (manager != null) fill(DIRECT_FORM + " input[name='managerUsername']", manager);
        if (password != null) fill(DIRECT_FORM + " input[name='managerPassword']", password);
        submit(DIRECT_FORM);
    }

    private void fillDirectDiscount(String type, String value, Long itemId) {
        element("main[data-cart] details:has(form[action$='/discount/direct']) summary").click();
        selectDirectDiscountOption("scope", itemId == null ? "ORDER" : "ITEM");
        selectDirectDiscountOption("type", type);
        if (itemId != null) selectDirectDiscountOption("itemId", itemId.toString());
        fill(DIRECT_FORM + " input[name='value']", value);
    }

    private void selectDirectDiscountOption(String field, String value) {
        String select = "select[name='" + field + "']";
        var nativeSelect = driver.findElement(By.cssSelector(DIRECT_FORM + " " + select));
        if (nativeSelect.isDisplayed()) {
            new Select(nativeSelect).selectByValue(value);
        } else {
            // Full page navigation enhances these controls. Cart updates can render native selects.
            String customSelect = DIRECT_FORM + " .custom-select:has(" + select + ")";
            element(customSelect + " .select-trigger").click();
            element(customSelect + " [role='option'][data-value='" + value + "']").click();
        }
    }

    private void payAndVerifyDiscountInvoice(String discount, String total) {
        checkout();
        pay(total);
        waitFor().until(d -> d.getCurrentUrl().matches(".*/invoices/\\d+$"));

        assertAll(
                () -> assertEquals("PAID", db.queryForObject("select status from orders where id=?", String.class, orderId)),
                () -> assertEquals(total, element(".receipt-paper dd strong .money-value").getText().replaceAll("[.,\\s]", "")),
                () -> assertEquals(1, db.queryForObject("select count(*) from invoices where order_id=? "
                        + "and subtotal_amount=150000 and discount_amount=? and total_amount=?",
                        Integer.class, orderId, Integer.parseInt(discount), Integer.parseInt(total))),
                () -> assertEquals(1, db.queryForObject("select count(*) from payments where order_id=? and method='CASH' "
                        + "and status='SUCCESS' and amount_due=? and amount_received=? and change_amount=0",
                        Integer.class, orderId, Integer.parseInt(total), Integer.parseInt(total))));
    }

    private void expirePromotion() {
        // Simulate time passing for this promotion without modifying the application clock.
        db.update("update promotions set ends_at=? where id=1", utc(Instant.now().minusSeconds(60)));
    }

    private void cancelPromotionAsManager() {
        var cashier = driver;
        driver = browser();
        login(MANAGER);
        go("/promotions/1/cancel");
        submit("form[action='/promotions/1/cancel']");
        assertEquals("CANCELED", db.queryForObject("select lifecycle_status from promotions where id=1", String.class));
        driver = cashier;
    }

    private void assertDirectDiscount(String discount, String total, Long approvedBy) {
        assertAll(() -> cartTotal(total), () -> money("discount_amount", discount),
                () -> assertDiscountState("DIRECT_ORDER", null, approvedBy), this::unpaid);
    }

    private void assertRejectedWithoutDiscount(String expectedError) {
        assertAll(() -> assertError(expectedError), () -> cartTotal("150000"), () -> money("discount_amount", "0"),
                () -> assertDiscountState("NONE", null, null), this::unpaid);
    }

    private void assertError(String expectedError) {
        String actual = element(".notice.danger").getText();
        assertTrue(actual.contains(expectedError), () -> "Expected: " + expectedError + "\nActual: " + actual);
    }

    private void assertDiscountState(String mode, String promotionCode, Long approver) {
        var order = db.queryForMap("select discount_mode, coupon_code_snapshot, approved_by from orders where id=?", orderId);
        var approvedBy = (Number) order.get("approved_by");
        assertAll(() -> assertEquals(mode, order.get("discount_mode")),
                () -> assertEquals(promotionCode, order.get("coupon_code_snapshot")),
                () -> assertEquals(approver, approvedBy == null ? null : approvedBy.longValue()));
    }
}
