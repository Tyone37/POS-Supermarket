package pos.automation;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

/** UI actions use Selenium; SQL is restricted to disposable fixtures and result verification. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:mysql://${POS_AUTOMATION_DB_HOST:127.0.0.1}:${POS_AUTOMATION_DB_PORT:3306}/pos_sprint2_automation?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true",
        "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver",
        "spring.datasource.username=${POS_AUTOMATION_DB_USERNAME:root}",
        "spring.datasource.password=${POS_AUTOMATION_DB_PASSWORD}",
        "spring.jpa.hibernate.ddl-auto=validate", "spring.sql.init.mode=never"
})
@ActiveProfiles("automation-sprint2")
abstract class Sprint2Support {
    static final String PASSWORD = "Automation-Only-2026";
    @LocalServerPort int port;
    @Autowired JdbcTemplate db;
    @Autowired PasswordEncoder encoder;
    WebDriver driver;
    private final List<WebDriver> browsers = new ArrayList<>();
    long orderId;

    // Capture evidence before @AfterEach closes the browser, including assertion failures.
    @RegisterExtension final AfterTestExecutionCallback evidence = context -> {
        Path dir = Path.of(System.getProperty("automation.evidence.dir", "target/automation-evidence"), context.getRequiredTestClass().getSimpleName(), Integer.toHexString(context.getUniqueId().hashCode()));
        if (context.getExecutionException().isEmpty()) {
            Files.deleteIfExists(dir.resolve("failure.png"));
            Files.deleteIfExists(dir.resolve("failure.html"));
            return;
        }
        if (driver == null) return;
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("test.txt"), context.getDisplayName());
        Files.write(dir.resolve("failure.png"), ((ChromeDriver) driver).getScreenshotAs(OutputType.BYTES));
        Files.writeString(dir.resolve("failure.html"), driver.getPageSource());
    };

    @BeforeEach void prepare() throws Exception {
        // Check the actual connection catalog before any destructive fixture reset.
        try (var connection = db.getDataSource().getConnection(); var statement = connection.createStatement()) {
            assertEquals("MySQL", connection.getMetaData().getDatabaseProductName());
            assertEquals("pos_sprint2_automation", connection.getCatalog(), "Refusing to reset any other database");
            var tables = new ArrayList<String>();
            try (var result = statement.executeQuery("select TABLE_NAME from information_schema.tables "
                    + "where TABLE_SCHEMA=DATABASE() and TABLE_TYPE='BASE TABLE'")) {
                while (result.next()) tables.add(result.getString(1));
            }
            // FOREIGN_KEY_CHECKS is session-scoped: reset all tables using this SAME connection.
            statement.execute("SET FOREIGN_KEY_CHECKS=0");
            try {
                for (String table : tables) statement.execute("TRUNCATE TABLE `" + table.replace("`", "``") + "`");
            } finally { statement.execute("SET FOREIGN_KEY_CHECKS=1"); }
            try (var result = statement.executeQuery("SELECT @@FOREIGN_KEY_CHECKS")) {
                assertTrue(result.next());
                assertEquals(1, result.getInt(1), "Foreign keys must be enabled before the scenario");
            }
        }
        db.update("insert into roles(id,code,name) values(1,'CASHIER','Thu ngân'),(2,'MANAGER','Quản lý')");
        var now = utc(Instant.now());
        for (int id = 1; id <= 2; id++) {
            db.update("insert into accounts(id,username,password_hash,full_name,role_id,status,created_at,updated_at) "
                    + "values(?,?,?,?,?,'ACTIVE',?,?)", id, id == 1 ? "auto_cashier" : "auto_manager",
                    encoder.encode(PASSWORD), id == 1 ? "Automation Cashier" : "Automation Manager", id, now, now);
        }
        db.update("insert into employees(id,account_id,employee_code,status) values(1,1,'AUTO-E','ACTIVE')");
        db.update("insert into registers(id,code,name,status) values(1,'AUTO-R','Automation Register','ACTIVE')");
        db.update("insert into shifts(id,shift_no,employee_id,register_id,status,open_request_key,opened_at,opening_cash) "
                + "values(1,'AUTO-SHIFT',1,1,'OPEN','automation-open-key',?,0)", now);
        db.update("insert into units(id,code,name,quantity_scale) values(1,'CAI','Cái',0)");
        db.update("insert into product_categories(id,code,name,status) values(1,'AUTO','Automation','ACTIVE')");
        for (int id = 1; id <= 2; id++) {
            db.update("insert into products(id,code,barcode,name,category_id,unit_id,sale_price,stock_quantity,"
                    + "reserved_quantity,status,created_at,updated_at) values(?,?,?,?,1,1,?,100,0,'ACTIVE',?,?)",
                    id, "AUTO-P" + id, "990000000000" + id, "Automation P" + id, id == 1 ? 100000 : 50000, now, now);
        }
        driver = browser();
    }

    WebDriver browser() {
        var options = new ChromeOptions();
        if (Boolean.parseBoolean(System.getProperty("automation.headless", "false"))) options.addArguments("--headless=new");
        options.addArguments("--window-size=1440,1100");
        var result = new ChromeDriver(options);
        browsers.add(result);
        return result;
    }

    @AfterEach void close() {
        for (WebDriver browser : browsers) {
            try { browser.quit(); } catch (RuntimeException ignored) { /* close all sessions */ }
        }
        browsers.clear();
    }

    void go(String path) { driver.get("http://localhost:" + port + path); }
    WebDriverWait waitFor() { return new WebDriverWait(driver, Duration.ofSeconds(15)); }
    WebElement element(String css) {
        return waitFor().until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(css)));
    }
    void fill(String css, String value) { var field = element(css); field.clear(); field.sendKeys(value); }
    void submit(String form) {
        String token = java.util.UUID.randomUUID().toString();
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                "document.documentElement.setAttribute('data-automation-document',arguments[0]);", token);
        element(form + " button[type='submit']").click();
        waitFor().until(d -> {
            // Read from the current document directly: Chrome can invalidate an element ID during navigation.
            return Boolean.TRUE.equals(((org.openqa.selenium.JavascriptExecutor) d).executeScript(
                    "return document.readyState === 'complete' && document.documentElement "
                    + "&& document.documentElement.getAttribute('data-automation-document') !== arguments[0];", token));
        });
        pause();
    }
    void pause() {
        try { Thread.sleep(Math.max(0L, Long.getLong("automation.delay.ms", 0L))); }
        catch (InterruptedException ex) { Thread.currentThread().interrupt(); throw new AssertionError(ex); }
    }
    void login(String username) {
        go("/login"); fill("#username", username); fill("#password", PASSWORD); submit("form");
        element("form.app-logout");
        assertFalse(driver.getCurrentUrl().contains("/login"), "Fixture account must log in successfully");
    }
    void cart(boolean twoProducts) {
        login("auto_cashier"); go("/sales"); submit("form[action='/sales']");
        waitFor().until(d -> d.getCurrentUrl().matches(".*/sales/\\d+$"));
        orderId = Long.parseLong(driver.getCurrentUrl().replaceAll(".*/", ""));
        scan("AUTO-P1"); if (twoProducts) scan("AUTO-P2");
    }
    void scan(String code) {
        var summary = element(".cart-summary");
        fill("#scan", code);
        element("form.scan button[type='submit']").click();
        // The app updates the cart with fetch; the full document does not navigate.
        waitFor().until(ExpectedConditions.stalenessOf(summary));
        waitFor().until(d -> d.findElement(By.cssSelector("main[data-cart]")).getDomAttribute("inert") == null);
        pause();
    }
    void money(String column, String expected) {
        assertEquals(new BigDecimal(expected).stripTrailingZeros(), db.queryForObject(
                "select " + column + " from orders where id=?", BigDecimal.class, orderId).stripTrailingZeros(), column);
    }
    static java.time.LocalDateTime utc(Instant value) {
        return java.time.LocalDateTime.ofInstant(value, java.time.ZoneOffset.UTC);
    }
    void cartTotal(String expected) {
        String visible = element(".cart-summary .total .money-value").getText().replaceAll("[.,\\s]", "");
        assertAll(() -> money("total_amount", expected),
                () -> assertEquals(expected, visible, "Cart displayed total"));
    }
    void orderPromotionFixture() {
        db.update("insert into promotions(id,code,name,discount_percent,starts_at,ends_at,lifecycle_status,apply_scope,min_quantity) values(1,'AUTO10','Automation Order Promotion',10,?,?,'ENABLED','ORDER',0)", utc(Instant.now().minusSeconds(3600)), utc(Instant.now().plusSeconds(86400)));
    }
    void promotionFixture() {
        db.update("insert into promotions(id,code,name,discount_percent,starts_at,ends_at,lifecycle_status,apply_scope,min_quantity) "
                + "values(1,'AUTO10','Automation Promotion',10,?,?,'ENABLED','PRODUCT',0)",
                utc(Instant.now().minusSeconds(3600)), utc(Instant.now().plusSeconds(86400)));
        db.update("insert into promotion_products(promotion_id,product_id) values(1,1)");
    }
    void futurePromotionFixture() {
        promotionFixture();
        db.update("update promotions set starts_at=?,ends_at=? where id=1",
                utc(Instant.now().plusSeconds(86400)), utc(Instant.now().plusSeconds(172800)));
    }
    void promotionForm() {
        go("/promotions"); element("[data-open-dialog='create-promotion']").click();
        fill("#promoCode", "AUTO-NEW"); fill("#promoName", "Automation New Promotion"); fill("#discountPercent", "15");
        var tomorrow = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1);
        // Set native datetime-local values in ISO format, independent of the OS keyboard locale.
        for (var entry : java.util.Map.of("#startsAt", tomorrow + "T08:00", "#endsAt", tomorrow + "T18:00").entrySet()) {
            ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(
                    "arguments[0].value=arguments[1]; arguments[0].dispatchEvent(new Event('input',{bubbles:true}));",
                    element(entry.getKey()), entry.getValue());
        }
        element("#create-promotion input[name='productIds'][value='1']").click();
        submit("#create-promotion form");
    }
    void applyPromotionCode() {
        fill("input[name='promotionCode']", "AUTO10"); submit("form[action$='/discount/promotion-code']");
        cartTotal("135000"); money("discount_amount", "15000");
    }
    void direct(String value, String manager, String password) {
        element("details summary").click();
        String form = "form[action$='/discount/direct']";
        new Select(element(form + " select[name='scope']")).selectByValue("ORDER");
        new Select(element(form + " select[name='type']")).selectByValue("AMOUNT");
        fill(form + " input[name='value']", value);
        if (manager != null) fill(form + " input[name='managerUsername']", manager);
        if (password != null) fill(form + " input[name='managerPassword']", password);
        submit(form);
    }
    void checkout() { go("/sales/" + orderId + "/checkout"); element("#cash-form"); }
    void pay(String amount) { fill("#cashReceived", amount); submit("#cash-form"); }
    void unpaid() {
        assertAll("Rejected payment must not create financial records",
                () -> assertEquals("DRAFT", db.queryForObject("select status from orders where id=?", String.class, orderId)),
                () -> assertEquals(0, db.queryForObject("select count(*) from invoices where order_id=?", Integer.class, orderId)),
                () -> assertEquals(0, db.queryForObject("select count(*) from payments where order_id=?", Integer.class, orderId)),
                () -> assertEquals(0, new BigDecimal("100").compareTo(db.queryForObject("select stock_quantity from products where id=1", BigDecimal.class))));
    }
    void invalidated(String expected) {
        unpaid();
        assertFalse(driver.findElements(By.cssSelector(".notice.danger")).isEmpty(), "Checkout must explain rejection");
        go("/sales/" + orderId);
        assertAll(() -> cartTotal(expected), () -> money("discount_amount", "0"));
    }
}
