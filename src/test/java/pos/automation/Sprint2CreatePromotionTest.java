package pos.automation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;

import static org.junit.jupiter.api.Assertions.*;

class Sprint2CreatePromotionTest extends Sprint2Support {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String DIALOG = "#create-promotion";
    private static final String OPENER = "[data-open-dialog='create-promotion']";
    private static final String FORM = DIALOG + " form";
    private static final String NAME = "Automation New Promotion";

    private record Schedule(LocalDateTime startsAt, LocalDateTime endsAt) {
        static Schedule tomorrow() {
            var day = LocalDate.now(BUSINESS_ZONE).plusDays(1);
            return new Schedule(day.atTime(8, 0), day.atTime(18, 0));
        }
    }

    static Stream<Arguments> validSchedules() {
        return Stream.of(
                Arguments.of("TU-32-01 lịch tương lai cho một sản phẩm", "AUTO-NEW", "15", "PRODUCT", "3", 0,
                        List.of(1L), false, 0),
                Arguments.of("hai sản phẩm, tự sinh mã và mức giảm nhỏ nhất", "", "0.01", "PRODUCT", "3", 0,
                        List.of(1L, 2L), false, 0),
                Arguments.of("toàn đơn, mã viết thường và mức giảm tối đa", "auto-order", "100", "ORDER", "5", 5,
                        List.of(), false, 0),
                Arguments.of("toàn đơn dùng số lượng tối thiểu mặc định", "AUTO-DEFAULT", "25.50", "ORDER", "", 3,
                        List.of(), false, 0),
                Arguments.of("cùng lịch với chương trình của sản phẩm khác", "AUTO-OTHER", "20", "PRODUCT", "3", 0,
                        List.of(2L), true, 0),
                Arguments.of("cùng sản phẩm với hai lịch liền kề", "AUTO-BOUNDARY", "20", "PRODUCT", "3", 0,
                        List.of(1L), true, 10));
    }

    @ParameterizedTest(name = "Tạo khuyến mãi: {0}")
    @MethodSource("validSchedules")
    void createsAndPersistsPromotion(String scenario, String code, String discount, String scope,
                                     String minQuantity, int expectedMin, List<Long> products, boolean existing,
                                     int hoursAfterStart) {
        var regular = Schedule.tomorrow();
        if (existing) {
            seedPromotion(regular);
        }
        var schedule = new Schedule(regular.startsAt().plusHours(hoursAfterStart),
                regular.endsAt().plusHours(hoursAfterStart));
        openCreateForm();
        fillCreateForm(code, discount, scope, minQuantity, products, schedule);
        submit(FORM);

        assertTrue(element(".notice.success").getText().contains("Đã tạo chương trình khuyến mãi"));
        assertEquals(NAME, element("main h1").getText());
        assertEquals("Chưa bắt đầu", element(".pagehead .badge").getText());
        assertEquals(existing ? 2 : 1, promotionCount());
        long id = db.queryForObject("select id from promotions where name=?", Long.class, NAME);
        assertTrue(driver.getCurrentUrl().endsWith("/promotions/" + id));

        String savedCode = db.queryForObject("select code from promotions where id=?", String.class, id);
        if (code.isEmpty()) {
            assertTrue(savedCode.matches("KM[A-F0-9]{10}"));
        } else {
            assertEquals(code.toUpperCase(java.util.Locale.ROOT), savedCode);
        }
        assertEquals(savedCode, element("#detailCode").getDomProperty("value"));
        assertEquals(0, new BigDecimal(discount).compareTo(db.queryForObject(
                "select discount_percent from promotions where id=?", BigDecimal.class, id)));
        assertEquals(scope, db.queryForObject("select apply_scope from promotions where id=?", String.class, id));
        assertEquals(expectedMin, db.queryForObject("select min_quantity from promotions where id=?", Integer.class, id));
        assertEquals("ENABLED", db.queryForObject("select lifecycle_status from promotions where id=?", String.class, id));
        assertEquals(products, db.queryForList("select product_id from promotion_products where promotion_id=? "
                + "order by product_id", Long.class, id));
        assertEquals(asUtc(schedule.startsAt()), db.queryForObject("select starts_at from promotions where id=?",
                LocalDateTime.class, id));
        assertEquals(asUtc(schedule.endsAt()), db.queryForObject("select ends_at from promotions where id=?",
                LocalDateTime.class, id));
    }

    static Stream<Arguments> rejectedSchedules() {
        return Stream.of(
                Arguments.of("không chọn sản phẩm", "AUTO-NEW", List.of(), false, 0, 10, "chọn ít nhất một sản phẩm"),
                Arguments.of("bắt đầu và kết thúc cùng thời điểm", "AUTO-NEW", List.of(1L), false, 0, 0,
                        "Thời gian kết thúc phải sau thời gian bắt đầu"),
                Arguments.of("mã đã tồn tại khác kiểu chữ", "auto10", List.of(2L), true, 0, 10, "Mã khuyến mãi đã tồn tại"),
                Arguments.of("TU-32-26 lịch trùng hoàn toàn", "AUTO-NEW", List.of(1L), true, 0, 10,
                        "trùng thời gian với chương trình khuyến mãi khác (AUTO10)"),
                Arguments.of("lịch trùng một phần của sản phẩm thứ hai được chọn", "AUTO-NEW", List.of(1L, 2L),
                        true, 8, 14, "trùng thời gian với chương trình khuyến mãi khác (AUTO10)"));
    }

    @ParameterizedTest(name = "Từ chối tạo khuyến mãi: {0}")
    @MethodSource("rejectedSchedules")
    void rejectsInvalidPromotion(String scenario, String code, List<Long> products, boolean existing,
                                 int startOffset, int endOffset, String message) {
        var regular = Schedule.tomorrow();
        if (existing) {
            seedPromotion(regular);
            if (products.size() == 2) {
                db.update("update promotion_products set product_id=2 where promotion_id=1 and product_id=1");
            }
        }
        openCreateForm();
        fillCreateForm(code, "15", "PRODUCT", "3", products,
                new Schedule(regular.startsAt().plusHours(startOffset), regular.startsAt().plusHours(endOffset)));
        submit(FORM);

        assertTrue(element(DIALOG + " .notice.danger").getText().contains(message));
        assertTrue(driver.getCurrentUrl().endsWith("/promotions"));
        assertEquals(existing ? 1 : 0, promotionCount());
        assertEquals(existing ? 1 : 0, db.queryForObject("select count(*) from promotion_products", Integer.class));
        assertEquals(0, db.queryForObject("select count(*) from promotions where name=?", Integer.class, NAME));
    }

    @ParameterizedTest(name = "Trình duyệt giữ biểu mẫu khi {0}")
    @CsvSource({"thiếu tên chương trình, #promoName, '', valueMissing",
            "mức giảm vượt 100 phần trăm, #discountPercent, 101, rangeOverflow",
            "mức giảm có hơn hai chữ số thập phân, #discountPercent, 15.123, stepMismatch"})
    void browserPreventsSubmittingInvalidFields(String scenario, String field, String value, String validityFlag) {
        openCreateForm();
        fillCreateForm("AUTO-NEW", "15", "PRODUCT", "3", List.of(1L), Schedule.tomorrow());
        fill(field, value);
        element(FORM + " button[type='submit']").click();

        assertEquals(Boolean.TRUE, ((JavascriptExecutor) driver).executeScript(
                "return arguments[0].validity[arguments[1]];", element(field), validityFlag));
        assertTrue(driver.findElements(By.cssSelector(DIALOG + " .notice.danger")).isEmpty());
        assertTrue(element(DIALOG).isDisplayed());
        assertEquals(0, promotionCount());
    }

    @ParameterizedTest(name = "Không mở biểu mẫu tạo khuyến mãi với quyền {0}")
    @CsvSource({"TU-32-24 thu ngân, true", "khách chưa đăng nhập, false"})
    void protectsCreateScreen(String role, boolean authenticated) {
        if (authenticated) {
            login("auto_cashier");
        }
        go("/promotions");

        if (authenticated) {
            assertTrue(element("body").getText().matches("(?is).*(403|Forbidden|quyền).*"));
        } else {
            assertTrue(driver.getCurrentUrl().endsWith("/login"));
            assertTrue(element("#username").isDisplayed());
        }
        assertTrue(driver.findElements(By.cssSelector(OPENER)).isEmpty());
        assertEquals(0, promotionCount());
    }

    private void openCreateForm() {
        login("auto_manager");
        go("/promotions");
        element(OPENER).click();
    }

    private void fillCreateForm(String code, String discount, String scope, String minQuantity,
                                List<Long> products, Schedule schedule) {
        fill("#promoCode", code);
        fill("#promoName", NAME);
        fill("#discountPercent", discount);
        element("#applyScope--trigger").click();
        element("#applyScope--list [role='option'][data-value='" + scope + "']").click();
        fill("#minQuantity", minQuantity);
        setScheduleInput("#startsAt", schedule.startsAt());
        setScheduleInput("#endsAt", schedule.endsAt());
        for (long product : products) {
            element(DIALOG + " input[name='productIds'][value='" + product + "']").click();
        }
    }

    private void setScheduleInput(String css, LocalDateTime date) {
        // Native datetime-local keyboard input varies by operating-system locale.
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].value=arguments[1]; arguments[0].dispatchEvent(new Event('input',{bubbles:true}));",
                element(css), date.toString());
    }

    private void seedPromotion(Schedule schedule) {
        futurePromotionFixture();
        db.update("update promotions set starts_at=?,ends_at=? where id=1", asUtc(schedule.startsAt()),
                asUtc(schedule.endsAt()));
    }

    private static LocalDateTime asUtc(LocalDateTime date) {
        return utc(date.atZone(BUSINESS_ZONE).toInstant());
    }

    private int promotionCount() {
        return db.queryForObject("select count(*) from promotions", Integer.class);
    }
}
