package pos.automation;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;

import static org.junit.jupiter.api.Assertions.*;

class Sprint2EditCancelPromotionTest extends Sprint2Support {
    private static final ZoneId STORE_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String DETAIL = "/promotions/1";
    private static final String CANCEL = DETAIL + "/cancel";
    private static final String EDIT_FORM = "form[action='" + DETAIL + "']";
    private static final String CANCEL_FORM = "form[action='" + CANCEL + "']";
    private static final String CANCEL_LINK = "a[href='" + CANCEL + "']";
    private static final String PRODUCT_ONE = EDIT_FORM + " input[name='productIds'][value='1']";
    private static final String PRODUCT_TWO = EDIT_FORM + " input[name='productIds'][value='2']";

    @ParameterizedTest(name = "TU-33-01 · upcoming promotion saves {0}%")
    @ValueSource(strings = {"20", "0.01", "100"})
    void editsUpcomingPromotion(String percent) {
        futurePromotionFixture();
        openManagerDetail();
        fill("#detailDiscount", percent);
        fill("#detailName", "Updated Promotion " + percent);
        submit(EDIT_FORM);

        assertTrue(element(".notice.success").getText().contains("Đã cập nhật"));
        driver.navigate().refresh();
        assertAll(
                () -> assertEquals(percent, element("#detailDiscount").getDomProperty("value")),
                () -> assertEquals("Updated Promotion " + percent, element("h1").getText()),
                () -> assertEquals("AUTO10", element("#detailCode").getDomProperty("value")),
                () -> assertEquals(0, new BigDecimal(percent).compareTo((BigDecimal) promotionRow().get("discount_percent"))),
                () -> assertEquals("Updated Promotion " + percent, promotionRow().get("name")),
                () -> assertEquals(List.of(1L), linkedProducts()));
    }

    @Test
    @DisplayName("TU-33-06: Thay sản phẩm áp dụng của chương trình chưa bắt đầu")
    void replacesProductInUpcomingPromotion() {
        futurePromotionFixture();
        openManagerDetail();
        assertTrue(element(PRODUCT_ONE).isSelected());
        assertFalse(element(PRODUCT_TWO).isSelected());

        element(PRODUCT_ONE).click();
        element(PRODUCT_TWO).click();
        submit(EDIT_FORM);

        assertTrue(element(".notice.success").getText().contains("Đã cập nhật"));
        assertEquals(List.of(2L), linkedProducts());
        driver.navigate().refresh();
        assertFalse(element(PRODUCT_ONE).isSelected());
        assertTrue(element(PRODUCT_TWO).isSelected());
    }

    @ParameterizedTest(name = "TU-33 · rejects {0}")
    @MethodSource("invalidEdits")
    void rejectsInvalidEdits(InvalidEdit edit, String message) {
        futurePromotionFixture();
        LocalDate date = LocalDate.now(STORE_ZONE).plusDays(3);
        if (edit == InvalidEdit.OVERLAP) conflictFixture(date.atTime(8, 0), date.atTime(12, 0));
        var before = promotionRow();
        openManagerDetail();
        fill("#detailName", "Rejected change");
        switch (edit) {
            case END_EQUALS_START -> setSchedule(date.atTime(8, 0), date.atTime(8, 0));
            case PAST_START -> setSchedule(date.minusDays(4).atTime(8, 0), date.atTime(12, 0));
            case NO_PRODUCTS -> element(PRODUCT_ONE).click();
            case OVERLAP -> setSchedule(date.atTime(10, 0), date.atTime(14, 0));
        }
        submit(EDIT_FORM);

        assertAll(
                () -> assertTrue(element(".notice.danger").getText().contains(message)),
                () -> assertEquals(before, promotionRow()),
                () -> assertEquals(List.of(1L), linkedProducts()));
    }

    private enum InvalidEdit { END_EQUALS_START, PAST_START, NO_PRODUCTS, OVERLAP }

    static Stream<Arguments> invalidEdits() {
        return Stream.of(
                Arguments.of(InvalidEdit.END_EQUALS_START, "Thời gian kết thúc phải sau thời gian bắt đầu"),
                Arguments.of(InvalidEdit.PAST_START, "Thời gian bắt đầu phải từ hiện tại trở đi"),
                Arguments.of(InvalidEdit.NO_PRODUCTS, "Vui lòng chọn ít nhất một sản phẩm"),
                Arguments.of(InvalidEdit.OVERLAP, "AUTO-CONFLICT"));
    }

    @ParameterizedTest(name = "TU-33 · accepts a schedule touching the {0} of another promotion")
    @CsvSource({"start, 6, 8", "end, 12, 14"})
    void acceptsAdjacentSchedule(String boundary, int startHour, int endHour) {
        futurePromotionFixture();
        LocalDate date = LocalDate.now(STORE_ZONE).plusDays(3);
        conflictFixture(date.atTime(8, 0), date.atTime(12, 0));
        LocalDateTime start = date.atTime(startHour, 0);
        LocalDateTime end = date.atTime(endHour, 0);
        openManagerDetail();
        setSchedule(start, end);
        submit(EDIT_FORM);

        assertTrue(element(".notice.success").getText().contains("Đã cập nhật"));
        assertEquals(1, db.queryForObject("""
                select count(*) from promotions where id=1 and starts_at=? and ends_at=?
                """, Integer.class, utc(start.atZone(STORE_ZONE).toInstant()), utc(end.atZone(STORE_ZONE).toInstant())), boundary);
        assertEquals(List.of(1L), linkedProducts());
    }

    @ParameterizedTest(name = "TU-33 · {0} promotion is read-only")
    @CsvSource({"ACTIVE, Đang áp dụng, true", "ENDED, Đã kết thúc, false", "CANCELED, Đã hủy, false"})
    void restrictsLifecycleActions(String status, String badge, boolean canCancel) {
        promotionFixture();
        Instant now = Instant.now();
        if ("ENDED".equals(status)) {
            db.update("update promotions set ends_at=? where id=1", utc(now.minusSeconds(60)));
        }
        if ("CANCELED".equals(status)) {
            db.update("update promotions set lifecycle_status='CANCELED', canceled_at=? where id=1", utc(now));
        }
        var before = promotionRow();
        openManagerDetail();

        assertAll(
                () -> assertEquals(badge, element(".pagehead .badge").getText()),
                () -> assertFalse(element("#detailDiscount").isEnabled()),
                () -> assertFalse(element("#detailName").isEnabled()),
                () -> assertFalse(element(PRODUCT_ONE).isEnabled()),
                () -> assertTrue(driver.findElements(By.cssSelector(EDIT_FORM + " button[type='submit']")).isEmpty()),
                () -> assertEquals(canCancel, !driver.findElements(By.cssSelector(CANCEL_LINK)).isEmpty()));
        if (!canCancel) {
            go(CANCEL);
            assertTrue(element(".error[role='alert']").getText().contains("đã kết thúc hoặc đã hủy"));
        }
        assertEquals(before, promotionRow());
    }

    @ParameterizedTest(name = "TU-33-08/09 · manager cancels {0}; new cart pays full price")
    @CsvSource({"ACTIVE, false", "UPCOMING, true"})
    void cancelsPromotionForNewCarts(String status, boolean future) {
        if (future) futurePromotionFixture();
        else promotionFixture();
        openManagerDetail();
        assertEquals(future ? "Chưa bắt đầu" : "Đang áp dụng", element(".pagehead .badge").getText(), status);
        element(CANCEL_LINK).click();
        assertTrue(element("h1").getText().contains("AUTO10"));
        submit(CANCEL_FORM);

        assertAll(
                () -> assertEquals("Đã hủy", element(".pagehead .badge").getText()),
                () -> assertEquals("CANCELED", promotionRow().get("lifecycle_status")),
                () -> assertNotNull(promotionRow().get("canceled_at")),
                () -> assertEquals(List.of(1L), linkedProducts()));
        driver = browser();
        cart(false);
        cartTotal("100000");
        money("discount_amount", "0");
        unpaid();
    }

    @ParameterizedTest(name = "TU-33 · cashier is denied {0}")
    @ValueSource(strings = {DETAIL, CANCEL})
    void deniesCashierAccess(String path) {
        futurePromotionFixture();
        var before = promotionRow();
        login("auto_cashier");
        go(path);

        assertTrue(element("body").getText().matches("(?s).*(403|Forbidden|quyền).*"));
        assertTrue(driver.findElements(By.cssSelector(EDIT_FORM + ", " + CANCEL_FORM)).isEmpty());
        assertEquals(before, promotionRow());
        assertEquals(List.of(1L), linkedProducts());
    }

    private void openManagerDetail() {
        login("auto_manager");
        go(DETAIL);
        element("#detailDiscount");
    }

    private void setSchedule(LocalDateTime start, LocalDateTime end) {
        var js = (JavascriptExecutor) driver;
        js.executeScript("arguments[0].value=arguments[1]", element("#detailStartsAt"), start.toString());
        js.executeScript("arguments[0].value=arguments[1]", element("#detailEndsAt"), end.toString());
    }

    private void conflictFixture(LocalDateTime start, LocalDateTime end) {
        db.update("""
                insert into promotions(id,code,name,discount_percent,starts_at,ends_at,lifecycle_status,apply_scope,min_quantity)
                values(2,'AUTO-CONFLICT','Conflicting promotion',30,?,?,'ENABLED','PRODUCT',0)
                """, utc(start.atZone(STORE_ZONE).toInstant()), utc(end.atZone(STORE_ZONE).toInstant()));
        db.update("insert into promotion_products(promotion_id,product_id) values(2,1)");
    }

    private Map<String, Object> promotionRow() {
        return db.queryForMap("select * from promotions where id=1");
    }

    private List<Long> linkedProducts() {
        return db.queryForList("select product_id from promotion_products where promotion_id=1 order by product_id", Long.class);
    }
}
