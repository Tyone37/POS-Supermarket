package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import pos.PosApplication;

/**
 * SCRUM-56: Selenium + MySQL theo application.properties hiện có, không mock báo cáo.
 * SQL chỉ chuẩn bị fixture; đăng nhập, lọc kỳ và đọc kết quả qua Chrome.
 * Không tạo database/schema. Dọn đúng các bản ghi do từng test tạo, theo ID sinh bởi MySQL.
 * Chạy: mvn.cmd -B -Pautomation "-Dtest=pos.automation.sprint3_autotest_nguyen.*Test" "-Dautomation.headless=true" test
 */
@SpringBootTest(classes = PosApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.jpa.hibernate.ddl-auto=validate", "spring.sql.init.mode=never"})
@Execution(ExecutionMode.SAME_THREAD)
abstract class TopProductsSupport {
    static final String PASSWORD = "demo123";
    LocalDate DAY;
    LocalDateTime TIME;

    @LocalServerPort
    int port;
    @Autowired
    JdbcTemplate db;
    @Autowired
    TransactionTemplate transaction;
    final List<CreatedRow> created = new ArrayList<>();
    String prefix;
    long cashier;
    long shift;
    long category;
    long unit;
    long promotion;
    String managerUsername;
    WebDriver browser;
    WebDriverWait wait;

    @BeforeEach
    void prepareFixture() throws Exception {
        try (var connection = db.getDataSource().getConnection()) {
            assertEquals("MySQL", connection.getMetaData().getDatabaseProductName());
        }
        // Find a clean window for all report cases (up to 51 days), preserving any existing invoices.
        // The preceding day is included because boundary tests create an invoice at 17:00 UTC.
        DAY = null;
        for (int year = 2196; year < 2250; year++) {
            LocalDate candidate = LocalDate.of(year, 11, 15);
            long invoices = Objects.requireNonNull(db.queryForObject(
                    "SELECT COUNT(*) FROM invoices WHERE issued_at >= ? AND issued_at < ?",
                    Long.class, candidate.minusDays(2).atTime(17, 0),
                    candidate.plusDays(60).atTime(17, 0)));
            if (invoices == 0) {
                DAY = candidate;
                break;
            }
        }
        assertTrue(DAY != null, "Không tìm được kỳ fixture trống; không sửa hóa đơn có sẵn.");
        TIME = DAY.atTime(3, 0);
        prefix = "NG" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        managerUsername = db.queryForObject("""
                SELECT a.username FROM accounts a JOIN roles r ON r.id=a.role_id
                WHERE a.username IN ('manger','manager') AND r.code='MANAGER' AND a.status='ACTIVE'
                ORDER BY a.username LIMIT 1
                """, String.class);
        cashier = Objects.requireNonNull(db.queryForObject("""
                SELECT a.id FROM accounts a JOIN roles r ON r.id=a.role_id
                WHERE a.username='cashier' AND r.code='CASHIER' AND a.status='ACTIVE'
                """, Long.class));
        long employee = Objects.requireNonNull(db.queryForObject(
                "SELECT id FROM employees WHERE account_id=? AND status='ACTIVE'", Long.class, cashier));
        long register = insert("registers", "code,name,status", prefix + "R", "Quầy Selenium Nguyên", "ACTIVE");
        shift = insert("shifts", "shift_no,employee_id,register_id,status,open_request_key,opened_at,closed_at,"
                + "opening_cash,closing_revenue,closing_cash_sales,closing_cash_refunds,closing_expected_cash,"
                + "closing_actual_cash,closing_difference", prefix + "CA", employee, register, "CLOSED",
                prefix + "shift", TIME.minusDays(1), TIME.plusDays(2), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        category = insert("product_categories", "code,name,status", prefix, "Danh mục Selenium", "ACTIVE");
        unit = insert("units", "code,name,quantity_scale", prefix, "Cái", 0);
        promotion = insert("promotions", "code,name,discount_percent,starts_at,ends_at,lifecycle_status",
                prefix, "Giảm giá fixture", new BigDecimal("10"), TIME.minusDays(1), TIME.plusDays(1), "ENABLED");
        var options = new ChromeOptions();
        options.addArguments("--window-size=1440,1100");
        if (Boolean.getBoolean("automation.headless")) {
            options.addArguments("--headless=new");
        }
        browser = new ChromeDriver(options);
        wait = new WebDriverWait(browser, Duration.ofSeconds(20));
    }

    @AfterEach
    void cleanUpOwnFixture() {
        try {
            if (browser != null) {
                browser.quit();
            }
        } finally {
            // Reverse insertion order respects FKs; never disable FK checks or truncate tables.
            transaction.executeWithoutResult(status -> {
                var reverse = new ArrayList<>(created);
                Collections.reverse(reverse);
                for (CreatedRow row : reverse) {
                    db.update("DELETE FROM " + row.table() + " WHERE " + row.keyColumn() + "=?", row.id());
                }
            });
        }
    }

    void loginAndFilter() {
        loginAndFilter(DAY, DAY);
    }

    void loginAndFilter(LocalDate from, LocalDate to) {
        browser.get("http://localhost:" + port + "/login");
        pauseForObservation();
        element("#username").sendKeys(managerUsername);
        pauseForObservation();
        element("#password").sendKeys(PASSWORD);
        pauseForObservation();
        activateAndWaitForNavigation("form button[type='submit']");
        element("form.app-logout");
        browser.get("http://localhost:" + port + "/reports");
        pauseForObservation();
        filter(from, to);
    }

    void filter(LocalDate day) {
        filter(day, day);
    }

    void filter(LocalDate from, LocalDate to) {
        element("#top-products");
        // Finish any native date editing before assigning both ISO values together.
        ((JavascriptExecutor) browser).executeScript("""
                document.activeElement?.blur();
                for (const [id, value] of [['report-from', arguments[0]], ['report-to', arguments[1]]]) {
                    const input = document.getElementById(id);
                    input.value = value;
                    input.dispatchEvent(new Event('input', {bubbles: true}));
                    input.dispatchEvent(new Event('change', {bubbles: true}));
                }
                """, from.toString(), to.toString());
        pauseForObservation();
        activateAndWaitForNavigation("form:has(#report-from) button[type='submit']");
        element("#top-products");
        assertTrue(browser.getCurrentUrl().contains("from=" + from)
                        && browser.getCurrentUrl().contains("to=" + to),
                "Bộ lọc phải được gửi tới máy chủ: " + browser.getCurrentUrl());
        assertEquals(from.toString(), element("#report-from").getDomProperty("value"));
        assertEquals(to.toString(), element("#report-to").getDomProperty("value"));
    }

    void activateAndWaitForNavigation(String css) {
        String token = UUID.randomUUID().toString();
        ((JavascriptExecutor) browser).executeScript(
                "document.documentElement.setAttribute('data-test-navigation', arguments[0]);", token);
        // These cases verify report data, not pointer coordinates or window focus. Activate the
        // actual UI control through Selenium; native form validation/submission still run.
        WebElement control = wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector(css)));
        ((JavascriptExecutor) browser).executeScript("arguments[0].click();", control);
        // Wait for a new, fully loaded document rather than relying on an old element reference.
        new WebDriverWait(browser, Duration.ofSeconds(20))
                .withMessage(() -> "Không điều hướng sau khi kích hoạt " + css + "; URL=" + browser.getCurrentUrl()
                + "; trạng thái form=" + ((JavascriptExecutor) browser).executeScript("""
                        return Array.from(document.querySelectorAll('input[type=date]')).map(input => ({
                            id: input.id, value: input.value, valid: input.validity.valid,
                            message: input.validationMessage
                        }));
                        """))
                .until(driver -> Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("""
                        return document.readyState === 'complete'
                            && document.documentElement.getAttribute('data-test-navigation') !== arguments[0];
                        """, token)));
        pauseForObservation();
    }

    void pauseForObservation() {
        long delay = Long.getLong("automation.delay.ms", Boolean.getBoolean("automation.headless") ? 0L : 800L);
        try {
            Thread.sleep(Math.max(0L, delay));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Đã ngắt thời gian chờ hiển thị test.", exception);
        }
    }

    WebElement element(String css) {
        return wait.withMessage(() -> "Không thấy phần tử " + css + "; URL=" + browser.getCurrentUrl())
                .until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(css)));
    }

    void assertRanking(List<List<String>> expected) {
        var actual = browser.findElements(By.cssSelector("#top-products tbody tr")).stream()
                .map(tr -> tr.findElements(By.cssSelector("td")).stream().map(WebElement::getText).toList())
                .toList();
        assertEquals(expected, actual, "Thứ tự hạng, tên snapshot, tổng lượng và doanh thu sau giảm");
    }

    static List<String> row(int rank, String name, String quantity, String revenue) {
        BigDecimal amount = new BigDecimal(revenue);
        String formatted = amount.stripTrailingZeros().scale() <= 0
                ? String.format(Locale.US, "%,.0f", amount).replace(',', '.')
                : String.format(Locale.GERMANY, "%,.2f", amount);
        return List.of(Integer.toString(rank), name, quantity, formatted + " ₫");
    }

    long product(String name) {
        return insert("products", "code,barcode,name,category_id,unit_id,sale_price,stock_quantity,"
                + "reserved_quantity,status,created_at,updated_at", key("P"), key("B"), name,
                category, unit, new BigDecimal("10000"), new BigDecimal("1000"), BigDecimal.ZERO, "ACTIVE", TIME, TIME);
    }

    long sale(long product, String name, String quantity, String price, String discount,
                      LocalDateTime issuedAt) {
        BigDecimal gross = new BigDecimal(quantity).multiply(new BigDecimal(price));
        BigDecimal reduction = new BigDecimal(discount);
        BigDecimal total = gross.subtract(reduction);
        long order = insert("orders", "order_no,shift_id,status,subtotal_amount,discount_amount,total_amount,"
                + "created_at,paid_at,create_request_key", key("DH"), shift, "PAID", gross, reduction, total,
                issuedAt, issuedAt, key("req"));
        line(order, product, name, quantity, price, discount);
        long payment = insert("payments", "order_id,method,status,amount_due,amount_received,change_amount,"
                + "idempotency_key,confirmed_by,confirmed_at,created_at,completed_at",
                order, "CASH", "SUCCESS", total, total, BigDecimal.ZERO, key("pay"), cashier,
                issuedAt, issuedAt, issuedAt);
        return insert("invoices", "invoice_no,order_id,payment_id,issued_by,cashier_name_snapshot,issued_at,"
                + "subtotal_amount,discount_amount,total_amount,status", key("HD"), order, payment, cashier,
                "Selenium Nguyên", issuedAt, gross, reduction, total, "ISSUED");
    }

    void line(long order, long product, String name, String quantity, String price, String discount) {
        BigDecimal reduction = new BigDecimal(discount);
        boolean reduced = reduction.signum() > 0;
        String code = db.queryForObject("SELECT code FROM products WHERE id=?", String.class, product);
        String barcode = db.queryForObject("SELECT barcode FROM products WHERE id=?", String.class, product);
        insert("order_items", "order_id,product_id,product_code_snapshot,product_name_snapshot,barcode_snapshot,"
                + "unit_code_snapshot,quantity,unit_price,discount_amount,line_total,promotion_id,"
                + "promotion_code_snapshot,promotion_name_snapshot", order, product, code, name, barcode, prefix,
                new BigDecimal(quantity), new BigDecimal(price), reduction,
                new BigDecimal(quantity).multiply(new BigDecimal(price)).subtract(reduction),
                reduced ? promotion : null, reduced ? prefix : null, reduced ? "Giảm giá fixture" : null);
    }

    String key(String kind) {
        return prefix + kind + created.size();
    }

    long insert(String table, String columns, Object... values) {
        String placeholders = String.join(",", Collections.nCopies(values.length, "?"));
        var holder = new GeneratedKeyHolder();
        db.update(connection -> {
            var statement = connection.prepareStatement("INSERT INTO " + table + "(" + columns
                    + ") VALUES(" + placeholders + ")", Statement.RETURN_GENERATED_KEYS);
            for (int index = 0; index < values.length; index++) {
                statement.setObject(index + 1, values[index]);
            }
            return statement;
        }, holder);
        long id = Objects.requireNonNull(holder.getKey()).longValue();
        created.add(new CreatedRow(table, "id", id));
        return id;
    }

    long orderForInvoice(long invoice) {
        return Objects.requireNonNull(db.queryForObject(
                "SELECT order_id FROM invoices WHERE id=?", Long.class, invoice));
    }

    long additionalClosedShift() {
        var current = db.queryForMap("SELECT employee_id,register_id FROM shifts WHERE id=?", shift);
        return insert("shifts", "shift_no,employee_id,register_id,status,open_request_key,opened_at,closed_at,"
                + "opening_cash,closing_revenue,closing_cash_sales,closing_cash_refunds,closing_expected_cash,"
                + "closing_actual_cash,closing_difference", key("CA"), current.get("employee_id"),
                current.get("register_id"), "CLOSED", key("shift"), TIME.minusDays(1), TIME.plusDays(2),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO);
    }

    void exchangeSettlement(long receipt, long invoice) {
        db.update("""
                INSERT INTO exchange_settlements(return_receipt_id,replacement_invoice_id,
                    credit_amount,credit_bank_amount,cash_amount) VALUES(?,?,18000,0,12000)
                """, receipt, invoice);
        created.add(new CreatedRow("exchange_settlements", "return_receipt_id", receipt));
    }

    record CreatedRow(String table, String keyColumn, long id) { }
}
